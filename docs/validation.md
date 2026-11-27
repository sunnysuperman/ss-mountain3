# Spring MVC 与 Mountain 校验链路

本文描述 Mountain 3 在 Spring Boot 4.1.2 和 Spring MVC 7.0.10 下的行为。校验注解使用 `jakarta.validation`，Mountain 转换注解及回调接口来自 `ss-validation-api`。

## 选择校验模式

| 模式 | 应用依赖 | MVC Controller 上的 Spring `@Validated` |
| --- | --- | --- |
| Spring Boot 原生校验 | `ss-mountain3-web` 和 `spring-boot-starter-validation` | 按 Spring 的默认规则使用，支持分组和标准方法校验 |
| Mountain 校验 | `ss-mountain3-web` 和显式声明的 `ss-mountain3-validation` | 启用 Mountain Advisor 后，开发模式的 Controller 检查会报告类、映射方法和方法参数上的 `@Validated` |

`ss-mountain3-web` 提供 Jakarta 校验 API 和异常响应映射。应用选择约束实现，Web 不传递引入 Mountain Provider 或 Hibernate Validator。升级时，原来通过 Web 传递使用 Mountain 的应用需要显式引入 `ss-mountain3-validation`。只有引入了校验实现，Jakarta 注解才会执行约束校验。 [Web 依赖](../ss-mountain3-web/pom.xml) · [Web 开发检查](../ss-mountain3-web/src/main/java/com/sunnysuperman/mountain/web/autoconfig/WebValidationAutoConfiguration.java)

## 三种校验相关操作

- **Mountain 转换**由 `ConversionProcessor` 执行，例如 `@TrimToNull` 把空白字符串转换为 `null`。
- **Jakarta 约束校验**检查 `@NotNull`、`@Positive` 等约束，具体实现可以是 Mountain 或 Hibernate Validator。
- **Mountain 回调**由 `ValidatedProcessor` 调用对象的 `com.sunnysuperman.validation.api.Validated.validate()`，并通过 `@Valid` 级联到子对象。

## 两层校验分别做什么

Spring MVC 先解析 HTTP 请求并绑定控制器参数。它可以在绑定单个对象时校验，也可以在调用控制器前校验整个方法的入参。这两个阶段由 MVC 决定是否执行。 [Spring MVC 校验](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html)

Validation 模块在两个位置接入。Servlet MVC 应用中，`MountainMvcConversionAdvisor` 在消息转换器读出对象后、MVC 校验前执行 Mountain 转换。`MountainValidationAdvisor` 则在调用匹配的 Spring 代理方法时处理转换、Jakarta 方法校验和 `Validated.validate()`。输入触发条件包括 `@Valid`、Jakarta 约束及 Mountain 转换注解。 [MVC 转换自动配置](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainMvcValidationAutoConfiguration.java) · [Mountain 方法代理](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainValidationAdvisor.java)

非 Web 应用可以单独引入 `ss-mountain3-validation`，使用 `ValidationHelper` 或 Spring 方法代理。Servlet MVC 是 Validation 的可选依赖。MVC 转换自动配置与可被组件扫描发现的 Advice 都受 Servlet MVC 条件控制。 [Validation 依赖](../ss-mountain3-validation/pom.xml) · [MVC 转换 Advice](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/web/MountainMvcConversionAdvisor.java)

```mermaid
flowchart TD
    A["HTTP 请求"] --> B["MVC 解析参数、绑定对象和类型转换"]
    B --> C["消息转换器读取对象后，可执行 Mountain 转换"]
    C --> D["MVC 对单个绑定对象校验（适用时）"]
    D --> E["MVC 方法入参校验（适用时）"]
    E --> F["MVC 调用控制器，进入 Spring 代理（如已代理）"]
    F --> G["Mountain 处理入参并执行 Validated 回调"]
    G --> H["调用控制器方法"]
    H --> I["Mountain 返回值处理（可选）"]
    I --> J["MVC 方法返回值校验（适用时）"]
    J --> K["写出响应"]
```

图中条件阶段只在匹配时发生。参数绑定阶段还会处理缺参、类型不匹配和读取失败。MVC 入参校验一旦抛异常，控制器代理和业务方法都还没被调用。即使两层使用同一个 Jakarta Provider，MVC 和代理也可以分别调用它，异常类型由发现违规的一层决定。 [Spring 7.0.10 控制器调用顺序](https://github.com/spring-projects/spring-framework/blob/v7.0.10/spring-web/src/main/java/org/springframework/web/method/support/InvocableHandlerMethod.java)

## 依赖组合与 Jakarta Provider

下表中的应用均显式依赖 `ss-mountain3-validation`，且使用框架默认装配。表里的 Hibernate 指兼容 Jakarta 的 Hibernate Validator。

| 运行时依赖 | Mountain 代理和 `ValidationHelper` 的约束实现 | MVC 的约束实现 |
| --- | --- | --- |
| 没有 `spring-boot-validation`，没有 Hibernate | Mountain | MVC 自建 Validator，通过 Java SPI 找到 Mountain |
| 有 `spring-boot-validation`，没有 Hibernate | Mountain | Boot 的 `ValidatorAdapter` 委托给 Mountain |
| 没有 `spring-boot-validation`，有 Hibernate | 默认选 Hibernate | MVC 自建 Validator，独立通过 SPI 选择。最小复现中 MVC 用 Mountain，代理用 Hibernate |
| 有 `spring-boot-validation`，有 Hibernate | 默认选 Hibernate | Boot 的 `ValidatorAdapter` 委托给相同的 Hibernate Validator |

`spring-boot-validation` 影响 MVC Validator 的装配，也提供 Spring 标准的校验 AOP 自动配置。Mountain 的 MVC 转换通知、方法代理和回调分别由 Mountain 模块注册。引入 Hibernate 只会替换相应入口的 Jakarta 约束实现。使用相同的合法请求体验证这四组组合时，Mountain 的转换和回调都执行了。 [Mountain Provider 解析](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainValidationProviderResolver.java) · [Boot ValidatorAdapter](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/validation/autoconfigure/ValidatorAdapter.html)

## MVC 如何选择校验方式

| 条件 | 校验位置 | 约束失败时 |
| --- | --- | --- |
| DTO 参数使用 `@Valid` 或参数级 Spring `@Validated`，方法本身未触发 MVC 方法校验 | `WebDataBinder` 在参数绑定时校验该对象 | 通常抛 `MethodArgumentNotValidException`。参数后紧邻 `Errors` 或 `BindingResult` 时，错误可以留在该对象里 |
| 参数上直接声明 `@NotNull`、`@Positive`、`@Size` 等 Jakarta 约束，或参数容器元素触发方法校验 | MVC 在绑定完所有参数后，调用 `HandlerMethodValidator`；同时处理该方法里适用的 `@Valid` 级联 | 通常抛 `HandlerMethodValidationException`。只有全部相关错误都能放进对应的 `BindingResult` 时才继续调用 |
| Spring 原生模式下，控制器类标注 Spring `@Validated` | MVC 跳过自己的方法校验。绑定器的单对象校验仍按参数声明工作。Spring 标准校验 AOP 可以接管方法校验 | Spring 标准校验 AOP 默认抛 `ConstraintViolationException` |

普通 DTO 上的 `@Valid` 用来级联，并不会单独触发 MVC 方法校验。参数级的直接约束以及特定容器上的 `@Valid` 或元素约束会改变方法校验决策。Spring 的 `@Validated`、Jakarta 的 `@Valid` 和 Mountain 的 `Validated` 接口分别用于选择 Spring 校验、声明级联和执行业务校验回调。 [Spring MVC 校验](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html) · [Spring 7.0.10 方法校验条件](https://github.com/spring-projects/spring-framework/blob/v7.0.10/spring-web/src/main/java/org/springframework/web/method/HandlerMethod.java)

### `@Validated` 的声明位置

- **控制器类上**。MVC 跳过内置的方法校验，绑定器仍可校验 `@Valid @RequestBody`。Mountain Advisor 按原有的约束、级联和转换注解判断是否匹配。
- **控制器参数上**。例如 `@Validated(Create.class) @RequestBody Dto dto`，可以给 MVC 绑定校验指定组。仅有参数级 `@Validated` 不会触发 Mountain Advisor。
- **控制器方法上**。可以给已启用的 MVC 方法校验指定组。Mountain Advisor 自己调用 Jakarta 方法校验时使用默认组。

以上三个位置的声明都可以用于 Spring 原生模式。启用 Boot 校验自动配置时，类级 `@Validated` 可以触发 Spring 标准校验 AOP。它默认抛 `ConstraintViolationException`，启用违规结果适配时则抛 `MethodValidationException`。

同时启用 Web 和 Mountain Advisor 时，`ss-mountain.boot.development=true` 的应用在就绪事件后，由现有的 `controllerChecks` 后台线程检查 MVC Controller 这三个位置上的 `@Validated`。严格模式会沿用现有检查的退出处理，非严格模式记录错误。关闭开发模式后不执行该检查。Service 和 `@ConfigurationProperties` 等 Bean 各自按对应的 Spring 规则处理。 [Spring MVC 校验](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html) · [Spring 标准校验 AOP](https://docs.spring.io/spring-framework/docs/7.0.10/javadoc-api/org/springframework/validation/beanvalidation/MethodValidationPostProcessor.html) · [Web 开发检查](../ss-mountain3-web/src/main/java/com/sunnysuperman/mountain/web/autoconfig/WebValidationAutoConfiguration.java)

## 各类控制器参数

| 参数 | MVC 如何取得 Java 值 | 校验和 Mountain 转换 |
| --- | --- | --- |
| `@RequestBody` | `HttpMessageConverter` 从请求体反序列化 | 读出对象后运行 Mountain 的 `RequestBodyAdvice`，再进入绑定器校验或 MVC 方法校验。进入代理后执行适用的 `Validated.validate()` |
| `@RequestParam`、`@PathVariable`、`@RequestHeader`、`@CookieValue`、`@MatrixVariable` | MVC 解析对应的 HTTP 值，再按目标类型转换，如把 `"0"` 转成 `Long` | 绑定成功后，直接标在参数上的约束可触发 MVC 方法校验。通过 MVC 后，符合条件的参数才在 Mountain 代理内转换及校验 |
| `@ModelAttribute`，包括 MVC 隐式识别的模型对象 | `WebDataBinder` 从请求参数等来源构造并绑定对象 | `@Valid` 或参数级 `@Validated` 可触发绑定校验。`@ModelAttribute` 不经过消息转换器的 `afterBodyRead`。Mountain 字段转换可以在后续代理中执行 |
| `@RequestPart` 的 JSON 等结构化分段 | MVC 通过消息转换器读取分段 | 读出对象后可运行 Mountain 的 `afterBodyRead`。`@Valid` 可触发绑定或方法校验。方法没有 `@RequestBody` 时，Mountain 代理还可能再次扫描这个参数 |
| `@RequestPart MultipartFile`、`Part` | MVC 直接从 multipart 请求取得文件或分段 | 直接解析的文件对象不走 `afterBodyRead`。方法参数上适用的约束仍可校验该对象 |
| `HttpEntity<T>`、`RequestEntity<T>` | MVC 先通过消息转换器读取 body，再封装请求对象 | 读取 body 时可运行 `afterBodyRead`。仅使用包装类型不会触发与 `@Valid @RequestBody` 相同的对象校验 |
| `@RequestAttribute`、`@SessionAttribute`、Servlet 请求对象等 | MVC 取现有属性或注入基础设施对象 | 参数解析本身不会启动 Mountain 转换。是否有方法校验取决于参数实际声明的约束及代理是否匹配 |

MVC 的类型转换和 Mountain 的值转换处于不同阶段。`@RequestParam Long id` 的字符串转数字由 MVC 完成。`@TrimToNull`、`@EmptyToNull` 等由 Mountain 的 `ConversionProcessor` 应用，转换器通过 Java SPI 注册。对于普通查询参数，MVC 校验看到的是 Spring 绑定后的值，代理校验看到的是进一步经过 Mountain 转换的值。例如无 body 的方法声明 `@RequestParam @TrimToNull @NotNull String name` 时，空白字符串可以先通过 MVC 的 `@NotNull`，进入代理后才转成 `null` 并触发 `ValidationsException`。 [Spring MVC 参数类型转换](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/typeconversion.html) · [Mountain 转换处理](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/ConversionProcessor.java)

### 请求体和 `BindingResult`

1. MVC 先读取请求体。必填 body 缺失或 JSON 无法读取时，通常在这里抛 `HttpMessageNotReadableException`。允许空 body 时，可以得到 `null`。
2. 消息转换器读出对象后，`MountainMvcConversionAdvisor.afterBodyRead()` 调用 `ConversionProcessor.process()`。因此由 `@TrimToNull` 转成 `null` 的空白字段，会以 `null` 参加后续 MVC 校验。可变 Bean 通过 setter 写回变化的值，record 有变化时会构造并传递新实例。
3. MVC 允许调用控制器后才进入代理。Mountain 代理发现 `@RequestBody` 后紧邻的 `Errors` 或 `BindingResult` 有错误时，会跳过该 body 的 `Validated.validate()`。控制器可以接收对象和绑定结果并自行处理。
4. 需要级联时使用 `@Valid`。Mountain 的回调按子对象先、父对象后的顺序执行，同一次处理中的同一实例最多执行一次。

[Spring 7.0.10 请求体绑定](https://github.com/spring-projects/spring-framework/blob/v7.0.10/spring-webmvc/src/main/java/org/springframework/web/servlet/mvc/method/annotation/RequestResponseBodyMethodProcessor.java) · [Mountain 回调处理](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/ValidatedProcessor.java) · [请求体验证测试](../ss-mountain3-validation/src/test/java/com/sunnysuperman/mountain/validation/web/MvcValidationFlowTest.java)

### 同一方法混用 body 和其他参数

以 Mountain 模式下的 `(@Valid @RequestBody Dto dto, @RequestParam @Positive Long id)` 为例。

| 步骤 | 当前行为 |
| --- | --- |
| body 的 Mountain 前置转换 | Web 模块的 `RequestBodyAdvice` 已注册且读出了 body 对象时，在 MVC 绑定阶段执行 |
| MVC 的 Jakarta 约束校验 | `id` 的 `@Positive` 触发 MVC 方法校验，MVC 同时级联校验 body DTO。`id=0` 会在进入 Mountain 代理前被拒绝 |
| Mountain 代理中的入参转换和 Jakarta 方法校验 | 只要方法签名存在 `@RequestBody`，两项都会对**整组参数**跳过。也就是说，非 body 参数上的 Mountain 转换注解不会在代理中应用 |
| Mountain 的 `Validated.validate()` 回调 | 回调在跳过上述两项之后仍会被检查。方法须先进入 Mountain 代理，参数须符合回调条件，对象须实现回调接口。body 后紧邻的 `BindingResult` 有错误时，跳过该 body 的回调 |

类级 `@Validated` 会关闭 MVC 自带的方法校验。带该注解的混合签名中，合法 body 可以完成转换和回调，但在没有 Spring 标准 AOP 的情况下，`id=0` 也可能进入控制器。因此 Mountain 模式的开发检查会报告 Controller 上的这类声明。直接用 Java 调用签名含 `@RequestBody` 的 Mountain 代理方法时，签名判断仍然成立，HTTP 的前置转换和绑定阶段则不会发生。 [Mountain 方法代理](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainValidationAdvisor.java) · [Web 开发检查](../ss-mountain3-web/src/main/java/com/sunnysuperman/mountain/web/autoconfig/WebValidationAutoConfiguration.java) · [MVC 转换通知](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/web/MountainMvcConversionAdvisor.java)

### 其他会跳过 Mountain 处理的情况

- 方法没有经过 Spring 代理，例如用 `new` 创建对象、同类自调用，或者方法没有匹配 Mountain Advisor。这时不会进入 Mountain 的代理阶段。HTTP 请求仍可经过 MVC 的绑定、请求体转换通知和校验。
- 只有 `@RequestBody` 不能保证方法被 Mountain 代理。普通非 body 参数即使实现了 `Validated`，只声明 `@NotNull` 等直接约束也不能触发回调，需要 `@Valid` 级联。没有 `@RequestBody` 时，代理也没有针对 `@ModelAttribute` 或 `@RequestPart` 的 `BindingResult` 跳过规则，仍可能抛出 `ValidationsException`。
- 直接调用 `jakarta.validation.Validator.validate()` 只检查约束。需要完整的转换、约束校验和回调时调用 `ValidationHelper.validate()`。
- 配置属性绑定有自己的 Mountain Advisor。Mountain 在绑定过程中转换，有 `@Validated` 时依赖 Boot 的绑定校验流程，没有时由 Advisor 调用注入的 Jakarta Validator。绑定成功后执行适用的回调。

[Mountain 方法代理](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainValidationAdvisor.java) · [手动校验入口](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/ValidationHelper.java) · [配置绑定 Advisor](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainConfigurationPropertiesAdvisor.java)

## 异常从哪里出来

| 环节 | 异常 | 默认 Web 解析结果 |
| --- | --- | --- |
| MVC 请求体或绑定对象校验 | `MethodArgumentNotValidException` | 有字段错误时返回字段和消息，没有字段错误时使用通用参数错误 |
| MVC 方法入参校验 | `HandlerMethodValidationException` | 参数错误，优先使用字段或参数名和消息 |
| Mountain 代理或手动校验发现约束违规 | `com.sunnysuperman.validation.api.exception.ValidationsException` | 使用 `invalidFieldName` 和 `invalidMessage`。没有字段路径时使用 `request` |
| Spring 标准校验 AOP 发现约束违规 | 默认是 `jakarta.validation.ConstraintViolationException` | 当前由 Jakarta `ValidationException` 分支转换为参数错误 |
| MVC 读取请求体或转换控制器参数失败 | `HttpMessageNotReadableException`、`MethodArgumentTypeMismatchException` | 通用参数错误 |
| MVC 请求解析抛出 Servlet 异常，如必填请求参数缺失 | 例如 `MissingServletRequestParameterException` | 进入 HTTP 状态处理。普通 Servlet 请求错误返回 400，路径不存在和方法不支持分别处理为 404 和 405 |
| Jakarta Provider 本身抛错 | `jakarta.validation.ValidationException` 及其子类 | 当前默认解析器会映射成参数错误。约束类型声明错误等 Provider 异常也会命中这一分支 |

默认解析器处理业务错误时通常输出 HTTP 200 和业务错误体。上表中的异常类型描述的是进入解析器前的原因。业务异常的包装和响应由 Web 层负责。 [默认异常解析器](../ss-mountain3-web/src/main/java/com/sunnysuperman/mountain/web/DefaultExceptionResolver.java) · [手动校验入口](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/ValidationHelper.java)

假设创建资源的接口使用 `@Valid @RequestBody` 校验 DTO，缺少必填字段时会抛 `MethodArgumentNotValidException`。如果查询接口的 ID 参数标注了 `@Positive`，MVC 会先把字符串 `"0"` 转成 `Long`，再在调用代理前抛 `HandlerMethodValidationException`。直接调用 Spring 容器里已代理的控制器方法并传入 `0L`，约束违规会由 Mountain 代理抛出 `ValidationsException`。 [Spring 7.0.10 控制器调用顺序](https://github.com/spring-projects/spring-framework/blob/v7.0.10/spring-web/src/main/java/org/springframework/web/method/support/InvocableHandlerMethod.java)

### 返回值校验

Mountain 的返回值处理通过 `ss-mountain.validation.process-return-value=true` 开启，默认关闭。对匹配的返回值约束，它在控制器方法执行后检查返回值。带 `@Valid` 的返回值会按条件先转换，再校验并执行回调。MVC 的返回值校验独立判断是否启用，并在代理返回后执行。MVC 返回值约束失败时，默认解析器按系统错误处理。若先由 Mountain 代理发现违规，则仍是 `ValidationsException`，遵循上表当前的 Web 映射。 [Mountain 方法代理](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainValidationAdvisor.java) · [默认异常解析器](../ss-mountain3-web/src/main/java/com/sunnysuperman/mountain/web/DefaultExceptionResolver.java)

## `mvcValidator` 和 `mountainValidator` 的注入

`mvcValidator` 是 MVC 配置给绑定器及 MVC 方法校验使用的 Bean。在缺少 Boot 的 `spring-boot-validation` 模块、且应用没有通过 MVC 配置指定校验器时，MVC 会退回到 `OptionalValidatorFactoryBean`。它也实现了 Jakarta `Validator`。此时 `mountainValidator` 和 `mvcValidator` 可以同时成为 Jakarta `Validator` 候选项。未指定主 Bean 时，`ValidationHelper`、方法 Advisor 或配置绑定 Advisor 按类型注入就可能遇到 `NoUniqueBeanDefinitionException`，使应用启动失败。 [Spring 7.0.10 MVC 默认 Validator](https://github.com/spring-projects/spring-framework/blob/v7.0.10/spring-webmvc/src/main/java/org/springframework/web/servlet/config/annotation/WebMvcConfigurationSupport.java)

框架自动创建的 `mountainValidator` 标记为 `@Primary`，使这些组件按类型注入时选中它。MVC 仍使用其配置选定的 `mvcValidator`。`@ConditionalOnMissingBean(jakarta.validation.Validator.class)` 保留了应用自定义 Validator 的入口。应用提供自己的 Jakarta Validator 后，框架会让出默认 Bean。如果自定义 Validator 还会与 MVC 的 Jakarta 候选项共存，应用需给自己希望注入的 Validator 标记 `@Primary`。 [Mountain 校验自动配置](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainValidationAutoConfiguration.java) · [Spring 的 `@Primary`](https://docs.spring.io/spring-framework/reference/core/beans/annotation-config/autowired-primary.html)

当应用需要 MVC 和 Mountain 代理共享同一个定制 Validator 时，可用 `WebMvcConfigurer.getValidator()` 为 MVC 显式选择 Spring Validator 或相应适配器，并将对应的 Jakarta Validator 注册为框架按类型注入的候选项。单纯使用 `@Primary` 解决的是注入歧义。 [配置 MVC 校验](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-config/validation.html)

框架创建 `mountainValidator` 时，可通过 `ValidationProviderResolver` 自定义 Jakarta Provider 选择。默认解析器优先使用唯一的外部 Provider，缺少外部 Provider 时使用 Mountain 内置实现。MVC 另行创建的默认 Validator 有自己的工厂配置。 [Mountain Provider 解析](../ss-mountain3-validation/src/main/java/com/sunnysuperman/mountain/validation/MountainValidationProviderResolver.java)

回归测试覆盖纯 Spring 模式的分组和标准方法校验，也覆盖 Mountain 模式的双 Validator 注入、自定义 Validator 替换、请求体转换与回调及 Controller 注解检查。 [Spring 原生模式测试](../ss-mountain3-web/src/test/java/com/sunnysuperman/mountain/web/autoconfig/WebValidationAutoConfigurationTest.java) · [Mountain MVC 模式测试](../ss-mountain3-validation/src/test/java/com/sunnysuperman/mountain/validation/web/MvcValidationFlowTest.java)
