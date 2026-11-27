#!/usr/bin/env python3
"""绑定内置 Sonar Java 规则集，应用或检查共享质量门禁。"""

import argparse
import base64
import json
import os
from pathlib import Path
import sys
import urllib.error
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
JAVA_PROFILE = "Sonar way comprehensive"


def read_properties(path, optional=False):
    """读取单行 key=value 格式的配置。"""
    if optional and not path.exists():
        return {}
    values = {}
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        line = line.strip()
        if not line or line.startswith(("#", "!")):
            continue
        if "=" not in line or line.endswith("\\"):
            raise ValueError(f"{path.name}:{number}: use one key=value per line")
        key, value = line.split("=", 1)
        values[key.strip()] = value.strip()
    return values


class Sonar:
    def __init__(self, url, token):
        parsed = urllib.parse.urlsplit(url)
        if parsed.scheme not in ("http", "https") or not parsed.netloc:
            raise ValueError("Set a valid sonar.host.url or SONAR_HOST_URL")
        if parsed.username or parsed.password or parsed.query or parsed.fragment:
            raise ValueError("Sonar URL must not contain credentials, query or fragment")
        if not token:
            raise ValueError("Set sonar.token in the local file, SONAR_TOKEN, or SONAR_ADMIN_TOKEN")
        self.url = url.rstrip("/")
        self.token = token

    def request(self, path, params=None, post=False, missing_ok=False):
        params = params or {}
        headers = {"Authorization": "Basic " + base64.b64encode(
            (self.token + ":").encode()).decode()}
        url = self.url + "/api/" + path
        data = None
        if post:
            data = urllib.parse.urlencode(params).encode()
            headers["Content-Type"] = "application/x-www-form-urlencoded"
        elif params:
            url += "?" + urllib.parse.urlencode(params)
        request = urllib.request.Request(url, data=data, headers=headers)
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                body = response.read()
                return json.loads(body) if body else {}
        except urllib.error.HTTPError as error:
            if missing_ok and error.code == 404:
                return None
            try:
                messages = json.loads(error.read()).get("errors", [])
                detail = "; ".join(item.get("msg", "") for item in messages)
            except (ValueError, UnicodeError):
                detail = "Request rejected; check server logs and token permissions"
            if error.code in (401, 403):
                detail += "; use a user token with configuration permissions (SONAR_ADMIN_TOKEN)"
            detail = detail.replace(self.token, "[redacted]")
            raise RuntimeError(f"{path}: HTTP {error.code}: {detail}") from None


def load_gate(project_policy, shared_policy):
    """读取共享门禁或下游项目同路径的独立门禁。"""
    shared_file = shared_policy / "quality-gate.json"
    project_file = project_policy / shared_file.name
    shared_gate = json.loads(shared_file.read_text(encoding="utf-8"))
    if project_file == shared_file or not project_file.exists():
        return shared_gate
    project_gate = json.loads(project_file.read_text(encoding="utf-8"))
    if project_gate["name"] == shared_gate["name"]:
        raise ValueError("A project quality gate override must use a distinct name from "
                         + shared_gate["name"])
    return project_gate


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Report drift without modifying Sonar")
    parser.add_argument("--project-dir", type=Path, default=ROOT,
                        help="Project root; defaults to the ss-mountain3 checkout")
    parser.add_argument("--local-config", type=Path,
                        help="Connection settings; defaults to sonar-local.properties in the project policy directory")
    args = parser.parse_args()
    policy = args.project_dir.resolve() / "assets/quality/sonar"
    shared_policy = ROOT.resolve() / "assets/quality/sonar"
    gate = load_gate(policy, shared_policy)
    settings = read_properties(policy / "project.properties")
    local_config = args.local_config or policy / "sonar-local.properties"
    settings.update(read_properties(local_config, optional=True))
    sonar = Sonar(os.environ.get("SONAR_HOST_URL") or settings.get("sonar.host.url", ""),
                  os.environ.get("SONAR_ADMIN_TOKEN") or os.environ.get("SONAR_TOKEN")
                  or settings.get("sonar.token", ""))
    project = settings["sonar.projectKey"]
    desired_conditions = {c["metric"]: c for c in gate["conditions"]}
    if len(desired_conditions) != len(gate["conditions"]):
        raise ValueError("Duplicate quality gate metric")
    profiles = sonar.request("qualityprofiles/search", {"language": "java"})["profiles"]
    profile = next((p for p in profiles if p["name"] == JAVA_PROFILE and p.get("isBuiltIn")), None)
    if profile is None:
        raise RuntimeError("SonarQube does not provide the built-in Java profile " + JAVA_PROFILE)
    changes = []

    def change(description, action):
        changes.append(description)
        print(("DRIFT: " if args.check else "Apply: ") + description)
        if not args.check:
            action()

    projects = sonar.request("components/show", {"component": project}, missing_ok=True)
    if not projects:
        change("create project " + project, lambda: sonar.request("projects/create", {
            "project": project, "name": settings.get("sonar.projectName", project.rsplit(":", 1)[-1]),
            "newCodeDefinitionType": "PREVIOUS_VERSION"}, post=True))
    actual_gate = sonar.request("qualitygates/show", {"name": gate["name"]}, missing_ok=True)
    if actual_gate is None:
        change("create quality gate " + gate["name"], lambda: sonar.request(
            "qualitygates/create", {"name": gate["name"]}, post=True))
        actual_gate = ({"conditions": []} if args.check else sonar.request(
            "qualitygates/show", {"name": gate["name"]}))
    if actual_gate.get("isBuiltIn"):
        raise ValueError("Refusing to modify a built-in quality gate")
    actual_conditions = {c["metric"]: c for c in actual_gate["conditions"]}
    for metric, condition in desired_conditions.items():
        actual = actual_conditions.get(metric)
        if actual and all(str(actual[k]) == str(condition[k]) for k in ("metric", "op", "error")):
            continue
        params = dict(condition)
        if actual:
            params["id"] = actual["id"]
            endpoint = "qualitygates/update_condition"
        else:
            params["gateName"] = gate["name"]
            endpoint = "qualitygates/create_condition"
        change("set gate condition " + metric, lambda e=endpoint, p=params: sonar.request(e, p, post=True))
    for metric in actual_conditions.keys() - desired_conditions.keys():
        change("remove unversioned gate condition " + metric, lambda m=metric: sonar.request(
            "qualitygates/delete_condition", {"id": actual_conditions[m]["id"]}, post=True))
    if projects or not args.check:
        assigned = sonar.request("qualityprofiles/search", {"project": project, "language": "java"})
        if not any(p["key"] == profile["key"] for p in assigned["profiles"]):
            change("assign Java profile " + JAVA_PROFILE, lambda: sonar.request("qualityprofiles/add_project", {
                "language": "java", "project": project, "qualityProfile": JAVA_PROFILE}, post=True))
        assigned_gate = sonar.request("qualitygates/get_by_project", {"project": project})["qualityGate"]
        if assigned_gate["name"] != gate["name"]:
            change("assign quality gate to project", lambda: sonar.request("qualitygates/select", {
                "gateName": gate["name"], "projectKey": project}, post=True))
    print(f"{'Checked' if args.check else 'Synchronized'} {JAVA_PROFILE} and "
          f"{len(desired_conditions)} gate conditions; {len(changes)} change(s).")
    return 1 if args.check and changes else 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError, RuntimeError, KeyError) as error:
        print("Sonar configuration failed: " + str(error), file=sys.stderr)
        sys.exit(2)
