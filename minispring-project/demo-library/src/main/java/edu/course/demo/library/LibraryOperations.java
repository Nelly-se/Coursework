package edu.course.demo.library;

/** 图书借阅对外接口；JDK 代理只认业务接口。 */
public interface LibraryOperations {

    /**
     * 借阅图书。成功返回借阅记录（状态→BORROWED、记录+1、发布一次成功事件）；
     * 失败抛出 IllegalStateException，且状态、记录、事件均不变。
     */
    BorrowRecord borrow(BorrowRequest request);

    /**
     * 归还图书。仅 BORROWED 可归还为 AVAILABLE；其他状态抛出 IllegalStateException。
     */
    void returnBook(String bookId);

    /** 当前借阅记录条数。 */
    int getRecordCount();
}
