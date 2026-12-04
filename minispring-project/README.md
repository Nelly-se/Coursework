# MiniSpring 综合大作业

本项目按照任务书实现有限范围的 Java IoC/AOP 框架，并使用场地登记和图书借阅验证框架。当前已建立 Maven 多模块工程骨架，实现成员1步骤二至四的独立组件，以及步骤五中可独立完成的容器状态、注册限制和 Context 委托。尚未实现可获取 Bean 实例的完整容器、注解、业务或演示入口。

接手开发前请阅读 [成员1阶段性交接说明](HANDOFF.md)，其中区分当前已有接口、成员2—5的接入职责、验证基线和仓库提交清单。仓库已提供 `.gitignore` 排除各模块的构建产物与 IDE 本地配置。

## 环境要求

- JDK 21，`java`、`javac` 和 Maven 应使用同一套 JDK。
- Maven 3.9.x。
- 源文件和构建编码统一为 UTF-8。
- 测试依赖为 JUnit Jupiter 5.10.5，测试插件为 Maven Surefire 3.2.5。
- 首次构建需要本地 Maven 仓库已有所需依赖，或能从 Maven 仓库下载依赖。

检查环境：

```powershell
java -version
javac -version
mvn -version
```

## 模块及目录

| 模块 | 职责 | 依赖 |
| --- | --- | --- |
| minispring-core | 容器、依赖注入、作用域、生命周期、AOP、访问统计 | 仅 JDK |
| demo-venue | 内存场地登记业务 | minispring-core |
| demo-library | 内存图书借阅业务 | minispring-core |
| minispring-tests | 框架、业务及集成测试 | 核心和两个业务模块，JUnit 5；均为测试依赖 |

父工程的 `pom.xml` 负责声明四个模块、统一 Java 版本和基本构建插件版本。

核心和两个业务模块的正式代码分别放在各自的 `src/main/java` 目录。独立测试模块的测试类及辅助测试 Bean 放在 `minispring-tests/src/test/java`。当前核心和测试模块已有步骤二至四及步骤五独立部分的代码，两个业务模块的源码目录仍为空。

核心不能依赖业务模块；两个业务模块互不依赖。核心不得引入 Spring、Guice 等现成容器。业务通过公开入口、注解和作用域枚举使用框架，不直接操作框架内部组件。

## 构建与验收命令

以下命令在本项目父 `pom.xml` 所在目录执行。Windows PowerShell 可先切换目录：

```powershell
Set-Location 'F:\软件框架与设计模式实践\大作业\minispring-project'
```

检查模块配置：

```powershell
mvn validate
```

编译核心模块及其所需模块：

```powershell
mvn -pl minispring-core -am compile
```

执行测试模块及其所需模块的测试：

```powershell
mvn -pl minispring-tests -am test
```

完整清理、构建和验证：

```powershell
mvn clean verify
```

`-pl` 选择模块，`-am` 同时构建该模块需要的本工程模块。测试类采用 Surefire 默认识别的 `*Test` 命名，不配置跳过测试。

## 步骤二 Bean 定义与注册表

代码包名为 `edu.course.minispring`，本步骤只有三份核心源文件：

| 文件 | 职责 |
| --- | --- |
| ScopeType.java | 声明 SINGLETON、PROTOTYPE 两种作用域，供后续核心工厂选择策略 |
| BeanDefinition.java | 只读保存 Bean 名称、实现类和作用域，检查元数据参数非空 |
| BeanDefinitionRegistry.java | 保存定义、拒绝重名、查找名称和类型候选、按限定名称选择定义、清理定义 |

注册表提供以下方法，供后续核心工厂调用：

| 方法 | 规则 |
| --- | --- |
| `register(name, beanClass, scopeType)` | 只保存定义，不调用构造器，重名抛异常且不覆盖 |
| `getBeanDefinition(name)` | 按注册名称精确查找，不存在则报错 |
| `getBeanDefinitionsByType(requiredType)` | 使用 `requiredType.isAssignableFrom(beanClass)` 返回候选列表；不创建对象 |
| `resolveBeanDefinition(requiredType, qualifierName)` | 限定名称为 null 时要求恰好一个类型候选；否则按名称查找并校验类型 |
| `clear()` | 移除所有定义，供后续关闭流程使用 |

类型零候选报缺失，多候选报歧义并列出候选名称。有指定名称时，即使只有一个类型候选，也不会忽略指定名称而自动回退。返回的候选列表是新列表，调用方修改它不会修改注册表。

元数据为空等参数错误使用 `IllegalArgumentException`；重名、缺失、歧义和类型不兼容使用 `IllegalStateException`，消息包含相关名称或类型。不增加自定义异常体系。

此处的限定名称只是选择参数，尚未定义或读取 `@Qualifier` 注解。后续由成员2读取构造器参数注解，成员1的核心工厂再调用注册表选择定义。具体类、公有构造器及生命周期方法的检查仍由成员2在创建阶段实现；NEW/RUNNING/CLOSED 状态由核心工厂管理，不放入注册表。

`BeanDefinitionRegistryTest` 只验证注册表规则，包括注册不实例化、重名不覆盖、精确名称、接口和父类匹配、单候选、缺失、歧义、限定名称、类型错误、列表隔离和清理。不将这些独立测试记为完整的 T01、T05、T06；完整测试还需要实际容器和构造器注入。

## 步骤三 对象保存与作用域策略

新增代码同样位于 `edu.course.minispring` 包，使用普通类、接口和单线程 HashMap，不增加创建回调或插件注册机制。

| 文件 | 职责 |
| --- | --- |
| BeanInstance.java | 分别保存原始目标 target 和最终对外对象 exposedObject；未增强时两者可以相同 |
| Scope.java | 统一规定 find、save、clear 三个缓存操作 |
| SingletonScope.java | 按 Bean 名称保存 BeanInstance，并在后续查找时复用同一引用 |
| PrototypeScope.java | 始终不命中缓存，save 不保存引用，clear 无缓存可清理 |

作用域的 find 返回 null 只表示缓存未命中。后续核心工厂应在未命中时调用成员2创建并初始化目标，再由成员3决定是否包装代理，全部成功后才调用 save；对外使用 getExposedObject()，成员2的生命周期管理使用原始目标。当前尚未实现这条核心工厂流程。

每个容器应持有独立的 SingletonScope，其缓存是实例字段，不是 static。Scope.clear() 只释放缓存引用，不执行销毁方法；销毁回调仍由成员2负责，并应在关闭流程中先完成。PrototypeScope 不保留实例，不承担自动销毁职责。

Scope 的调用前提是核心工厂已完成名称查找，并传入成功创建的非空 BeanInstance。作用域内部不重复处理注册、容器状态和创建失败规则。BeanInstance 构造器拒绝空的目标或对外对象。

`ScopeTest` 验证目标与对外引用分离、未增强时引用相同、单例缓存复用、不同名称区分、不同作用域实例缓存隔离、缓存清理和 prototype 不保存实例。测试使用普通对象，不创建真实代理，不将本次结果记为完整 T02、T03，也不宣称已经验证构造或初始化次数。

## 步骤四 Bean 获取接口与访问统计

新增代码仍位于 `edu.course.minispring` 包，不增加外部依赖、并发统计或额外扩展机制。

| 文件 | 职责 |
| --- | --- |
| BeanFactory.java | 规定按名称和按类型获取 Bean 的两种方法 |
| BeanAccessStats.java | 使用普通 final 类及三个只读 long 字段提供统计快照 |
| MetricsBeanFactory.java | 组合一个 BeanFactory，委托获取并统计正常返回或失败次数 |

两种 getBean 方法均只增加一次 totalRequests，并直接调用被包装工厂的相同入口，不在装饰器中互相调用。使用 try/finally 记录是否正常返回：正常返回计为成功，异常退出计为失败；不捕获、包装或吞掉原异常，也不替换返回对象。一次调用结束后始终满足 totalRequests = successfulRequests + failedRequests。

调用 getBeanAccessStats() 不计数，每次返回新的快照。快照的字段为 private final，无修改方法，之前取得的快照不会随以后请求变化。

后续接入时，Context 的两种外部 getBean 调用通过装饰器，被包装的 DefaultBeanFactory 内部解析依赖直接调用自身，不绕回装饰器。注册、启动、关闭不经过此获取接口，因此不计数。容器状态检查由 DefaultBeanFactory 执行，统计装饰器不重复实现状态规则或实际 Bean 创建。

`MetricsBeanFactoryTest` 使用仅位于测试目录的手写 BeanFactory 替身，验证两种入口的委托次数、返回引用不变、原异常传播、两次成功一次失败、类型失败、快照不计数且保持不变，以及内部递归调用不经过装饰器。替身不包含反射创建或真实构造器注入，不进入核心生产代码。本次不将结果记为完整 T12、T13，实际容器、作用域和代理的统计集成仍待后续验证。

## 步骤五 当前可独立完成的部分

| 文件 | 已实现职责 |
| --- | --- |
| ContainerState.java | NEW、RUNNING、CLOSED 三个状态 |
| DefaultBeanFactory.java | 持有唯一一份状态和内部注册表，处理注册、启动及当前阶段的关闭清理 |
| MiniApplicationContext.java | 实现 AutoCloseable，向应用提供 register、start、close，并委托给核心工厂 |

规则如下：

| 状态 | register | start | close |
| --- | --- | --- | --- |
| NEW | 保存定义，重名报错 | 进入 RUNNING，不创建对象 | 清理定义，进入 CLOSED |
| RUNNING | 拒绝 | 拒绝重复启动 | 清理定义，进入 CLOSED |
| CLOSED | 拒绝 | 拒绝 | 直接返回 |

状态只在 DefaultBeanFactory 保存，Context 不复制状态，也不向业务暴露注册表。注册失败不会改变状态；start 不遍历注册定义、不调用 Bean 构造器。当前无法创建 Bean，因此 close 只清理定义，没有实例销毁可执行。

为了不使用占位获取方法，DefaultBeanFactory 当前只实现 AutoCloseable，尚未实现 BeanFactory；MiniApplicationContext 当前没有 getBean 或 getBeanAccessStats 方法。这是步骤五的部分实现，不是任务书最终 API 的完整交付。没有添加返回 null、抛出待实现异常或直接返回未增强目标的假获取流程，也没有实现替代成员2、3的创建器或代理工厂。

后续接入位置仍沿用设计草稿：

1. 成员2提供创建、初始化及销毁组件后，DefaultBeanFactory 实现 BeanFactory，增加两种 getBean 和内部 resolveDependency；核心工厂按定义选择 Scope，在未命中缓存时调用创建组件。
2. 初始化目标交给成员3的 wrapIfNecessary 处理，全部成功后保存 BeanInstance；类型获取校验最终对外对象是否兼容。
3. Context 内增加 MetricsBeanFactory 包装核心工厂，两种外部获取通过装饰器；内部依赖解析直接使用核心工厂。Context 再提供 getBeanAccessStats。
4. 关闭流程接入成员2的逆序销毁，在清缓存前处理单例目标，并使用 finally 确保清理引用和关闭状态；不能把当前清理定义当成完整生命周期验证。

`MiniApplicationContextStateTest` 通过真实 Context 验证注册和启动不实例化、重名拒绝、RUNNING/CLOSED 操作限制、重复关闭，以及 try-with-resources 正常和异常退出时关闭。尚不验证启动前或关闭后 getBean、成功获取统计、代理缓存或销毁回调。

## 两套业务的演示及测试状态

场地登记和图书借阅均尚未实现，因此当前没有可执行的业务演示入口或业务测试。对应成员交付并实际验证后，再补充各业务的准确演示或测试命令；不提前填写不存在的主类和测试类。

## 步骤一实际验证结果

2026年12月4日，在 Windows 11、JDK 21.0.8、Maven 3.9.16 环境执行 `mvn clean verify`，父工程和四个子模块均为 `SUCCESS`，最终为 `BUILD SUCCESS`，进程退出码为 0。

本次没有 Java 源码，也没有执行任何测试用例；仅验证了模块关系、依赖解析和空工程构建流程。首次构建因本地打包插件 3.4.1 缺少 POM 且仓库目录不可写而失败，改为本机缓存完整的 3.4.2 后，离线和普通构建均成功。命令启动时仍出现一行 `Access is denied.`，未阻止 Maven 后续构建，原因尚未定位。

## 步骤二实际验证结果

2026年12月4日，在相同 JDK 和 Maven 环境执行 `mvn clean verify`：`BeanDefinitionRegistryTest` 实际执行 14 项测试，失败 0、错误 0、跳过 0。父工程和四个子模块全部 `SUCCESS`，最终 `BUILD SUCCESS`，退出码为 0。

首次运行时，JUnit 5.10.2 所需的 Platform Launcher 1.10.2 不在本地缓存，且当前环境无法写入用户 Maven 仓库，因此测试没有启动。将父 POM 的 `junit.version` 调整为依赖缓存完整的 5.10.5 后，重新清理构建并执行上述 14 项测试，全部通过；没有跳过或禁用测试。

测试报告位于 `minispring-tests/target/surefire-reports/`。本次验证只覆盖注册表独立规则，没有覆盖实际构造器注入、作用域实例复用、生命周期、AOP 或访问统计。命令启动时仍有前述 `Access is denied.` 提示，但未阻止本次编译和测试。

## 步骤三实际验证结果

2026年12月4日，在相同 JDK 和 Maven 环境执行 `mvn clean verify`，步骤二的 `BeanDefinitionRegistryTest` 14 项和步骤三的 `ScopeTest` 9 项均通过：合计执行 23 项，失败 0、错误 0、跳过 0。父工程和四个子模块全部 `SUCCESS`，最终 `BUILD SUCCESS`，退出码为 0。

本次使用普通对象验证作用域缓存和目标/对外引用的保存，没有真实创建容器 Bean、执行初始化或生成代理，因此完整 T02、T03 仍待后续接入验证。命令启动时仍有前述 `Access is denied.` 提示，未影响本次构建和测试。

## 步骤四实际验证结果

2026年12月4日，在相同 JDK 和 Maven 环境执行 `mvn clean verify`。注册表测试 14 项、作用域测试 9 项和统计装饰器测试 10 项均通过：合计执行 33 项，失败 0、错误 0、跳过 0。父工程和四个子模块全部 `SUCCESS`，最终 `BUILD SUCCESS`，退出码为 0。

新增测试实际验证了两种获取入口的单次委托、成功/失败计数、原异常和返回引用保持不变、快照不计数及不随后续请求变化，并通过测试替身模拟内部递归调用不增加装饰器计数。完整 T12、T13 仍需真实 Context、DefaultBeanFactory、作用域和代理接入后验证。命令启动时仍有前述 `Access is denied.` 提示，未影响本次构建和测试。

## 步骤五独立部分实际验证结果

2026年12月4日，在相同 JDK 和 Maven 环境执行 `mvn clean verify`。新增 `MiniApplicationContextStateTest` 10 项全部通过，之前的注册表 14 项、作用域 9 项、统计装饰器 10 项也全部通过：合计执行 43 项，失败 0、错误 0、跳过 0。父工程和四个子模块全部 `SUCCESS`，最终 `BUILD SUCCESS`，退出码为 0。

本次只验证真实 Context 的注册、启动、关闭和状态限制，没有创建 Bean，也没有测试获取、依赖解析、真实代理或销毁回调。重复关闭测试不能代替 T08 的销毁次数和逆序验证；关闭后禁止获取的补充异常测试仍待 getBean 实现后执行。命令启动时仍有前述 `Access is denied.` 提示，未影响本次构建和测试。

## 当前范围与限制

- 当前已有 Bean 定义、注册表、对象保存、作用域策略、统计装饰器，以及 Context/核心工厂的注册和状态管理；Context 尚不提供获取或统计快照入口，不能运行任务书中的完整调用示例。
- 构建及独立测试通过也不表示完整 T01—T18 或业务情境已通过。
- 核心和两个业务模块没有直接放置测试类，会提示 `No tests to run`；已实现部分的测试集中在独立测试模块。空模块打包时可能提示 JAR 为空。
- 后续只实现任务书必做内容，暂不实现组件自动扫描和命令队列。
- 不开发前端、数据库、登录、HTTP API、真实邮件或短信，不加入并发容器管理、事务、类代理等超出范围的功能。
- 对象创建、生命周期和 AOP 尚待成员2、3接入，不使用临时假实现冒充功能完成。

## 最终提交要求

最终在整个大作业完成后按任务书打包。源码包保留父 `pom.xml`、四个模块的配置与源码、测试代码和本 README，不包含 `target/`、`.idea/`、密钥或无关生成文件。

总 ZIP 根目录只包含 `MiniSpring项目设计文档.docx` 和 `MiniSpring源代码.zip` 两个文件。当前步骤不生成提交压缩包。
