# Maven 插件与构建流程

根 POM 统一配置插件，子模块和下游项目继承配置。独立构件 `ss-codestyle:1.2` 提供 Eclipse 格式化配置、Checkstyle 和 PMD 规则及 OpenRewrite recipe。下文按命令行 Maven 的默认串行构建描述。

## `mvn verify` 的实际顺序

| 阶段 | 插件目标 | 作用 |
| --- | --- | --- |
| `validate` | `toolchains:toolchain` | 选择 JDK 25 工具链。 |
| `initialize` | `dependency:unpack`、`properties:read-project-properties` × 2 | 解包 OpenRewrite 需要的 Checkstyle XML，加载项目 Sonar 策略和可选的本机连接配置。 |
| `generate-sources` | `rewrite:runNoFork` | 逐模块应用 `FixViolations` recipe，补大括号并调整成员顺序。 |
| `process-sources` | `spotless:apply` | 按项目格式约定改写 Java、XML、JSON、YAML 和 properties 文件。 |
| `process-resources` 至 `package` | Maven 默认资源、编译、测试和打包目标 | 编译并测试格式化后的代码，生成模块 JAR。 |
| `verify` | `checkstyle:check` → `pmd:check` → `spotbugs:check` → `spotless:check` → `sonar:sonar` | 检查代码和格式；Sonar 在 reactor 末尾汇总扫描并等待质量门禁。PMD 和 SpotBugs 的 `check` 目标各自先生成分析结果。 |

`runPerSubmodule=true` 让 OpenRewrite 在每个模块的 Spotless 和 Checkstyle 之前应用修复。`checkstyleConfigFile` 指向当前模块构建目录中的 `ss-codestyle/checkstyle.xml`，供 OpenRewrite 推导 Java 样式。`FixViolations` 在 `ss-codestyle` 的 `META-INF/rewrite/rewrite.yml` 中组合 `NeedBraces` 和 `MemberOrderRecipe`。若成员重排可能改变字段初始化行为，recipe 会跳过该类，Checkstyle 仍会报告违规供人工处理。

普通 `mvn verify` **会改写源码**。`mvn package` 也会经过 `generate-sources` 和 `process-sources`，因此同样会运行 Rewrite 和 Spotless apply，但不会运行绑定在 `verify` 的质量检查。`mvn clean verify` 先清理构建产物，再按上述顺序执行。

## 根 POM 显式配置的插件

| 插件 | 配置与用途 | 生效时机 |
| --- | --- | --- |
| `maven-toolchains-plugin` | 要求 JDK `[25,26)`，让编译和支持工具链的检查插件使用同一 JDK。 | `validate`；`toolchain` 目标自带默认阶段。 |
| `maven-dependency-plugin` | 从 `ss-codestyle` 解包一份 Checkstyle XML 到构建目录，供 OpenRewrite 读取。 | 命令行 profile `maven-codestyle-resources`，在 `initialize` 执行 `unpack`。 |
| `properties-maven-plugin` | 读取可选的 `assets/quality/sonar/project.properties` 和 `assets/quality/sonar/sonar-local.properties`。 | 命令行 profile `maven-sonar-settings`，在 `initialize` 执行。 |
| `rewrite-maven-plugin` | 使用 `ss-codestyle` 和 `rewrite-static-analysis`，执行修复；按 Checkstyle 配置推导样式，逐模块运行。 | 命令行 profile `maven-rewrite`；`generate-sources` 执行 `runNoFork`。 |
| `spotless-maven-plugin` | 从插件依赖 `ss-codestyle` 读取 Eclipse Java、XML、JSON 配置，用 Prettier 处理 YAML，并整理 properties、导入及尾随空白。 | 命令行 profile `maven-spotless`，在 `process-sources` 执行 `apply`，在 `verify` 执行 `check`。可以直接调用目标。YAML 处理需要 Node.js。 |
| `maven-compiler-plugin` | `--release 25`、UTF-8、完整注解处理，并以 `-Xlint:deprecation,removal -Werror` 将废弃 API 告警视为错误。 | JAR 模块的默认 `compile` 和 `test-compile` 阶段；根 POM 仅提供配置。 |
| `maven-checkstyle-plugin` | 使用 Checkstyle 14.3.0 及 `ss-codestyle` 中的 `MemberOrderCheck` 和共享 XML，检查主源码与测试源码，排除生成源码。违规即失败。 | 在 `verify` 执行 `check`，也可直接调用。 |
| `maven-pmd-plugin` | 从 `ss-codestyle` 读取共享 PMD 规则，违规即失败。 | `verify`，先生成 PMD 结果，再执行 `check`。 |
| `spotbugs-maven-plugin` | 字节码缺陷分析，`Max` effort、`High` threshold，检查失败会阻断构建。 | 命令行 profile `maven-spotbugs` 在 `verify` 执行 `check`；Eclipse 的 `eclipse-spotbugs` profile 由 m2e 连接器执行 `spotbugs`。 |
| `sonar-maven-plugin` | 使用项目配置扫描源码、测试及分析结果，并等待 SonarQube 质量门禁。 | `verify`；各模块可见 goal 日志，实际汇总扫描延后到 reactor 末尾。 |

`maven-rewrite`、`maven-codestyle-resources`、`maven-sonar-settings`、`maven-spotless`、`maven-spotbugs` 在没有 `m2e.version` 时自动激活。Eclipse m2e 使用 `eclipse-spotbugs`，需要 SpotBugs Eclipse 插件及 m2e-code-quality SpotBugs 连接器。根 POM 的常规插件配置仍由 Maven 模型继承。

`spotless:check` 在 `apply` 之后运行，正常情况下应通过；保留它是为了在仅检查模式和提交钩子中仍有格式门禁。Sonar 扫描只在 `verify` 阶段进行，避免在 `package` 阶段连接服务。本次核对未发现需要删除的其他执行配置。

## Maven 默认与父 POM 管理的插件

这些插件并未在本项目的 `<build><plugins>` 中单独添加执行配置：

| 插件 | 何时运行 |
| --- | --- |
| `maven-resources-plugin` | JAR 模块的 `process-resources`、`process-test-resources`，复制资源。 |
| `maven-surefire-plugin` | JAR 模块的 `test`，运行单元测试；`-Dmaven.test.skip=true` 同时跳过测试源码编译和执行。 |
| `maven-jar-plugin` | JAR 模块的 `package`，生成 JAR。 |
| `maven-clean-plugin` | 显式运行 `clean` 时清理构建产物。 |
| `maven-install-plugin` / `maven-deploy-plugin` | 分别在显式运行 `install` / `deploy` 时发布到本地 / 远端仓库。 |
| `maven-site-plugin` | 显式运行 `site` / `site-deploy` 时使用，不参与 `verify`。 |

Spring Boot 父 POM 的 `pluginManagement` 还管理其他插件及版本；仅在某个项目实际声明或调用相应 goal 时生效，不能把它们都视作 `verify` 的执行步骤。本项目没有单独绑定 JaCoCo 或 Failsafe。

## 环境与质量配置

- 使用 JDK 25、Maven 3.10+；在 `~/.m2/toolchains.xml` 配置提供版本 `25` 的 JDK，并让 `JAVA_HOME` 指向 JDK 25。`ss-validation-api:2.0.2` 和 `ss-codestyle:1.2` 由 Maven Central 提供。
- YAML 格式化需要 Node.js。真实 Redis 测试需要本机 `redis-server`，或用 `-Dmountain3.redis-server=/absolute/path/to/redis-server` 指定。
- 复制 `assets/quality/sonar/sonar-local.properties.example` 为 `assets/quality/sonar/sonar-local.properties` 并设置仅本人可读；填写 `sonar.host.url` 和 `sonar.token`，也可用 `SONAR_HOST_URL` / `SONAR_TOKEN` 或 `-Dsonar.*`。参数优先级为 Maven `-D` > 环境变量 > 本机文件；`.mvn/maven.config` 中的 `-Dsonar.*` 也属于 Maven 参数。本机文件不提交到 Git。临时离线检查可用 `-Dsonar.skip=true`，但这不代表完整质量门禁通过。
- 父 POM 提供 Sonar 的 Java 版本、编码、等待质量门禁和 JRE 配置。框架自己的 `assets/quality/sonar/project.properties` 定义项目键、覆盖率排除及规则例外。框架门禁要求全代码与新增代码问题数均为 0、新增代码重复率不高于 3%、新增安全热点审查率 100%。门禁保留 20% 的覆盖率条件，框架配置将全部源码排除出覆盖率统计。服务端实际指标及小规模新增代码豁免设置决定适用条件。
- 框架在 SonarQube 项目中绑定内置 Java 规则集 `Sonar way comprehensive`。管理员通过 `python3 scripts/configure-sonar.py` 绑定规则集、按 `assets/quality/sonar/quality-gate.json` 同步并绑定 `Mountain 3 Full Code` 门禁。`--check` 用于只读核对。同步需要管理权限，可临时提供 `SONAR_ADMIN_TOKEN`，日常扫描只需分析令牌。
- 下游项目通过 `python3 scripts/configure-sonar.py --project-dir /path/to/project` 应用相同的规则集与门禁。脚本从下游的 `assets/quality/sonar/project.properties` 读取项目键，从同目录的 `sonar-local.properties` 或环境变量读取连接配置。下游如需覆盖门禁，可在同目录提供完整的 `quality-gate.json` 并指定独立的门禁名称。

工具链配置示例：

```xml
<toolchains>
    <toolchain>
        <type>jdk</type>
        <provides><version>25</version></provides>
        <configuration><jdkHome>/absolute/path/to/jdk-25</jdkHome></configuration>
    </toolchain>
</toolchains>
```

首次配置本机 Sonar 连接：

```sh
cp -n assets/quality/sonar/sonar-local.properties.example assets/quality/sonar/sonar-local.properties
chmod 600 assets/quality/sonar/sonar-local.properties
```

## 常用命令与提交钩子

```sh
./run.sh verify          # clean verify，编译测试源码
./run.sh package         # clean package，跳过用例执行
./run.sh install         # clean install，跳过用例执行
./run.sh verify-install  # clean install，执行用例
./run.sh verify -Dsonar.skip=true  # 仅执行本地质量检查
mvn -N spotless:apply                    # 根目录配置递归格式化项目文件
mvn -N spotless:check                    # 按相同配置检查格式
mvn checkstyle:check                     # 只运行 Checkstyle 检查
./scripts/rewrite-checkstyle.sh --dry-run # 只预览 recipe 变更
./scripts/rewrite-checkstyle.sh           # 修复、格式化，再运行 Checkstyle
```

`run.sh` 支持在子命令后传入 Maven 参数，四种模式均编译测试源码。可通过 `MOUNTAIN_JAVA_HOME`、`MOUNTAIN_MAVEN_BIN`、`MOUNTAIN_NODE_BIN_DIR` 指定工具链。默认沿用 `JAVA_HOME` 和 `PATH`，macOS 上未设置 `JAVA_HOME` 时自动查找 JDK 25。

`rewrite:dryRun` 会先 fork Maven 生命周期，所以预览脚本用 `-P '!maven-rewrite,!maven-spotless'` 停用自动改写。直接调用 `mvn rewrite:dryRun` 不具备这层保护。

`./init.sh` 安装 `assets/pre-commit`。提交钩子只格式化已暂存的受支持文件并重新暂存；同一文件存在未暂存改动时会停止。随后执行跳过测试源码编译/测试执行的 `verify`，同时停用 Rewrite 自动修复并通过 `-Dspotless.apply.skip=true` 跳过自动格式化，但保留 Checkstyle、PMD、SpotBugs、Spotless check 与 Sonar 门禁，避免验证阶段再次改写暂存内容。钩子可用 `MOUNTAIN_JAVA_HOME`、`MOUNTAIN_MAVEN_BIN` 指定 JDK 和 Maven；macOS 默认查找 JDK 25，其他系统沿用当前 `JAVA_HOME`；找不到 Node 时可用 `MOUNTAIN_NODE_BIN_DIR` 指定。

Eclipse 使用支持 Java 25 的版本，将 JavaSE-25 映射到 JDK 25，安装上述 SpotBugs 插件和连接器，再导入 Maven 模块并执行 Maven → Update Project。缺少连接器时应安装，不能将配置提示设为 Ignore。

## Maven Central 发布

在根目录启用 `central-release`。构建会运行测试及现有质量检查，为 28 个 JAR 模块生成源码包和 Javadoc，为父 POM 和所有子模块产物生成 GPG 签名。发布前需准备可用于签名的 GPG 密钥，并让 Central 可查询对应的公钥。

```sh
mvn -B -P 'central-release,!maven-rewrite' -Dspotless.apply.skip=true -DskipUpload=true clean deploy
```

此命令保留格式检查，生成 `target/central-publishing/central-bundle.zip`。可以将该压缩包上传至 Central Portal，等待状态变为 `VALIDATED` 后在 Portal 发布。也可以在本机 Maven `settings.xml` 中配置服务器 ID `central` 及 Portal 用户令牌，再用相同命令去掉 `-DskipUpload=true` 上传并等待校验。令牌由本机 Maven 配置提供。 [Central 发布插件](https://central.sonatype.org/publish/publish-portal-maven/) · [Central Portal 上传](https://central.sonatype.org/publish/publish-portal-upload/)

参考：[Maven 生命周期](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html)、[Maven profiles](https://maven.apache.org/guides/introduction/introduction-to-profiles)、[OpenRewrite Maven 插件](https://docs.openrewrite.org/reference/rewrite-maven-plugin)、[Spotless Maven 插件](https://github.com/diffplug/spotless/blob/main/plugin-maven/README.md)。
