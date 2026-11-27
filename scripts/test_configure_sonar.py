"""使用模拟 Sonar API 验证配置初始化流程。"""

import contextlib
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

SPEC = importlib.util.spec_from_file_location(
    "configure_sonar", Path(__file__).with_name("configure-sonar.py"))
CONFIGURE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CONFIGURE)


class GateInheritanceTest(unittest.TestCase):
    def test_downstream_gate_falls_back_to_the_framework_policy(self):
        # 下游没有门禁文件时直接使用框架定义。
        with tempfile.TemporaryDirectory() as temp:
            project = Path(temp)
            shared = CONFIGURE.ROOT / "assets/quality/sonar"
            expected = json.loads((shared / "quality-gate.json").read_text(encoding="utf-8"))
            self.assertEqual(CONFIGURE.load_gate(project, shared), expected)

    def test_downstream_gate_replaces_the_framework_policy(self):
        # 下游同名文件提供完整的独立门禁定义。
        with tempfile.TemporaryDirectory() as temp:
            project = Path(temp)
            shared = CONFIGURE.ROOT / "assets/quality/sonar"
            expected = {"name": "Downstream Full Code", "conditions": [
                {"metric": "violations", "op": "GT", "error": "0"},
            ]}
            (project / "quality-gate.json").write_text(json.dumps(expected), encoding="utf-8")
            self.assertEqual(CONFIGURE.load_gate(project, shared), expected)

    def test_downstream_gate_cannot_redefine_the_shared_gate(self):
        # 下游门禁与框架同名时拒绝操作，防止影响使用共享门禁的其他项目。
        with tempfile.TemporaryDirectory() as temp:
            project = Path(temp)
            shared = CONFIGURE.ROOT / "assets/quality/sonar"
            shared_gate = (shared / "quality-gate.json").read_text(encoding="utf-8")
            (project / "quality-gate.json").write_text(shared_gate, encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "must use a distinct name"):
                CONFIGURE.load_gate(project, shared)


class GateBootstrapTest(unittest.TestCase):
    def test_new_gate_with_server_defaults_only_adds_missing_conditions(self):
        profile = {"key": "comprehensive-key", "name": "Sonar way comprehensive", "isBuiltIn": True}
        desired = [
            {"metric": "new_violations", "op": "GT", "error": "0"},
            {"metric": "new_coverage", "op": "LT", "error": "20"},
            {"metric": "new_duplicated_lines_density", "op": "GT", "error": "3"},
            {"metric": "new_security_hotspots_reviewed", "op": "LT", "error": "100"},
            {"metric": "violations", "op": "GT", "error": "0"},
            {"metric": "coverage", "op": "LT", "error": "20"},
        ]
        conditions = None
        created_metrics = []
        selected = []
        assigned_profiles = []

        def request(path, params=None, post=False, **kwargs):
            nonlocal conditions
            if path == "components/show":
                return {"component": {"key": "test:project"}}
            if path == "qualityprofiles/search":
                if "project" in params:
                    return {"profiles": [{"key": "core-key", "name": "Sonar way core"}]}
                return {"profiles": [profile]}
            if path == "qualityprofiles/add_project":
                self.assertTrue(post)
                assigned_profiles.append(params)
                return {}
            if path == "qualitygates/show":
                return None if conditions is None else {"conditions": list(conditions)}
            if path == "qualitygates/create":
                self.assertTrue(post)
                conditions = [dict(c, id=str(i)) for i, c in enumerate(desired[:4])]
                return {"name": "Project Gate"}
            if path == "qualitygates/create_condition":
                self.assertTrue(post)
                self.assertNotIn(params["metric"], [c["metric"] for c in conditions])
                created_metrics.append(params["metric"])
                conditions.append({k: params[k] for k in ("metric", "op", "error")})
                return {}
            if path == "qualitygates/get_by_project":
                return {"qualityGate": {"name": "Sonar way"}}
            if path == "qualitygates/select":
                selected.append(params)
                return {}
            self.fail("Unexpected API call: " + path)

        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            policy = root / "assets/quality/sonar"
            policy.mkdir(parents=True)
            (policy / "project.properties").write_text("sonar.projectKey=test:project\n")
            (policy / "quality-gate.json").write_text(json.dumps(
                {"name": "Project Gate", "conditions": desired}))
            with patch.object(CONFIGURE, "ROOT", root), \
                    patch.object(CONFIGURE, "Sonar") as client, \
                    patch("sys.argv", ["configure-sonar.py"]), \
                    contextlib.redirect_stdout(io.StringIO()):
                client.return_value.request.side_effect = request
                self.assertEqual(CONFIGURE.main(), 0)

        self.assertEqual(created_metrics, ["violations", "coverage"])
        self.assertEqual(assigned_profiles, [
            {"language": "java", "project": "test:project", "qualityProfile": "Sonar way comprehensive"},
        ])
        self.assertEqual(selected, [{"gateName": "Project Gate", "projectKey": "test:project"}])


if __name__ == "__main__":
    unittest.main()
