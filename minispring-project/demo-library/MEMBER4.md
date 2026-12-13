# 成员4交付说明：图书借阅主流程

## 负责范围

- `demo-library`：`LibraryOperations` / `LibraryService`
- 借阅请求、图书、借阅记录与内存存储
- 学生/教师 `BorrowPolicy` 与按请求身份选择的路由
- `BookState`（AVAILABLE / BORROWED / MAINTENANCE）
- `AbstractBorrowWorkflow` 模板流程与 `DefaultBorrowWorkflow` 扩展步骤
- 成功分支调用 `BorrowEventPublisher`（与成员5约定的发布入口）
- 测试：T15 及相关业务情境 L01—L05

## 设计要点

### 策略（Strategy）

- `BorrowPolicy`：`StudentBorrowPolicy`（14 天）、`TeacherBorrowPolicy`（30 天）
- `BorrowPolicyRouter` 每次借阅按 `PatronType` 重新选择

### 状态（State）

- `Book` 将借出/归还委托给 `BookState`
- 仅 AVAILABLE 可借；仅 BORROWED 可还；MAINTENANCE 两者皆拒
- 拒绝时抛出明确异常，且不改状态、不加记录、不发成功事件

### 模板方法（Template Method）

- `AbstractBorrowWorkflow.execute` 固定借阅骨架
- `DefaultBorrowWorkflow` 覆盖 `resolveLoanDays` / `buildRecord` 扩展点
- 不引入罚款、预约、库存或日期计算

### 与成员5的衔接

- 成功后调用 `BorrowEventPublisher.publish(BorrowSucceededEvent)`
- 本交付提供 `RecordingBorrowEventPublisher` 便于 T15 断言
- 通知/审计监听器、短信适配与最终集成由成员5完成（T16—T18）

## 验收命令

在 `minispring-project` 目录执行：

```powershell
mvn clean test -pl minispring-tests -am "-Dtest=LibraryBorrowBusinessTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

或全量：

```powershell
mvn clean verify
```