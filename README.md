# ss-mountain3

Mountain 是基于 Spring Boot 的模块化 Java 后端开发框架，提供基础工具、参数校验、Web、数据库访问、缓存、消息、任务和事件等能力，业务项目可按需引入子模块。

V3 当前版本为 `3.0.8`，使用 Java 25、Spring Boot 4.1.2。V1、V2 使用原项目 `ss-mountain`，V2 最新版本系列为 **v2.7.x**；本文以旧项目当前源码 **2.7.3** 为迁移对照。

## 一、框架介绍和功能清单

### 模块一览

以下模块的 Maven 坐标均为 `com.sunnysuperman:ss-mountain3-<模块名>:3.0.8`。Java 包名以 `com.sunnysuperman.mountain` 开头，配置以 `ss-mountain.*` 开头。

| 模块 | 功能与主要入口 |
| --- | --- |
| `lang` | 基础工具：`Obj` / `Objs`、`Str`、`Bool`、`Num`、`Dates`、`Colls`、`Arrays`、`Url`、`Base62`、`Jsons`、`IOUtil`、`R`、`ProcessUtil`、`Retryer`；分页、枚举、业务异常、ID、线程池及循环任务。 |
| `boot` | Spring Boot 应用基础：`BootProperties`、`EnvHelper`、静态组件查找 `ComponentManager` 与延迟缓存 `ComponentHolder`；开发者模式 `ss-mountain.boot.development`，扫描包默认取启动应用的组件扫描范围，可用 `ss-mountain.boot.scan-packages` 覆盖。 |
| `locale` | 国际化资源及消息解析：自动配置 `LocaleBundles`、`ErrorLocaleBundle`；默认加载 classpath 中的 `res/locale/*.properties`，可用 `@EnableLocales` 指定启用语言和默认语言。 |
| `test` | 测试辅助：`Tester`、断言、打印、交互输入、异步等待、临时文件和下载；`ApiFactory`、`BuiltinApiMock` 等接口测试工具。 |
| `validation` | Mountain Jakarta Validation Provider、方法校验、MVC 请求体转换、手动校验与嵌套 `Validated` 回调。经 Java SPI 选择 Provider，注解 API 来自独立项目 `ss-validation-api`。 |
| `httpclient` | HTTP 请求、JSON / 表单 / 文件上传、下载、超时及代理配置：`HttpClient`、`RequestOptions`、`HttpDownloadOptions`。 |
| `task` | 异步、延迟与并行任务：`TaskHelper.addTask` / `scheduleTask` / `runInParallel`；可配置普通、调度、并行线程池。 |
| `web` | `AbstractController`、`DefaultExceptionResolver`、`DefaultInterceptor`（业务继承）、`web.context` 中的 `Context` / `ContextThreadLocal`、跨域、开发接口控制、常用 ID 请求对象和响应视图。可搭配 Spring Boot 原生校验或 Mountain 校验。 [校验接入](docs/validation.md) |
| `repository` | 仓储抽象：`CRUDRepository`、实体及字段注解、分页查询支持。 |
| `db` | JDBC / ORM 实现：`DBRepository`、`DBCRUDRepository`、`PrimaryDBRepository`、实体映射、字段转换和 `SqlBuilder`。 |
| `transaction` | 事务编排：`TransactionHelper`、`TransactionAwareWork`，支持事务前、事务内、提交后操作。 |
| `lock` | 分布式锁接口：`LockHelper`、`@LockKey`，支持单键及多键加锁。 |
| `lock-redis` | Redis 分布式锁实现：`RedisLockHelper`。 |
| `cache` | 缓存抽象：`CacheFactory`、`Cache`、`CachePolicy`、数据提供器及序列化转换器。 |
| `cache-redis` | Redis 缓存实现：`RedisCacheFactory`；直接 Redis 操作：`RedisClient`。 |
| `localcache` | Redis 协调的本地缓存：`RedisLocalCacheFactory`、`RedisLocalCache`。 |
| `mq` | 消息队列接口：`MQProducer`、`MQProduceOptions`、`@MessageListener`、`MsgListener`。 |
| `mq-rocketmq4` | RocketMQ 4.x 实例接入，使用 TCP NameServer 接入点，分别配置生产者和消费者。 |
| `mq-rocketmq5` | RocketMQ 5.x 实例接入，使用 gRPC Proxy 接入点，分别配置生产者和消费者。 |
| `job` | 定时任务接口：`JobExecutor`、`LoopJobExecutor`、`JobLogger`。 |
| `job-xxl` | XXL-JOB 调度实现及执行器注册。 |
| `evt` | 可靠事件：`EvtPublisher`、`@EvtListener`、`EvtRepository`，配合持久化、MQ 和调度处理事件及重试。 |
| `localevent` | 进程内事件：`LocalEventPublisher`、`LocalEventSubscriberManager`。 |
| `es8` | Elasticsearch 8 全文搜索：`SearchHelper`，支持保存、删除、计数、列表与分页检索。 |
| `file` | 文件及临时文件管理、下载：`FileHelper`、`FileDownloader`。 |
| `export` | 异步导出：`GenericExportService`、`ExportJob` / `ExportJobRepository`、`ExportJobExecutor`、Excel 导出任务。 |
| `randomid` | 随机 ID 分配：`RandomIdGeneratorFactory`、`RandomIdGenerator`；配合数据库和定时任务使用。 |
| `excel` | Excel 读写：`ExcelUtils`、`ExcelReader`、`@ExcelColumn`，支持逐行或分批处理。 |

### 常用基础能力

- 分页：`Page` / `PullPage`、`PageRequest` / `PullPageRequest`、`PageQuery` / `PullPageQuery`、`PageHelper` / `PullPageHelper`、`MarkerUtils`。
- 模型与异常：`DataHolder`、`BoolHolder`、`Options`、`SameAware`、`ApiResult`、`ServiceException`、`ServiceExceptions`、`Exceptions`。
- 并发与循环：`BooleanLock`、`Flag`、`LoopExecutor` / `InterruptableLoopExecutor`、`TaskEngine`。
- 无数据库依赖的 ID：`ObjectId`、`ObjectIdGeneratorFactory`。
- 测试：继承 `Tester`，使用断言、`print`、`prompt`、`waitUntilTrue` / `waitAMoment`、`newFile` / `downloadFile` / `openFile`。

## 二、编译

在项目根目录可执行以下命令。

```sh
./run.sh verify          # 全量修复与检查，跳过用例执行
./run.sh package         # 编译并打包，跳过用例执行
./run.sh install         # 全量验证并安装到本地 Maven 仓库，跳过用例执行
./run.sh verify-install  # 全量验证并安装到本地 Maven 仓库，执行用例
```

先将 `assets/quality/sonar/sonar.properties.example` 复制为同目录的 `sonar.properties`。连接信息可写入该文件，也可使用 `SONAR_HOST_URL` 和 `SONAR_TOKEN`。`quality-gate.json` 定义门禁条件和要绑定的 Java 规则集。在仓库根目录运行以下命令可只读核对服务端配置。

```sh
mvn -N ss-quality:sonar-configure -Dss.quality.sonar.sync=check
```

`./run.sh verify` 在 Sonar 扫描前自动同步差异。`managedByProjectKey` 指定由本项目管理共享门禁条件。同步使用有配置权限的 SonarQube 令牌，优先读取 `SONAR_ADMIN_TOKEN`。
