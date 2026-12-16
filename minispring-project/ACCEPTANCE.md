# 两套业务第三阶段验收记录

验收日期：2026年12月16日。环境：Windows 11、JDK 21.0.8、Maven 3.9.16。以下结果来自本机实际构建、自动化断言和演示运行，可供后续 Word 设计文档汇编。

## 构建及测试结果

在父 pom.xml 所在目录执行 `mvn clean verify`，18个测试类共执行119项，失败0、错误0、跳过0，父工程和四个子模块全部 SUCCESS，最终 BUILD SUCCESS，退出码为0。

| 业务相关测试类 | 执行数 | 失败 | 错误 | 跳过 |
| --- | --- | --- | --- | --- |
| VenueIntegrationTest | 3 | 0 | 0 | 0 |
| LibraryBorrowBusinessTest | 8 | 0 | 0 | 0 |
| BorrowEventNotificationTest | 8 | 0 | 0 | 0 |
| LibrarySmsIntegrationTest | 5 | 0 | 0 | 0 |
| SmsNoticeAdapterTest | 6 | 0 | 0 | 0 |
| 业务相关合计 | 30 | 0 | 0 | 0 |

119项中包含上述30项业务相关测试。本阶段在118项基线上新增1项非 BORROWED 归还边界测试，并强化原有场地、短信业务断言；其余框架和业务测试均回归通过。没有修改容器实现或业务主流程。

## 可复现的 Windows 命令

先进入工程目录，统一终端输出编码并构建：

```powershell
Set-Location 'F:\软件框架与设计模式实践\大作业\minispring-project'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
mvn clean verify
```

场地登记演示：

```powershell
java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp "minispring-core/target/classes;demo-venue/target/classes" edu.course.demo.venue.VenueDemo
```

图书借阅演示，不带参数依次运行邮件和短信两套配置：

```powershell
java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp "minispring-core/target/classes;demo-library/target/classes" edu.course.demo.library.LibraryDemo
```

两个演示进程本次退出码均为0，中文显示正常，监控调用可见 `elapsed 方法名: 数值 ns`。耗时会随运行变化，不将某个固定值作为验收门槛。命令中的 -D 参数保持引号，Windows 类路径使用分号。

只执行五个业务相关测试类时，可运行：

```powershell
mvn -pl minispring-tests -am test "-Dtest=VenueIntegrationTest,LibraryBorrowBusinessTest,BorrowEventNotificationTest,LibrarySmsIntegrationTest,SmsNoticeAdapterTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

本次结果取自完整 `mvn clean verify`，上面的筛选命令供复现业务测试使用。自动报告生成在 minispring-tests/target/surefire-reports/。

## 场地登记 V01 和 V02

| 情境 | 本次实际结果 | 自动化证据 | 结论 |
| --- | --- | --- | --- |
| V01：A-801 登记教学楼201，邮件通知小林 | 保存 A-801:教学楼201；回执为 场地已登记:A-801:教学楼201；记录数1；向小林发送一次相同内容的模拟邮件 | VenueIntegrationTest.t14_venueReserveThroughContainer 验证记录确实保存、回执、计数、收件人和消息；t14_qualifierPicksEmailNotice 验证另一通知实现调用为0 | 通过 |
| V02：两次获取场地服务接口 | 引用相同且为 JDK 代理；再次登记后总数2、邮件2次；reserve 进入增强；未监控的查询轨迹为空 | VenueIntegrationTest.t14_venueServiceProxyAccessibleOnlyViaInterface 验证引用和代理，t14_venueReserveThroughContainer 验证增强及业务结果 | 通过 |

本次 VenueDemo 输出摘录：

```text
elapsed reserve: 14094100 ns
  回执=场地已登记:A-801:教学楼201
  记录 A-801:教学楼201 已保存=true，登记总数=1
  邮件通知 1 次: to 小林: 场地已登记:A-801:教学楼201
  两次获取为同一对象=true，是 JDK 代理=true
  reserve 拦截器轨迹=[log-enter, timer-start, timer-end, log-exit]
  getRegisteredCount（未标注 @Monitored）拦截器轨迹=[]
  登记总数=2，邮件通知共 2 次
-- 容器 getBean 统计: total=4 success=4 failed=0
```

业务顺序仍为保存记录、生成回执、模拟发送、返回回执。输入场地名称按原字符串保存和返回，不增加审批、冲突或占用规则。

## 图书借阅 L01 至 L08

| 情境 | 本次实际结果 | 自动化证据 | 结论 |
| --- | --- | --- | --- |
| L01：学生借 AVAILABLE 图书 | B-001 借期14天，状态 BORROWED，记录数1；成功事件触发通知、审计各一次 | LibraryBorrowBusinessTest.t15_studentBorrowAvailableBook；BorrowEventNotificationTest.t16_successNotifiesEachListenerOnce | 通过 |
| L02：教师借另一 AVAILABLE 图书 | B-002 借期30天，状态 BORROWED，累计记录数2；通知包含30天，审计身份为 TEACHER | LibraryBorrowBusinessTest.t15_teacherBorrowAvailableBook；BorrowEventNotificationTest.t16_teacherSuccessCarriesLoanDays | 通过 |
| L03：再借 BORROWED 图书 | 拒绝再借 B-001，状态仍 BORROWED，记录保持2；拒绝操作不新增成功通知或审计 | LibraryBorrowBusinessTest.t15_rejectBorrowWhenAlreadyBorrowed；BorrowEventNotificationTest.t16_rejectedBorrowedBookPublishesNothing | 通过 |
| L04：借 MAINTENANCE 图书 | 拒绝借 B-003，状态仍 MAINTENANCE，记录保持2，不新增成功事件 | LibraryBorrowBusinessTest.t15_rejectBorrowWhenMaintenance；BorrowEventNotificationTest.t16_rejectedMaintenanceBookPublishesNothing | 通过 |
| L05：归还后再借 | B-001 归还后 AVAILABLE，再借成功后 BORROWED，累计记录数3；每次成功各通知及审计一次 | LibraryBorrowBusinessTest.t15_returnBorrowedThenBorrowAgain；BorrowEventNotificationTest.t16_eachSuccessfulBorrowPublishesOnce | 通过 |
| L06：经 LibraryOperations 代理调用 | 目标成功借出 B-004，最终累计4条记录、4次邮件、4条审计；可见实际耗时和增强轨迹 | LibrarySmsIntegrationTest.t18_aopStillAppliesWithSmsChannel 验证代理、完整五段顺序、只增加一条记录和一次第三方调用 | 通过 |
| L07：切换短信配置 | B-101 借期14天、状态 BORROWED、记录1；第三方仅调用一次；号码13800000001，内容为 借阅成功:B-101，借期14天；通知和审计各一次 | LibrarySmsIntegrationTest.t18_smsChannelBorrowSucceeds、t18_switchChannelOnlyChangesAssembly、t18_adapterReceivesContainerManagedClient | 通过 |
| L08：第三方返回 false | 单独调用适配器，抛出 NoticeSendException；channel=SMS，收件人和消息保持原值，pushText 一次，不重试 | SmsNoticeAdapterTest.t17_falseResultMapsToNoticeSendException、t17_legacyClientContractUnchanged | 通过 |

邮件配置本次输出中的成功结果依次为记录数1、2、3；L06 再成功借阅后共4次邮件和4条审计。L03、L04 是预期拒绝，计时仍正常结束。

本次 LibraryDemo 的拒绝及归还输出摘录：

```text
[L03] 学生 stu-02 再借已借出的 B-001
elapsed borrow: 3197600 ns
  拒绝: 图书不可借出: B-001，当前状态=BORROWED，记录数=2
[L04] 学生 stu-02 借维修中的 B-003
elapsed borrow: 73000 ns
  拒绝: 图书不可借出: B-003，当前状态=MAINTENANCE，记录数=2
[L05] 归还 B-001 后由 stu-02 再次借阅
  归还后状态=AVAILABLE
elapsed borrow: 104800 ns
  成功: 借期14天，图书状态=BORROWED，记录数=3
```

短信配置输出摘录：

```text
[L07] 学生 13800000001 借 B-101，通知经 SmsNoticeAdapter 发送
elapsed borrow: 95500 ns
  成功: 借期14天，图书状态=BORROWED，记录数=1
  pushText 调用 1 次: phone=[13800000001] text=[借阅成功:B-101，借期14天]
  审计记录 1 条
-- 容器 getBean 统计: total=7 success=7 failed=0
[L08] 第三方网关返回 false，单独验证适配器
  适配器抛出 NoticeSendException: 短信发送失败: 第三方 pushText 返回 false，接收者=13800000002
  pushText 调用 1 次
```

演示轨迹显示四个拦截器事件。目标位于两层拦截器之间的完整 `log-enter → timer-start → target → timer-end → log-exit` 序列，由 T18 和计时专项测试通过目标内部可观察事件断言，不要求业务方法为演示额外记录 target。

## 归还边界及模块边界

新增 LibraryBorrowBusinessTest.t15_returnNonBorrowedBooksIsRejectedWithoutSideEffects：AVAILABLE、MAINTENANCE 两种状态归还均抛出明确异常，原状态不变，借阅记录和成功事件均不增加。结合既有 BORROWED 归还成功及再借测试，覆盖 B05 的三种状态。

本次检查核心模块25份 Java 源码，没有业务包、Spring 或 Guice 导入；核心 POM 无外部依赖。两个业务 POM 分别只依赖 minispring-core，互不依赖。邮件和短信配置共用借阅工作流及监听器类，只替换通知组件；第三方保持 public final 类及 pushText(String, String) 的公开签名。

所有数据仍在内存中，通知均为模拟。L08 的失败映射按任务书要求独立验证；不增加借阅事务、通知失败回滚、真实网关或网络凭据。

## 后续材料

第三阶段业务验收完成；本记录可以作为第四、五阶段设计说明及真实测试结果的素材。四张核心图、Word设计文档和最终压缩包仍按后续计划完成。
