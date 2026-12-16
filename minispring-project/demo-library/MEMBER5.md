# 成员5交付说明：借阅事件、通知审计、短信适配与最终集成

> 本文保留成员5集成时的历史结果。当前已补齐真实容器作用域和统计测试，119 项全量结果见 [ACCEPTANCE.md](../ACCEPTANCE.md)，Word 设计文档见仓库根目录。

基线分支：`member_4`。交付分支：`member_5`。

## 1. 修改的文件

### 新增（demo-library，包 `edu.course.demo.library`）

| 文件 | 作用 | 对应模式 |
| --- | --- | --- |
| `BorrowEventListener.java` | 借阅成功事件监听器接口 | 观察者：观察者 |
| `SyncBorrowEventPublisher.java` | 实现成员4的 `BorrowEventPublisher`，按登记顺序同步分发；`addListener` 显式登记 | 观察者：主题 |
| `NoticeListener.java` | 通知监听器，只依赖 `NoticeSender` | 观察者 |
| `AuditListener.java` | 审计监听器，记录内存审计条目 | 观察者 |
| `NoticeSender.java` | 图书业务的通知接口 `send(recipient, message)` | 适配器：目标接口 |
| `NoticeSendException.java` | 通知失败的可识别异常（带渠道、接收者） | |
| `MockEmailNoticeSender.java` | 模拟邮件，记录接收者、内容、次数 | |
| `LegacySmsClient.java` | 模拟第三方短信组件，`public final class` 和 `public boolean pushText(String, String)` 按任务书给定 | 适配器：被适配者 |
| `SmsNoticeAdapter.java` | 组合 `LegacySmsClient`，实现 `NoticeSender`；`false` 映射为 `NoticeSendException` | 适配器 |
| `NoticeChannel.java` | EMAIL / SMS，用于选择装配 | |
| `LibraryAssembly.java` | 邮件和短信两套容器装配，启动后显式登记两个监听器 | |
| `LibraryDemo.java` | 图书借阅演示入口，运行 L01—L08 | |
| `MEMBER5.md` | 本说明 | |

### 新增（demo-venue，为成员3的场地业务补充演示入口）

| 文件 | 作用 |
| --- | --- |
| `demo-venue/.../VenueDemo.java` | 场地登记演示入口，运行 V01、V02；装配方式与任务书“外部调用示例”一致 |

这是在成员3负责的模块里新增的文件，按组内决定由成员5补充。成员3原有的场地业务类（`VenueService`、`VenueStore`、`EmailNoticeSender` 等）没有改动。

### 新增（测试，`minispring-tests/.../tests/`）

| 文件 | 编号 | 项数 |
| --- | --- | --- |
| `BorrowEventNotificationTest.java` | T16 | 8 |
| `SmsNoticeAdapterTest.java` | T17 / L08 | 6 |
| `LibrarySmsIntegrationTest.java` | T18 / L06、L07 | 5 |

### 修改

| 文件 | 修改 |
| --- | --- |
| `README.md` | 补两套业务的运行/测试命令，新增“集成验证结果”，更新过时的开头段落和“当前范围与限制” |

**未修改** minispring-core、demo-venue 原有文件以及成员4的借阅主流程（`LibraryService`、`AbstractBorrowWorkflow`、`DefaultBorrowWorkflow` 等）。成员4的 `RecordingBorrowEventPublisher` 仍保留，供 T15 使用。

## 2. 实现的规则

| 规则 | 实现方式 | 验证 |
| --- | --- | --- |
| B06：成功借阅同步发布一次事件，通知与审计各收到一次 | 成员4在成功分支调用 `publish`；`SyncBorrowEventPublisher` 在调用线程内依次通知监听器 | T16 |
| B06：失败借阅不发布事件 | 成员4的工作流在状态变更前就拒绝；本组件不另行发布 | T16（BORROWED、MAINTENANCE 两种拒绝） |
| 切换通知渠道只改装配 | 两套配置只在 `noticeSender` 一处不同；`NoticeListener` 按类型注入唯一的 `NoticeSender` | T18 `t18_switchChannelOnlyChangesAssembly` |
| 短信接收者、内容、调用次数正确 | 适配器每次 `send` 调用一次 `pushText(recipient, message)` | T17、T18 |
| `pushText` 返回 false 时抛可识别异常 | `NoticeSendException`（channel=SMS，recipient=号码），不重试 | T17 / L08 |
| 不修改第三方组件 | 适配器用组合；测试反射检查类为 public final、`pushText` 签名不变 | T17 |
| 接入后无须改核心，AOP 仍生效 | 用真实容器装配，`LibraryOperations` 是 JDK 代理，轨迹为 log-enter → timer-start → target → timer-end → log-exit | T18 / L06 |

### 设计取舍

- **收件人**：事件只带借阅者标识，`NoticeListener` 直接把它当收件地址。短信配置的演示和测试用手机号作为借阅者标识。没有另建“联系人目录”，因为任务书不要求这类额外业务。
- **监听器登记**：在 `LibraryAssembly.wireListeners` 中调用 `addListener` 显式登记，没有让发布器的构造器依赖具体监听器，也没有做集合注入或框架级事件总线（任务书明确不要求）。
- **模拟网关故障**：`LegacySmsClient` 只有一个 public 无参构造器，满足容器的创建要求。故障网关通过静态方法 `unavailableGateway()` 得到，只在适配器的单独测试和演示中使用。
- **T18 中的 "target" 轨迹**：核心的拦截器只记录 log 和 timer 四步。测试额外登记一个只用于测试的监听器，它在 `borrow` 目标方法内部被同步调用，借此记录 "target" 的位置，从而验证目标恰好执行一次，并且位于两层拦截器之间。

## 3. 验收命令

在 `minispring-project` 目录执行：

```powershell
mvn clean test -pl minispring-tests -am "-Dtest=BorrowEventNotificationTest,SmsNoticeAdapterTest,LibrarySmsIntegrationTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

运行演示（先编译）：

```powershell
mvn -pl demo-library -am compile
java -cp "minispring-core/target/classes;demo-library/target/classes" edu.course.demo.library.LibraryDemo

mvn -pl demo-venue -am compile
java -cp "minispring-core/target/classes;demo-venue/target/classes" edu.course.demo.venue.VenueDemo
```

macOS / Linux 的类路径分隔符换成 `:`。全量构建命令为 `mvn clean verify`。

## 4. 真实结果

环境：macOS 26.4、OpenJDK 21.0.13.1、Apache Maven 3.10.3，日期 2026-12-16。

`mvn clean verify`：`BUILD SUCCESS`，共执行 97 项测试，失败 0、错误 0、跳过 0。其中成员5新增的 19 项全部通过：T16 8 项、T17 6 项、T18 5 项。成员1—4原有的 78 项也全部通过。

另做了一次反向检查：临时让适配器忽略 `false` 返回值，`SmsNoticeAdapterTest` 中有 2 项按预期失败；之后已恢复代码。

`LibraryDemo` 实际输出摘要：

- L01 学生借 B-001 成功，14 天，状态 BORROWED，记录 1；L02 教师 30 天，记录 2。
- L03、L04 被拒绝，记录数保持 2。
- L05 归还后状态 AVAILABLE，再次借阅成功。
- L06 拦截器轨迹为 `[log-enter, timer-start, timer-end, log-exit]`。演示没有记录 target，target 的位置由 T18 断言。
- 邮件配置共发送 4 次邮件、写入 4 条审计，与 4 次成功借阅一致。
- L07 短信配置：`pushText` 调用 1 次，phone=`13800000001`，text=`借阅成功:B-101，借期14天`。
- L08 故障网关：适配器抛出 `NoticeSendException`，`pushText` 调用 1 次。

`VenueDemo` 实际输出摘要：

- V01：回执为 `场地已登记:A-801:教学楼201`，记录已保存，登记总数 1，邮件通知 1 次，收件人为小林，内容与回执相同。
- V02：两次获取是同一个对象，且是 JDK 代理；`reserve` 的拦截器轨迹为 `[log-enter, timer-start, timer-end, log-exit]`；未标注 `@Monitored` 的 `getRegisteredCount` 轨迹为空。

## 5. 已知问题

1. **通知失败不回滚**：借阅成功后，如果短信网关返回 false，异常会从 `borrow` 传给调用方，而图书状态和记录已经更新，审计监听器也不会执行（它排在通知之后）。任务书不要求回滚或补偿，所以保持现状。
2. **T02、T03 覆盖情况待成员1核对**：`ScopeTest` 注明它不代替真实容器的 T02、T03。真实容器中的初始化次数和实例身份目前由 `LifecycleCallbackTest`、`VenueIntegrationTest` 部分覆盖。
3. **尚未完成的最终材料**：Word 设计文档（四张图的汇编、测试结果、个人总结、贡献率）和最终压缩包，要等各成员提交文档内容后再整理。本次只完成代码、测试和 README。
