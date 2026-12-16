package edu.course.demo.library;

/**
 * 借阅模板方法：固定主流程，具体子类覆盖期限解析与记录构造等扩展步骤。
 * 失败必须在状态变更与写记录之前抛出，保证失败不改状态、不增记录、不发事件。
 */
public abstract class AbstractBorrowWorkflow {

    private final BookCatalog catalog;
    private final BorrowRecordStore recordStore;
    private final BorrowEventPublisher eventPublisher;

    protected AbstractBorrowWorkflow(BookCatalog catalog,
                                     BorrowRecordStore recordStore,
                                     BorrowEventPublisher eventPublisher) {
        if (catalog == null || recordStore == null || eventPublisher == null) {
            throw new IllegalArgumentException("借阅流程依赖不能为 null");
        }
        this.catalog = catalog;
        this.recordStore = recordStore;
        this.eventPublisher = eventPublisher;
    }

    protected final BookCatalog getCatalog() {
        return catalog;
    }

    protected final BorrowRecordStore getRecordStore() {
        return recordStore;
    }

    protected final BorrowEventPublisher getEventPublisher() {
        return eventPublisher;
    }

    /** 模板方法：顺序固定，子类不可改主序。 */
    public final BorrowRecord execute(BorrowRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("BorrowRequest 不能为 null");
        }
        Book book = catalog.getRequired(request.getBookId());
        if (!book.canBorrow()) {
            throw new IllegalStateException(
                    "图书不可借出: " + book.getBookId() + "，当前状态=" + book.getStateName());
        }

        int days = resolveLoanDays(request);
        BorrowRecord record = buildRecord(request, days);

        book.borrow();
        recordStore.add(record);
        eventPublisher.publish(new BorrowSucceededEvent(
                record.getBorrowerId(),
                record.getBookId(),
                record.getLoanDays(),
                record.getPatronType()));
        return record;
    }

    /** 扩展点：按身份解析借期。 */
    protected abstract int resolveLoanDays(BorrowRequest request);

    /** 扩展点：构造借阅记录。 */
    protected abstract BorrowRecord buildRecord(BorrowRequest request, int days);
}
