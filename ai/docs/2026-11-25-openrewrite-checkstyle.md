# OpenRewrite 与 Checkstyle 自动修复

## 目标

让普通 `mvn verify` 自动修复共享 Checkstyle 配置启用的两类违规，再按项目格式约定排版并执行质量检查。

## 构建流程

`com.sunnysuperman:ss-codestyle:1.2` 提供 Checkstyle 检查类、规则 XML 和 OpenRewrite recipe。首次本地构建前先在独立工程执行 `mvn install`。命令行 Maven 在 `initialize` 解包共享 Checkstyle XML，在 `generate-sources` 通过 `runNoFork` 逐模块修复源码，再在 `process-sources` 排版并在 `verify` 检查。`runPerSubmodule=true` 让每个模块在格式化之前完成修复。源码改写只在命令行 profile 中启用。

| Checkstyle 规则 | OpenRewrite recipe | 说明 |
| --- | --- | --- |
| `NeedBraces` | `org.openrewrite.staticanalysis.NeedBraces` | 为 `if`、`else`、`for`、`while`、`do` 补大括号。 |
| `MemberOrderCheck` | `MemberOrderRecipe` | 按字段、初始化块、构造器、生命周期方法、普通方法、内部类及可见性排序；普通方法内 getter/setter 排最后。 |

OpenRewrite 通过 `checkstyleConfigFile` 从解包后的 XML 推导 Java 样式，执行 `ss-codestyle` JAR 的 `META-INF/rewrite/rewrite.yml` 中显式组合的两个 recipe。Spotless 直接从同一个 JAR 读取 Eclipse Java、XML 和 JSON 配置。直接调用 `rewrite:runNoFork` 或 `rewrite:dryRunNoFork` 时可先执行 `initialize`，生成样式文件。

## 使用

```sh
# 预览变更，补丁写入各模块 target/rewrite；脚本会停用自动修复与格式化 profile
./scripts/rewrite-checkstyle.sh --dry-run

# 应用修复、格式化并运行 Checkstyle（不运行完整质量门禁）
./scripts/rewrite-checkstyle.sh

# 按上述顺序执行修复、格式化及完整质量检查（SonarQube 需要按 README 配置服务和令牌）
mvn -B verify
```

也可在独立的 `ss-codestyle` 工程执行 `mvn -B install -Dsonar.skip=true`，再于本工程执行 `mvn -B process-sources` 仅应用修复与格式化。

## 语义保护与限制

字段初始化顺序会影响运行行为。若重排将改变字段或初始化块的相对顺序，且类中存在非字面量字段初始化或初始化块，`MemberOrderRecipe` 保留该类原样。此时 Checkstyle 继续报告违规，开发者应人工调整并检查初始化依赖。recipe 也保留无法识别的类成员，不猜测其位置。新增 Checkstyle 规则时需要同步增补 recipe 与测试。
