package edu.course.demo.library;

import edu.course.minispring.Monitored;

/**
 * 图书借阅业务实现。
 * borrow() 标注 @Monitored，经接口调用时走日志+计时拦截器。
 */
public class LibraryService implements LibraryOperations {

    private final AbstractBorrowWorkflow workflow;
    private final BookCatalog catalog;
    private final BorrowRecordStore recordStore;

    public LibraryService(AbstractBorrowWorkflow workflow,
                          BookCatalog catalog,
                          BorrowRecordStore recordStore) {
        if (workflow == null || catalog == null || recordStore == null) {
            throw new IllegalArgumentException("LibraryService 依赖不能为 null");
        }
        this.workflow = workflow;
        this.catalog = catalog;
        this.recordStore = recordStore;
    }

    @Override
    @Monitored
    public BorrowRecord borrow(BorrowRequest request) {
        return workflow.execute(request);
    }

    @Override
    public void returnBook(String bookId) {
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("bookId 不能为空");
        }
        Book book = catalog.getRequired(bookId);
        if (!book.canReturn()) {
            throw new IllegalStateException(
                    "图书不可归还: " + bookId + "，当前状态=" + book.getStateName());
        }
        book.returnBook();
    }

    @Override
    public int getRecordCount() {
        return recordStore.size();
    }
}
