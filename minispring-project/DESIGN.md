# MiniSpring 设计说明

设计依据为任务书、当前源码及 [第三阶段业务验收记录](ACCEPTANCE.md)。测试编号沿用 [README 中的验收映射](README.md#任务书测试编号与实际证据)。

## 1 问题模型

| 需要解决的问题 | MiniSpring 的处理 | 业务方仍负责的内容 |
| --- | --- | --- |
| 各应用重复维护对象创建清单 | 应用显式登记名称、实现类和作用域，容器保存定义并按需创建 | 选择组件与具体实现，例如邮件或短信 |
| 创建服务前必须先创建它的依赖 | 容器检查唯一 public 构造器，按类型和 `@Qualifier` 递归解析参数，检测循环依赖 | 声明构造器参数及必要的限定名称 |
| 有的对象需要复用，有的需要每次创建 | 容器按 singleton 或 prototype 策略取得对象 | 为每个 Bean 选择作用域 |
| 初始化与关闭容易遗漏 | 容器执行 `@Init`，关闭时逆序执行单例原始目标的 `@Destroy` | 在适用的 Bean 上声明回调 |
| 日志和计时代码会重复进入业务方法 | 容器给受监控的接口方法创建 JDK 代理，统一执行日志与计时 | 业务通过接口调用，并在需要监控的实现方法上标注 `@Monitored` |
| 需要知道容器被请求多少次 | 装饰器统一统计 Context 的外部获取请求 | 调用方按需读取统计快照 |

场地业务负责登记、回执和模拟通知。图书业务负责借期、借还状态、记录及借阅事件。两者的状态和业务规则由对应应用维护。

## 2 计算模型

### 2.1 Bean 获取

**输入与输出。** 外部输入为 Bean 注册名或所需类型。构造器参数提供类型及可选的限定名。成功返回可交给调用方的对象引用，失败抛出明确异常。

**数据与状态。** 注册表保存名称到 `BeanDefinition` 的映射。定义含实现类和作用域。核心工厂保存容器状态与作用域对象，创建器记录当前创建名称集合及有序路径。单例缓存项包含原始目标与对外对象。

| 条件 | 结果与状态变化 |
| --- | --- |
| 容器为 NEW 或 CLOSED | 拒绝获取。经过 Context 的请求计为一次失败 |
| 按名获取或构造器参数指定限定名 | 精确查找。带限定名的构造器参数另校验实现类是否与参数类型兼容。缺失或不兼容时报错 |
| 按类型获取 | 以 `requiredType.isAssignableFrom(beanClass)` 筛选注册定义。零候选报缺失，多候选报歧义 |
| singleton 且已有缓存 | 返回同一个对外引用。已有增强时该引用为原代理 |
| singleton 未命中或请求 prototype | 按定义创建并初始化目标。需要增强时包装代理。创建、初始化和包装完成后，singleton 才缓存结果。prototype 每次返回新对象 |
| 创建链重复出现同一 Bean 名称 | 报出包含完整路径的循环错误，例如 `A -> B -> A` |
| 创建或初始化失败 | 当前对象不进入单例缓存。在 `finally` 中撤销当前创建标记。之前已成功创建的依赖维持原状态 |
| 候选实现类匹配，但对外对象是与所需实现类不兼容的 JDK 代理 | 按实现类获取报类型错误。已成功形成的单例代理仍可通过接口取得 |

不变式包括单例在同一容器中按名称复用，prototype 注入单例后由该单例持有首次注入的引用，以及一次已结束的外部获取满足 `total = success + failed`。内部递归、注册、启动、关闭和读取快照不计入外部请求。

### 2.2 图书借阅

**输入与输出。** 借阅输入为借阅者标识、身份和图书编号，成功输出带借期的 `BorrowRecord`。归还输入为图书编号，成功时恢复可借。无效参数、图书不存在或当前状态不允许操作时抛出异常。

**数据与状态。** `BookCatalog` 按编号保存 `Book`。图书持有 `BookState`，记录由 `BorrowRecordStore` 保存。学生、教师借期分别由两个策略对象给出。

| 当前状态 | 借阅结果 | 归还结果 |
| --- | --- | --- |
| AVAILABLE | 学生 14 天，教师 30 天。置为 BORROWED，新增一条记录，同步发布一次借阅成功事件 | 拒绝 |
| BORROWED | 拒绝重复借阅 | 恢复 AVAILABLE，保留已有借阅记录，可再次借阅 |
| MAINTENANCE | 拒绝 | 拒绝 |

业务规则拒绝发生在写记录和发布事件之前，原状态、记录和成功事件数不变。借阅更新成功后才通知监听器。监听器异常会传回调用方，已完成的状态及记录更新保留。当前同步发布按登记顺序处理，前一个监听器抛异常时，后续监听器可能未执行。

## 3 执行模型

1. **普通获取。** 应用通过 Context 调用 `getBean`，统计装饰器将请求交给核心工厂。核心工厂检查状态、选定义、查作用域。已有缓存时直接返回对外对象，首次创建和依赖注入见图 3。装饰器依据返回或抛异常更新统计。
2. **依赖装配。** `BeanCreator` 记录创建路径、检查构造器、读取参数，再回调 `DefaultBeanFactory.resolveDependency`。每个依赖经过同一套定义查找与作用域规则。依赖装配完成后创建主对象并执行初始化。缺失、歧义、循环或构造异常逐层传播，创建器各层的 `finally` 清理路径。图 3 以场地业务为例。
3. **AOP 与业务。** `ProxyFactory` 根据实现方法的注解确定是否增强。增强调用新建 `MethodInvocation`，通过 `proceed()` 依次进入日志、计时、目标方法。反射调用的包装异常被解包。计时和日志分别在 `finally` 中收尾。图 4 展示场地登记的正常与异常路径。
4. **关闭。** `MiniApplicationContext.close()` 调用核心工厂，生命周期组件按初始化完成顺序的逆序处理已登记的单例原始目标。销毁方法失败时记录错误并继续，最后汇报。核心工厂在 `finally` 中清理缓存与注册表，将状态设为 CLOSED。重复关闭直接返回。

## 4 结构模型

图 1 是 Maven 模块间的静态依赖。两个业务模块各自依赖核心，测试模块以 test 作用域依赖核心和两个业务模块。图 2 是核心组件的静态关系。运行时的实际先后顺序见图 3、图 4。

应用装配时，场地服务、记录存储及通知组件，图书服务、工作流、目录、记录库、策略路由、发布器及监听器均可作为 Bean 登记。图书两种借期策略由路由器持有。图书、借阅请求、借阅记录及状态对象属于业务模型。其中图书状态由 `BookState` 实现对象管理。邮件和短信使用相同的借阅流程和监听器，渠道差异由 `LibraryAssembly` 选择。

### 图 1 模块结构与依赖方向

箭头指向依赖项，test 表示仅在测试中使用。

```mermaid
flowchart TD
    Tests["minispring-tests"] -->|test| Venue["demo-venue"]
    Tests -->|test| Library["demo-library"]
    Tests -->|test| Core["minispring-core"]
    Venue --> Core
    Library --> Core
```

### 图 2 框架核心结构模型

箭头表示持有、使用、实现或委托关系。依赖解析由创建器回调核心工厂。

```mermaid
flowchart TD
    Context["MiniApplicationContext"] --> Metrics["MetricsBeanFactory"]
    Context -->|注册、启动、关闭| Default["DefaultBeanFactory"]
    Metrics -->|委托获取| Factory["BeanFactory 接口"]
    Metrics -.->|实现| Factory
    Default -.->|实现| Factory
    Default --> Registry["BeanDefinitionRegistry"]
    Default --> Scope["Scope（singleton / prototype）"]
    Default --> Creator["BeanCreator"]
    Creator -->|解析构造参数| Default
    Creator -->|登记已初始化单例| Life["SingletonLifecycle"]
    Default -->|关闭| Life
    Default --> Proxy["ProxyFactory"]
```

注册表负责名称与类型查找。核心工厂使用两种作用域实现决定是否缓存。创建器负责构造器注入与初始化，生命周期组件负责逆序销毁原始目标，代理工厂负责生成对外的 JDK 代理。

### 图 3 Bean 创建与注入时序图

示例以 singleton 场地服务首次获取为主线。核心工厂内部包含定义查找、作用域和创建器的协作。

```mermaid
sequenceDiagram
    participant App as 应用
    participant Ctx as Context
    participant Metrics as 统计装饰器
    participant Factory as 核心工厂
    participant Creator as 创建器
    App->>Ctx: register 存储、通知和场地服务定义
    Ctx->>Factory: 登记定义
    App->>Ctx: start
    Ctx->>Factory: 进入 RUNNING
    App->>Ctx: getBean(VenueOperations.class)
    Ctx->>Metrics: 转发外部请求
    Metrics->>Factory: 按接口获取
    Factory->>Factory: 选中服务定义，单例缓存未命中
    Factory->>Creator: createBean 服务
    loop 解析每个构造器参数
        Creator->>Factory: resolveDependency 参数类型与限定名
        Factory->>Factory: 查找依赖定义和缓存
        opt 依赖未缓存
            Factory->>Creator: 递归创建依赖并完成适用的初始化
            Creator-->>Factory: 依赖原始目标
            Factory->>Factory: 选择对外对象，单例写入缓存
        end
        Factory-->>Creator: 依赖对外对象
    end
    Creator->>Creator: 反射构造服务，执行适用的 Init 并登记单例
    Creator-->>Factory: 服务原始目标
    Factory->>Factory: ProxyFactory 包装服务，缓存目标及代理
    Factory-->>Metrics: 返回代理
    Metrics-->>Ctx: 记录一次成功
    Ctx-->>App: 返回服务代理
```

服务的存储参数按类型查找，通知参数由 `@Qualifier("emailNotice")` 按名称选择。场地组件当前没有初始化注解，因此实际获取时会检查并跳过相应回调。第二次获取直接命中服务代理缓存。

### 图 4 AOP 与业务调用时序图

示例使用 `VenueOperations.reserve`。目标参与者包含 `MethodInvocation` 末端的反射调用。

```mermaid
sequenceDiagram
    participant App as 应用
    participant Jdk as JDK 代理
    participant Log as 日志拦截器
    participant Timer as 计时拦截器
    participant Target as 场地服务
    App->>Jdk: reserve
    Jdk->>Jdk: 找到实现方法，创建 MethodInvocation
    Jdk->>Log: proceed 进入日志
    Note over Log: 记录 log-enter
    Log->>Timer: proceed 进入计时
    Note over Timer: 记录 timer-start，读取 nanoTime
    Timer->>Target: proceed 反射调用一次
    alt 正常返回
        Note over Target: 保存记录，生成回执，模拟通知
        Target-->>Timer: 返回回执
    else 目标方法抛出业务异常
        Target-->>Timer: 解包反射异常，传递原异常
    end
    Note over Timer: finally 计算耗时，记录 timer-end 并输出纳秒值
    Timer-->>Log: 回执或原异常
    Note over Log: finally 记录 log-exit
    Log-->>Jdk: 回执或原异常
    Jdk-->>App: 回执或原异常
```

### 显式注册与扫描扩展

当前应用调用 `register` 将定义交给 `BeanDefinitionRegistry`，随后由核心工厂处理创建。未来若实现可选扫描，`ComponentScanner` 只负责发现标注类，并在 NEW 状态向同一注册表登记定义。定义进入注册表后的查找、创建、作用域与增强流程共用现有实现。

## 5 十一处设计模式应用

| 模式与问题 | 主要类和方法 | 采用原因与替代方案 | 可复现证据 |
| --- | --- | --- | --- |
| 框架工厂思想：按已注册定义创建对象 | `DefaultBeanFactory.getBean`、`BeanCreator.createBean` | 在核心集中做反射创建和参数装配。每种服务各写一个工厂会重复装配逻辑 | T01、T04 |
| 框架策略：按请求决定复用规则 | `Scope.find/save`、`SingletonScope`、`PrototypeScope` | 两套缓存语义分别封装。把查找和保存条件散在工厂中会增加重复判断 | T02、T03 |
| 框架外观：给应用一个入口 | `MiniApplicationContext.register/start/getBean/close` | 应用只需了解 Context。直接使用注册表、创建器和统计组件会暴露内部顺序 | T01、T14 |
| 框架代理：给业务接口添加增强 | `ProxyFactory.wrapIfNecessary`、JDK `InvocationHandler.invoke` | 保持业务实现专注自身职责。每个方法手写日志计时需要重复包裹逻辑 | T09—T11 |
| 框架责任链：依序执行两层增强 | `MethodInvocation.proceed`、`LoggingInterceptor.invoke`、`TimingInterceptor.invoke` | 两层共享一次调用上下文并各自负责退出。全部写进代理处理器会混合计时、日志与反射逻辑 | T09、T10 |
| 框架装饰器：统计外部容器请求 | `BeanFactory`、`MetricsBeanFactory.getBean` | 在外观的外部获取路径包装核心工厂，内部依赖自然绕过统计。把计数直接嵌入递归获取会混入内部请求 | T12、T13 |
| 业务策略：学生和教师借期不同 | `BorrowPolicy.loanDays`、`BorrowPolicyRouter.select`、学生与教师策略实现 | 每个请求按身份选择策略。把两种天数直接写进工作流会让主流程同时承担借期规则 | T15 |
| 业务状态：限制图书状态转换 | `Book.borrow/returnBook`、`BookState` 和三个状态实现 | 状态对象管理自身允许的行为与后继状态。将状态判断散在服务中会重复维护规则 | T15、B05 |
| 业务模板方法：固定借阅步骤并保留扩展点 | `AbstractBorrowWorkflow.execute`、`DefaultBorrowWorkflow.resolveLoanDays/buildRecord` | 基类控制状态校验、变更、存储与发布的顺序，子类实现借期和记录构造。复制整段流程易使检查与副作用位置不一致 | T15 |
| 业务观察者：借阅成功后同步通知和审计 | `SyncBorrowEventPublisher.addListener/publish`、`NoticeListener`、`AuditListener` | 工作流发布同一事件，监听器各自处理。由工作流逐个调用会把通知与审计绑定在借阅逻辑中 | T16 |
| 业务适配器：接入签名不同的短信接口 | `SmsNoticeAdapter.send` 组合 `LegacySmsClient.pushText` | 保持 `NoticeSender` 接收者与消息约定，统一映射 `false`。让监听器直接调用第三方会引入短信专用分支 | T17、T18 |

## 6 设计决策

**框架决策：只在 Context 外部获取路径统计请求。** 将 `MetricsBeanFactory` 组合在 Context 与核心工厂之间。核心工厂仍负责依赖查找，`BeanCreator` 直接回调核心工厂。该处理统一了两个外部入口，并让内部递归无需判断是否计数。代价是使用核心工厂内部入口的调用不会出现在 Context 的统计中。以三层构造链的一次外部获取和 `3/2/1` 成败统计验证。对应 `ContainerMetricsIntegrationTest`。

**业务决策：用装配配置切换通知渠道。** 借阅工作流只发布事件，通知监听器依赖 `NoticeSender`。装配时选择邮件实现，或注册短信客户端和适配器。替代方案是让监听器根据渠道判断并调用各自 API，这会使第三方接口进入监听器。当前实现每套配置需要显式装配组件，同时允许两套配置复用同一工作流和监听器。对应 `LibrarySmsIntegrationTest` 和 `SmsNoticeAdapterTest`。

## 7 模型与验收证据

| 模型规则 | 测试与观察点 |
| --- | --- |
| Bean 获取按作用域返回正确的引用 | `ContainerScopeIntegrationTest` 检查单例代理引用相同、构造初始化各一次，以及 prototype 的不同引用 |
| 循环依赖报出重复路径并清理创建标记 | `CircularDependencyTest` 检查完整路径，随后验证健康 Bean 可获取且再次触发循环能报告正确路径 |
| 图书状态拒绝发生在写入和成功事件之前 | `LibraryBorrowBusinessTest` 检查 L03、L04 的原状态、记录与事件，`BorrowEventNotificationTest` 检查拒绝时两个监听器无新增调用 |
| 计时覆盖目标工作，异常时也完成收尾 | `TimingInterceptorTest` 检查完整调用轨迹、实际耗时与原异常对象身份 |
| 关闭时销毁失败仍清理其他单例 | `LifecycleCallbackTest` 检查记录顺序、异常报告和重复关闭行为 |

第三阶段全量基线共 119 项，失败、错误、跳过均为 0。V01—V02、L01—L08 的运行结果、命令与输出摘录见 [ACCEPTANCE.md](ACCEPTANCE.md)。
