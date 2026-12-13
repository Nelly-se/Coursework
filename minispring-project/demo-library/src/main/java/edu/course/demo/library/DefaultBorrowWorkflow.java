package edu.course.demo.library;

/**
 * 模板方法具体子类：用策略路由解析借期，并构造标准借阅记录。
 */
public class DefaultBorrowWorkflow extends AbstractBorrowWorkflow {

    private final BorrowPolicyRouter policyRouter;

    public DefaultBorrowWorkflow(BookCatalog catalog,
                                 BorrowRecordStore recordStore,
                                 BorrowPolicyRouter policyRouter,
                                 BorrowEventPublisher eventPublisher) {
        super(catalog, recordStore, eventPublisher);
        if (policyRouter == null) {
            throw new IllegalArgumentException("BorrowPolicyRouter 不能为 null");
        }
        this.policyRouter = policyRouter;
    }

    @Override
    protected int resolveLoanDays(BorrowRequest request) {
        return policyRouter.select(request.getPatronType()).loanDays();
    }

    @Override
    protected BorrowRecord buildRecord(BorrowRequest request, int days) {
        return new BorrowRecord(
                request.getBorrowerId(),
                request.getBookId(),
                days,
                request.getPatronType());
    }
}
