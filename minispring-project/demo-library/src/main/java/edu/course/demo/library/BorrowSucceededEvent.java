package edu.course.demo.library;

/**
 * 借阅成功事件。
 * 成员4在成功落库后发布；成员5负责同步分发到通知与审计监听器。
 */
public final class BorrowSucceededEvent {

    private final String borrowerId;
    private final String bookId;
    private final int loanDays;
    private final PatronType patronType;

    public BorrowSucceededEvent(String borrowerId, String bookId, int loanDays, PatronType patronType) {
        if (borrowerId == null || bookId == null || patronType == null) {
            throw new IllegalArgumentException("事件字段不能为 null");
        }
        this.borrowerId = borrowerId;
        this.bookId = bookId;
        this.loanDays = loanDays;
        this.patronType = patronType;
    }

    public String getBorrowerId() {
        return borrowerId;
    }

    public String getBookId() {
        return bookId;
    }

    public int getLoanDays() {
        return loanDays;
    }

    public PatronType getPatronType() {
        return patronType;
    }
}
