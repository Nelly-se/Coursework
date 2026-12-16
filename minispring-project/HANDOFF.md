# MiniSpring 成员1阶段性交接说明

> 本文保留早期交接时的状态与接入方案。当前 Git 仓库根目录是 Maven 工程的上一级，成员2至5的实现已合并。最新构建、演示与测试结果见 [README.md](README.md) 和 [ACCEPTANCE.md](ACCEPTANCE.md)，最终设计见 [DESIGN.md](DESIGN.md)。

交接日期：2026年12月4日。以本项目代码及任务书为准，本说明区分已经实现的接口和后续约定，不能把约定中的方法当成已经存在的方法。

## 当前交付状态

成员1已完成步骤一至四，以及步骤五中能够独立完成的注册、状态和 Context 委托。当前代码可以构建并执行独立测试，尚不能运行任务书中的完整容器或业务示例。

| 内容 | 当前状态 |
| --- | --- |
| Maven 父工程及四个模块 | 已建立 |
| Bean 定义、注册表、查找和限定名称规则 | 已实现 |
| 目标/对外对象保存、singleton/prototype 缓存策略 | 已独立实现，尚未接入核心获取流程 |
| BeanFactory 接口、统计装饰器、只读快照 | 已独立实现，尚未接入 Context |
| Context 注册、启动、关闭及状态限制 | 已实现 |
| 实际 Bean 获取、反射创建、构造器注入、循环检测 | 尚未实现或接入 |
| 注解、生命周期回调、JDK 代理、拦截器链 | 尚未实现或接入 |
| 两套业务应用及集成测试 | 尚未实现 |
| 四张核心图及最终 Word 设计文档 | 尚未完成，不在当前代码交付范围内 |

## 项目目录与技术约定

仓库建议以 minispring-project 为根目录，即根目录直接出现父 pom.xml、README.md、HANDOFF.md 和四个模块。

| 路径 | 用途 |
| --- | --- |
| minispring-core/src/main/java/edu/course/minispring/ | 框架代码，当前13份 Java 源文件 |
| demo-venue/src/main/java/ | 场地登记业务，当前没有 Java 源码 |
| demo-library/src/main/java/ | 图书借阅业务，当前没有 Java 源码 |
| minispring-tests/src/test/java/edu/course/minispring/tests/ | 各成员独立测试、辅助测试 Bean 和后续集成测试，当前4个测试类 |

使用 JDK 21、Maven 3.9.x、UTF-8、JUnit Jupiter 5.10.5。构建配置已经在父 POM 统一，各成员不另外新建父工程或引入另一套 JUnit。

核心代码包名当前为 edu.course.minispring。两个业务的包名建议分别使用 edu.course.demo.venue 和 edu.course.demo.library，新增业务代码时按此区分。核心不能导入业务包，两个业务模块互不依赖。

只实现任务书必做内容，暂不实现自动扫描、命令队列。使用普通类、接口、枚举、集合和任务书要求的反射及 JDK 代理，不引入其他容器或额外扩展体系。

## 已有代码及接口

| 文件 | 职责或接口 |
| --- | --- |
| ScopeType.java | SINGLETON、PROTOTYPE |
| BeanDefinition.java | 构造参数为名称、实现类、作用域；通过 getName、getBeanClass、getScopeType 读取 |
| BeanDefinitionRegistry.java | register、getBeanDefinition、getBeanDefinitionsByType、resolveBeanDefinition、clear |
| BeanInstance.java | 构造参数为原始目标和对外对象；通过 getTarget、getExposedObject 读取 |
| Scope.java | find(String)、save(String, BeanInstance)、clear() |
| SingletonScope.java | 按名称保存最终 BeanInstance，缓存为实例字段，不跨容器共享 |
| PrototypeScope.java | 不保存实例，find 始终不命中 |
| BeanFactory.java | Object getBean(String)；泛型方法 getBean(Class<T>) |
| BeanAccessStats.java | getTotalRequests、getSuccessfulRequests、getFailedRequests，只读快照 |
| MetricsBeanFactory.java | 构造时包装一个 BeanFactory，实现两种获取，并提供 getBeanAccessStats |
| ContainerState.java | NEW、RUNNING、CLOSED |
| DefaultBeanFactory.java | 当前只实现 AutoCloseable，管理状态、注册表及 register/start/close |
| MiniApplicationContext.java | 当前只提供 register/start/close，并委托 DefaultBeanFactory |

特别注意：当前 DefaultBeanFactory 尚未实现 BeanFactory，Context 没有 getBean 或 getBeanAccessStats。下面的 resolveDependency、createBean、wrapIfNecessary、destroySingletons 都是后续接入约定，尚不存在。

已有规则必须保留：

- register 只登记定义；register 和 start 均不构造 Bean。
- 名称精确匹配；类型匹配依据注册实现类的可赋值关系；零候选报缺失，多候选报歧义。
- resolveBeanDefinition(requiredType, qualifierName) 的 qualifierName 为 null 时按类型选择；非 null 时严格按名称选择并校验类型，不回退。
- Scope.find 返回 null 只表示缓存未命中，不能据此把 null 注入业务对象。
- 原始目标与最终对外对象分开保存；最终对象可能是代理。
- MetricsBeanFactory 不改变返回引用或原异常；两种入口各计一次，读取快照不计数。
- 容器状态只在 DefaultBeanFactory 保存一份。

## 成员2接入说明

负责唯一 public 构造器检查、反射创建、参数注入、循环检测、初始化和销毁。新增 @Qualifier、@Init、@Destroy，采用 RUNTIME 保留策略及正确 Target；初始化/销毁方法按任务书检查 public、无参、void。

| 接入项 | 后续约定 | 分工 |
| --- | --- | --- |
| 创建入口 | Object createBean(BeanDefinition definition) | 成员2实现，返回完成注入和初始化的原始目标，不返回代理、不写作用域缓存 |
| 内部依赖入口 | Object resolveDependency(Class<?> requiredType, String qualifierName) | 成员1与成员2共同接入 DefaultBeanFactory；成员2读取参数及注解，核心工厂选择定义并获取 |
| 销毁入口 | destroySingletons() 或等价方法 | 成员2管理成功初始化的单例原始目标并逆序销毁，单个失败后继续处理其余目标并报告 |

这些方法名称沿用设计草稿，创建器和生命周期组件的具体类组织在实现时与成员1对齐，不增加不必要的接口。

依赖解析入口目前缺失。因此成员2可以先开发注解、检查规则和生命周期组件；开始编写递归依赖解析时，就应与成员1共同接通工厂入口，不能等成员2全部完成后才第一次整合，也不要在生产代码中建立假的获取实现。

创建路径必须覆盖递归依赖，遇到 A → B → A 时报告完整路径，并在失败后复位标记。缺失依赖不自动注册，不注入 null。当前失败对象不能进入单例缓存；已经成功创建的依赖不要求回滚。

初始化成功的 singleton 原始目标由生命周期组件登记；prototype 不登记自动销毁。若目标初始化成功后代理创建失败，也需保留已登记目标的清理责任，但不能将此次失败创建结果写入可获取的单例缓存。

成员2负责 T04—T08及构造器异常测试，并配合成员1验证 T02、T03、T13。

## 成员3接入说明

负责 @Monitored、JDK 接口代理、MethodInvocation、日志和计时两个拦截器，以及 demo-venue。

后续提供 Object wrapIfNecessary(Object target) 或等价入口。该入口在初始化完成后、写入作用域缓存前调用：不需增强返回原目标；需要增强则返回接口代理；需要增强却没有接口明确失败。代理工厂不处理注册、访问统计、作用域缓存或销毁登记。

成员1负责把 target 与返回对象放入 BeanInstance，并验证按实现类获取代理时的类型错误。成员2负责原始目标生命周期。对象对外获取和经构造器注入均应使用最终对外对象。

增强根据实现类 public 方法上的 @Monitored 判断，顺序固定为 log-enter → timer-start → target → timer-end → log-exit。目标一次，原运行时异常传播，日志退出与计时结束在异常时仍执行。每次代理调用使用新的 MethodInvocation，不增加类代理或自调用支持。

成员3可先独立开发并测试代理和业务组件；场地演示入口调用 Context.getBean 前，需与成员1接通真实获取 API。场地通知通过 @Qualifier("emailNotice") 选择，保留任务书规定的记录、回执、通知顺序。

成员3负责 T09—T11、T14和无接口增强异常测试，并配合成员1验证代理缓存与统计。

## 成员4和成员5继续开发的位置

| 成员 | 开发内容 | 当前需要协调的地方 |
| --- | --- | --- |
| 成员4 | demo-library 中 LibraryOperations/Service、借阅规则策略、状态对象、模板流程及记录存储 | 与成员5先约定成功事件的内容和发布入口；由成员1、2、3完成容器与代理接入 |
| 成员5 | demo-library 中事件、通知与审计监听器、模拟邮件、LegacySmsClient、SmsNoticeAdapter及最终集成 | 与成员4衔接成功分支；真实成功后同步发布一次；短信 false 的失败映射单独测试 |

学生14天、教师30天；只有 AVAILABLE 可以借出，BORROWED 可以归还。失败不能改变状态、增加记录或发布成功事件。成员4负责 T15，成员5负责 T16—T18。通知渠道切换通过装配实现，不改借阅主流程和监听器主体；不增加通知失败后的回滚或补偿。

监听器允许在装配入口显式添加，不增加框架级事件总线或集合注入。业务单元测试可以手工构造对象，最终演示和集成测试中的协作组件仍需由真实 MiniSpring 创建和注入；领域数据对象可由业务代码直接创建。

每人编写自己部分的测试、设计说明和个人总结。成员5负责汇总 Word 和最终材料，不负责代写全组测试与设计。四图分工沿用已约定方案：成员1模块依赖图、成员2创建注入时序图、成员3 AOP 时序图，成员5根据成员1—3的实际代码汇编框架核心结构图并交相关成员核对。

## 共同接通的获取和关闭流程

接入后，外部获取依次经过 Context、MetricsBeanFactory、DefaultBeanFactory、注册定义、Scope；缓存未命中时进入成员2的创建/初始化，再进入成员3的代理处理。全部成功后才保存 BeanInstance，返回 exposedObject。

成员2内部解析依赖直接进入 DefaultBeanFactory，不经过 MetricsBeanFactory。名称和类型两个外部入口每次只计一次。状态拒绝也应发生在装饰器委托的核心工厂中，按失败请求统计。

关闭时先由成员2逆序销毁已成功初始化的单例原始目标，再清理缓存与定义。一个销毁失败后继续清理其余目标；最终必须清理引用、进入 CLOSED，重复 close 不重复销毁。当前只清理定义的 close 方法需要在这一步补齐，不能直接视为最终完成。

DefaultBeanFactory、MiniApplicationContext 及共同构建配置由成员1协调修改；成员2、3提交接入改动前先对齐，避免各自覆盖这些文件。新增代码合并后保留现有测试；需要调整接口时同步更新调用方、测试和说明，不能通过删除测试或跳过测试消除失败。

## 验证基线与接手命令

在父 pom.xml 所在目录执行：

```powershell
java -version
mvn -version
mvn clean verify
```

当前已执行的基线结果：

| 测试类 | 执行数 | 失败 | 错误 | 跳过 |
| --- | --- | --- | --- | --- |
| BeanDefinitionRegistryTest | 14 | 0 | 0 | 0 |
| ScopeTest | 9 | 0 | 0 | 0 |
| MetricsBeanFactoryTest | 10 | 0 | 0 | 0 |
| MiniApplicationContextStateTest | 10 | 0 | 0 | 0 |
| 合计 | 43 | 0 | 0 | 0 |

本机环境为 Windows 11、JDK 21.0.8、Maven 3.9.16；最近一次源码验证为 BUILD SUCCESS。报告生成在 minispring-tests/target/surefire-reports/，不用提交该目录，接手者自行构建重现。

43项为阶段性独立测试，不表示 T01—T18 已完整通过。统计测试中的替身和内部递归模拟仅在测试目录，不能当成实际构造器注入、AOP或真实容器集成证据。状态测试的重复关闭也不代替生命周期销毁验证。

本机命令启动时有一行 Access is denied.，原因尚未定位，但最近验证退出码为0且43项测试实际执行。其他机器若出现构建失败，应根据实际错误定位，不以本机结果替代验证。首次构建需要缓存完整或能够下载 Maven 依赖，不跳过测试。

## 仓库提交清单

提交父和四个子模块共5份 pom.xml、README.md、本说明、.gitignore、13份核心 Java 源码及4份测试源码，共25个文件。不提交所有模块的 target/、IDE本地配置、编译产物、日志或本地凭据。

当前代码目录尚未初始化为 Git 仓库。可在 minispring-project 目录创建仓库，或将这里的源码文件放入小组已有仓库的项目根目录，再提交；不要覆盖已有仓库中的其他成员代码。

外层任务书.docx 不是构建必需文件。小组可另外将它作为协作资料纳入仓库，但它不属于当前25个代码及说明文件。空 src 目录不会被 Git 保存，两个业务模块克隆后仅有 pom.xml 是正常状态，新增源码时建立目录即可，不需要为保留空目录添加假代码。

本仓库阶段性交接与最后向老师交付不同：最终仍按任务书提交根目录仅有一个 DOCX 和一个源码 ZIP 的总 ZIP；当前不把构建产物或提交压缩包放进源码仓库。
