# MiniSpring 综合大作业

本项目按照任务书实现有限范围的 Java IoC/AOP 框架，并使用场地登记和图书借阅验证框架。容器核心（成员1、2）、AOP 和场地登记（成员3）、图书借阅主流程（成员4），以及借阅事件、通知、审计和短信适配（成员5）均已接入。两套业务的运行方式见“两套业务的演示及测试状态”，耗时补齐和测试映射分别见收尾第一、二阶段，最新119项测试及V01—V02、L01—L08验收结果见“收尾第三阶段业务验收”和 [业务验收记录](ACCEPTANCE.md)。下文的“步骤一至五”是成员1阶段性交付时的历史记录，保留原文。

当前构建与验收以本 README 和 [ACCEPTANCE.md](ACCEPTANCE.md) 为准。[HANDOFF.md](HANDOFF.md) 保留成员1早期交接记录，并在开头标明合并后的状态。仓库已提供 `.gitignore` 排除各模块的构建产物与 IDE 本地配置。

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

核心和两个业务模块的正式代码分别放在各自的 `src/main/java` 目录。独立测试模块的测试类及辅助测试 Bean 放在 `minispring-tests/src/test/java`。两个业务模块各有一个演示入口：`VenueDemo`、`LibraryDemo`。

核心不能依赖业务模块；两个业务模块互不依赖。核心不得引入 Spring、Guice 等现成容器。业务通过公开入口、注解和作用域枚举使用框架，不直接操作框架内部组件。

## 构建与验收命令

以下命令在本项目父 `pom.xml` 所在目录执行。Windows PowerShell 可先切换目录：

```powershell
Set-Location 'F:\软件框架与设计模式实践\大作业\minispring-project'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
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

> 本节由成员5在最终集成时更新，命令均在父 `pom.xml` 所在目录执行，结果见文末“集成验证结果”。

### 场地登记（demo-venue）

演示入口为 `edu.course.demo.venue.VenueDemo`，依次运行 V01、V02。装配方式与任务书的“外部调用示例”一致。先编译，再用 `java` 运行：

```powershell
mvn -pl demo-venue -am compile
# Windows PowerShell（类路径分隔符为 ;）
java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp "minispring-core/target/classes;demo-venue/target/classes" edu.course.demo.venue.VenueDemo
```

```bash
# macOS / Linux（类路径分隔符为 :）
java -cp minispring-core/target/classes:demo-venue/target/classes edu.course.demo.venue.VenueDemo
```

自动化断言在集成测试 `VenueIntegrationTest`（T14）中，测试用真实容器装配 VenueStore、EmailNoticeSender 和 VenueService：

```powershell
mvn -pl minispring-tests -am test "-Dtest=VenueIntegrationTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

### 图书借阅（demo-library）

演示入口为 `edu.course.demo.library.LibraryDemo`，依次运行 L01—L08。参数 `email` 只跑邮件配置，`sms` 只跑短信适配器配置，不带参数则两套都跑。先编译，再用 `java` 运行，不需要额外的 Maven 插件：

```powershell
mvn -pl demo-library -am compile
# Windows PowerShell（类路径分隔符为 ;）
java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp "minispring-core/target/classes;demo-library/target/classes" edu.course.demo.library.LibraryDemo
```

```bash
# macOS / Linux（类路径分隔符为 :）
java -cp minispring-core/target/classes:demo-library/target/classes edu.course.demo.library.LibraryDemo
```

装配入口为 `LibraryAssembly.createContext(NoticeChannel.EMAIL | SMS)`。两套配置的区别只在 `noticeSender`：邮件配置注册 `MockEmailNoticeSender`；短信配置注册 `LegacySmsClient` 和 `SmsNoticeAdapter`。借阅主流程和监听器在两套配置中完全相同。

图书借阅相关测试：

| 测试类 | 编号 | 负责人 |
| --- | --- | --- |
| `LibraryBorrowBusinessTest` | T15 / L01—L05 | 成员4 |
| `BorrowEventNotificationTest` | T16 | 成员5 |
| `SmsNoticeAdapterTest` | T17 / L08 | 成员5 |
| `LibrarySmsIntegrationTest` | T18 / L06、L07 | 成员5 |

```powershell
mvn -pl minispring-tests -am test "-Dtest=LibraryBorrowBusinessTest,BorrowEventNotificationTest,SmsNoticeAdapterTest,LibrarySmsIntegrationTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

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

## 集成验证结果

2026年12月16日，成员5在 `member_5` 分支上完成最终集成验证（基于 `member_4` 分支），环境为 macOS 26.4、OpenJDK 21.0.13.1、Apache Maven 3.10.3。在父 POM 目录执行 `mvn clean verify`：父工程和四个子模块全部 `SUCCESS`，最终 `BUILD SUCCESS`，退出码为 0。共执行 97 项测试，失败 0、错误 0、跳过 0。

| 测试类 | 执行数 | 对应编号 |
| --- | --- | --- |
| BeanDefinitionRegistryTest | 14 | T01、T05、T06 的查找规则 |
| ScopeTest | 9 | 作用域策略（该测试注明不代替真实容器的 T02、T03） |
| MetricsBeanFactoryTest | 10 | T12、T13 的装饰器独立规则；真实容器验证见收尾第二阶段 |
| MiniApplicationContextStateTest | 10 | 状态与补充异常 |
| ConstructorInjectionTest | 6 | T04—T06 |
| ConstructorValidationTest | 3 | 构造器异常 |
| CircularDependencyTest | 2 | T07 |
| LifecycleCallbackTest | 3 | T08；也在真实容器中验证 singleton 只初始化一次、prototype 每次新建并初始化 |
| AopProxyTest | 8 | T09、T10 |
| AopContainerTest | 3 | T11 |
| VenueIntegrationTest | 3 | T14 |
| LibraryBorrowBusinessTest | 7 | T15 |
| BorrowEventNotificationTest | 8 | T16 |
| SmsNoticeAdapterTest | 6 | T17 |
| LibrarySmsIntegrationTest | 5 | T18 |
| 合计 | 97 | |

上表保留成员5当时97项测试的执行数。原有替身测试不能代替真实容器的 T12、T13，最新验证映射见收尾第二阶段。T16—T18 的细节见 [成员5交付说明](demo-library/MEMBER5.md)。

## 收尾第一阶段实际耗时

TimingInterceptor 在调用目标前记录 System.nanoTime()，在 finally 中计算前后差值，并输出实际方法名和纳秒值，例如 `elapsed reserve: 12345 ns`。示例数字只说明格式，实际数值随每次执行变化。

正常返回和抛出异常都会记录耗时。业务返回值和原异常继续传递，未标注 @Monitored 的方法不执行计时。耗时输出独立于 InterceptorTrace 的捕获开关，原有 log-enter、timer-start、timer-end、log-exit 轨迹保持原格式；计时记录也不改变日志外层、计时内层的顺序。

本阶段只修改计时实现，未增加日志框架、额外配置或其他选做功能。TimingInterceptorTest 使用真实 JDK 代理验证以下行为：

- 正常调用输出方法名、纳秒单位及合法数值，目标执行一次，责任链顺序正确。
- 测量覆盖目标内部工作且不超过整个代理调用耗时，不设置固定毫秒数门槛。
- 异常调用仍记录耗时，两层结束逻辑执行，并传播同一个业务异常对象。
- 未监控的方法不输出耗时，多次监控调用每次输出一条结果。
- 无须开启轨迹捕获也能查看耗时。

运行本阶段专项测试：

```powershell
mvn -pl minispring-tests -am test "-Dtest=TimingInterceptorTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

全量回归仍使用 `mvn clean verify`。

2026年12月16日，在 Windows 本机执行 `mvn clean verify`：新增 TimingInterceptorTest 的5项测试全部通过，原有97项测试全部通过，共102项，失败0、错误0、跳过0。父工程和四个子模块全部 SUCCESS，最终 BUILD SUCCESS，退出码为0。测试报告位于 `minispring-tests/target/surefire-reports/`。

本节记录第一阶段完成实际耗时及专项测试时的102项结果；真实容器统计和作用域完整计数的后续补测结果见下一节。

## 收尾第二阶段正式测试

本阶段补齐真实容器参与的自动化验证，没有使用生产代码中的假创建器或假代理工厂，也没有改变容器和业务规则。所有新增辅助 Bean 都位于独立测试模块。

| 测试文件 | 本阶段工作 |
| --- | --- |
| ContainerScopeIntegrationTest.java | 新增5项：名称/接口获取同一单例代理，构造和初始化各一次；普通与增强 prototype 每次创建并各自初始化；单例保留首次注入的 prototype；跨容器单例隔离；原始目标销毁 |
| ContainerMetricsIntegrationTest.java | 新增8项：真实 Context 的两次成功一次失败、两种外部入口、递归依赖不计数、非获取操作不计数、代理和作用域语义、类型及初始化失败统计、失败后重试 |
| AopContainerTest.java | 强化既有 T11：检查注入对象确为 JDK 代理，与外部获取是同一引用，实际调用产生拦截器轨迹；不再用“与新建对象不同”证明代理身份 |
| LifecycleCallbackTest.java | 新增1项：注册顺序与创建顺序不同，销毁仍按初始化完成的逆序；销毁中途失败继续处理其他目标，报告错误，关闭状态正确，重复关闭不再销毁 |
| MiniApplicationContextStateTest.java | 新增2项：名称和类型获取在 NEW/CLOSED 状态均被拒绝，并按失败请求计数，不提前创建或关闭后重建 |
| VenueIntegrationTest.java | 强化既有 T14：真实场地服务是 JDK 代理，reserve 调用的拦截器轨迹正确，且原有业务断言仍成立 |

### 任务书测试编号与实际证据

此表按实际断言建立对应关系。一个编号可以由多个用例共同验证，测试用例总数不等于任务书编号数量。

| 编号 | 主要测试类 | 验证内容 |
| --- | --- | --- |
| T01 | ContainerScopeIntegrationTest | 显式注册后按名称和业务接口获取成功，返回同一单例对外引用 |
| T02 | ContainerScopeIntegrationTest | singleton 的最终代理引用相同，目标构造和初始化各一次；目标销毁一次 |
| T03 | ContainerScopeIntegrationTest | prototype 目标/代理不同，构造次数正确，每个目标初始化一次；不自动销毁；单例内注入的 prototype 不自动刷新 |
| T04 | ConstructorInjectionTest | 构造器依赖注入及 singleton 依赖复用 |
| T05 | ConstructorInjectionTest | 同类型多候选未限定时明确报告歧义 |
| T06 | ConstructorInjectionTest | Qualifier 精确选择，名称不存在或类型不兼容明确失败 |
| T07 | CircularDependencyTest | 完整循环路径、失败后创建标记恢复 |
| T08 | LifecycleCallbackTest、ContainerScopeIntegrationTest | 初始化和销毁次数、逆序销毁、重复关闭、销毁失败继续清理，以及代理目标销毁和 prototype 边界 |
| T09 | AopProxyTest、TimingInterceptorTest | 目标执行一次，完整 log-enter → timer-start → target → timer-end → log-exit 顺序，以及实际耗时 |
| T10 | AopProxyTest、TimingInterceptorTest | 原业务运行时异常传播，计时结束与日志退出仍执行；专项测试断言异常对象身份不变 |
| T11 | AopContainerTest | 代理经接口注入仍增强，注入与外部获取引用一致，实现类获取失败 |
| T12 | ContainerMetricsIntegrationTest | 两种外部入口的成功和失败统计；真实 Context 两次成功一次失败得到3/2/1；异常类型及原因保留 |
| T13 | ContainerMetricsIntegrationTest | 真实递归构造链不增加外部计数；统计不改变 singleton/prototype、代理及失败重试行为 |
| T14 | VenueIntegrationTest | 真实容器装配场地业务，登记数、回执、通知和增强轨迹正确，Qualifier 选定邮件实现 |
| T15 | LibraryBorrowBusinessTest | 学生/教师借期、状态转换、归还再借、失败状态与记录及事件不变 |
| T16 | BorrowEventNotificationTest | 成功事件同步分发，通知与审计各一次，失败不分发 |
| T17 | SmsNoticeAdapterTest | 第三方调用、接收者与内容、true/false 映射、公开接口约定及组合关系 |
| T18 | LibrarySmsIntegrationTest | 真实容器短信装配、邮件/短信替换、代理增强轨迹、第三方客户端单例注入 |

任务书要求至少两项补充异常，当前五类均已有用例：

| 补充异常 | 主要测试位置 |
| --- | --- |
| 重复注册 | MiniApplicationContextStateTest.duplicateNameIsRejectedThroughContext |
| 缺失 Bean | ContainerMetricsIntegrationTest.missingNameAndMissingTypeAreBothCountedAsFailures；ConstructorInjectionTest.missingDependencyFailsAndFailedBeanIsNotCached |
| 多个 public 构造器 | ConstructorValidationTest.classWithTwoPublicConstructorsFailsClearly |
| 关闭后获取 | MiniApplicationContextStateTest.nameAndTypeRequestsAfterCloseAreRejectedWithoutRecreatingBean |
| 无接口却标注 Monitored | AopProxyTest.noInterfaceWithMonitoredThrows |

### 第二阶段真实执行结果

2026年12月16日，在 Windows 11、JDK 21.0.8、Maven 3.9.16 环境，从父 POM 目录执行 `mvn clean verify`：18个测试类合计执行118项，失败0、错误0、跳过0，父工程和四个子模块全部 SUCCESS，最终 BUILD SUCCESS，退出码为0。

在第一阶段102项基础上新增16项：作用域集成5项、统计集成8项、生命周期异常1项、状态拒绝2项；原有测试全部回归通过，代理注入与场地增强的既有用例也通过强化后的断言。核心及业务源码在本阶段没有新增修改。

可单独运行本阶段相关测试：

```powershell
mvn -pl minispring-tests -am test "-Dtest=ContainerScopeIntegrationTest,ContainerMetricsIntegrationTest,AopContainerTest,LifecycleCallbackTest,MiniApplicationContextStateTest,VenueIntegrationTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

完整回归命令仍为 `mvn clean verify`，报告位于 `minispring-tests/target/surefire-reports/`。命令启动时本机仍出现一行 `Access is denied.`，但测试已实际执行且最终退出码为0。第三阶段业务验收结果见下一节；四图、Word和最终打包继续按后续阶段完成。

## 收尾第三阶段业务验收

2026年12月16日，在相同Windows/JDK/Maven环境执行 `mvn clean verify`：18个测试类共119项，失败0、错误0、跳过0，父工程和四个子模块全部SUCCESS，最终BUILD SUCCESS，退出码为0。其中场地、图书借阅、事件通知、短信适配及短信集成五类业务测试共30项，全部通过。

本阶段新增1项非BORROWED图书归还的边界测试，并强化场地记录保存、V02同一代理引用、未监控查询，以及短信借阅状态/记录和失败参数的断言。核心与业务实现未增加修改。

已实际运行 VenueDemo 和 LibraryDemo（默认同时运行邮件、短信两套配置），两个进程退出码均为0，中文正常，监控调用显示真实纳秒耗时。V01—V02、L01—L08均通过，输入、输出、测试对应和实际输出摘录见 [ACCEPTANCE.md](ACCEPTANCE.md)。Windows演示命令已补充带引号的UTF-8输出参数。

本阶段还核对了核心无业务包或Spring/Guice依赖、两个业务模块互不依赖、邮件/短信只替换装配组件等边界。

## 收尾第四阶段设计说明

[DESIGN.md](DESIGN.md) 收录问题、计算、执行、结构四种模型，以及四张可编辑的 Mermaid 图。计算模型涵盖 Bean 获取与图书借阅。设计说明还整理了十一处模式应用、框架和业务的设计决策、显式注册与可选扫描的衔接方式，以及规则与测试的对应证据。

## 当前范围与限制

- 容器、AOP、统计装饰器和两套业务均已接入。119 项测试和两套业务情境验收见收尾第三阶段，四种模型和四张图见收尾第四阶段。
- 借阅成功后如果通知发送失败（例如短信网关返回 false），异常会从 `borrow` 传给调用方，而图书状态和借阅记录已经更新。任务书不要求回滚或补偿，因此不做处理。
- 核心和两个业务模块没有直接放置测试类，会提示 `No tests to run`；测试集中在独立测试模块。
- 只实现任务书必做内容，不实现组件自动扫描和命令队列。
- 不开发前端、数据库、登录、HTTP API、真实邮件或短信，不加入并发容器管理、事务、类代理等超出范围的功能。

## 收尾第五阶段 Word 设计文档

仓库根目录的 [MiniSpring项目设计文档.docx](../MiniSpring项目设计文档.docx) 汇编了任务书封面、四种模型、四张嵌入图、十一处模式、两套业务和测试证据。封面的团队信息、成员姓名与学号、个人贡献率和个人体会保留填写位置。

## 最终提交要求

最终在整个大作业完成后按任务书打包。源码包保留父 `pom.xml`、四个模块的配置与源码、测试代码和本 README，不包含 `target/`、`.idea/`、密钥或无关生成文件。

总 ZIP 根目录只包含 `MiniSpring项目设计文档.docx` 和 `MiniSpring源代码.zip` 两个文件。当前步骤不生成提交压缩包。
