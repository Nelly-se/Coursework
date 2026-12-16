# 成员4交付说明：图书借阅主流程

> 本文保留成员4交付时的状态。成员5的通知、审计和短信适配已合并，最终业务验收见 [ACCEPTANCE.md](../ACCEPTANCE.md)。

基线分支：`member_3`。交付分支：`member_4`。提交：`68128f9` 及本说明补丁。

## 1. 修改的文件

### 新增（demo-library）

| 文件 | 作用 |
| --- | --- |
| `demo-library/MEMBER4.md` | 本交付说明 |
| `.../LibraryOperations.java` | 对外业务接口 |
| `.../LibraryService.java` | 借阅实现；`borrow` 标注 `@Monitored` |
| `.../PatronType.java` | STUDENT / TEACHER |
| `.../BorrowRequest.java` | 借阅请求数据 |
| `.../Book.java` | 图书领域对象 |
| `.../BookCatalog.java` | 内存图书目录 |
| `.../BookState.java` | 状态接口 |
| `.../AvailableState.java` | AVAILABLE |
| `.../BorrowedState.java` | BORROWED |
| `.../MaintenanceState.java` | MAINTENANCE |
| `.../BorrowPolicy.java` | 借期策略接口 |
| `.../StudentBorrowPolicy.java` | 学生 14 天 |
| `.../TeacherBorrowPolicy.java` | 教师 30 天 |
| `.../BorrowPolicyRouter.java` | 按身份每次选择策略 |
| `.../BorrowRecord.java` | 成功借阅记录 |
| `.../BorrowRecordStore.java` | 内存记录存储 |
| `.../AbstractBorrowWorkflow.java` | 借阅模板骨架 |
| `.../DefaultBorrowWorkflow.java` | 覆盖借期解析与记录构造 |
| `.../BorrowSucceededEvent.java` | 成功事件（与成员5约定） |
| `.../BorrowEventPublisher.java` | 发布入口（与成员5约定） |
| `.../RecordingBorrowEventPublisher.java` | T15 可观察替身 |

### 新增（测试）

| 文件 | 作用 |
| --- | --- |
| `minispring-tests/.../LibraryBorrowBusinessTest.java` | T15 / L01—L05 |

### 修改（框架小修）

| 文件 | 作用 |
| --- | --- |
| `minispring-core/.../aop/ProxyFactory.java` | 未增强方法反射调用时解包 `InvocationTargetException`，业务运行时异常可被调用方直接捕获 |

未改动成员1—3其余核心流程与场地业务代码。

## 2. 实现的规则

| 编号 | 规则 | 实现位置 |
| --- | --- | --- |
| B01 | STUDENT 14 天；TEACHER 30 天 | `StudentBorrowPolicy` / `TeacherBorrowPolicy` + `BorrowPolicyRouter` |
| B02 | 仅 AVAILABLE 可借 | `BookState.canBorrow` + 工作流校验 |
| B03 | 成功后变为 BORROWED，新增含用户/图书/借期的记录 | `AbstractBorrowWorkflow.execute` |
| B04 | BORROWED 重复借、MAINTENANCE 借阅均拒绝；记录数与状态不变 | 失败在改状态/写记录前抛出 |
| B05 | 仅 BORROWED 可还并恢复 AVAILABLE；其他状态拒绝 | `LibraryService.returnBook` |
| B06 | 成功同步发布一次事件；失败不发布 | `BorrowEventPublisher.publish` 仅在成功分支 |
| B07 | 对外经 `LibraryOperations`，借阅方法被监控 | `LibraryService.borrow` + `@Monitored` |

设计模式对应：

- **策略**：每次按请求身份选择借期策略，不把天数写死在图书上。
- **状态**：借还行为委托给状态对象。
- **模板方法**：`execute` 固定顺序；子类覆盖 `resolveLoanDays`、`buildRecord`。

## 3. 准确的验收命令

在 `minispring-project` 目录执行：

```powershell
mvn clean test -pl minispring-tests -am "-Dtest=LibraryBorrowBusinessTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

可选全量构建：

```powershell
mvn clean verify
```

## 4. 真实结果

环境：Windows、JDK 21、Maven 3.9.x。

针对 `LibraryBorrowBusinessTest` 最近一次执行结果：

| 项 | 结果 |
| --- | --- |
| Tests run | 7 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| 构建 | `BUILD SUCCESS` |

覆盖情境：L01 学生14天、L02 教师30天、L03 重复借拒绝、L04 维修中拒绝、L05 归还后再借、容器接口获取与代理、策略按请求重选。

## 5. 已知问题

1. **成员5尚未接入**：当前使用 `RecordingBorrowEventPublisher` 做 T15 断言；真实通知/审计监听器、短信适配、邮件装配、T16—T18 仍由成员5完成。替换发布器时不应改借阅主流程主体。
2. **接口签名为本组实现约定**：`borrow(BorrowRequest) -> BorrowRecord`，失败抛 `IllegalStateException`。分工表只定组件与验收规则，未写死方法签名；若组内另有约定需再对齐。
3. **归还不走模板方法**：归还在 `LibraryService` 中直接按状态处理；模板方法覆盖借阅主流程扩展点。
4. **ProxyFactory 小修**：为使经 JDK 代理调用的未增强方法（如 `returnBook`）异常可测，做了反射异常解包；不影响 `@Monitored` 拦截器链语义。
