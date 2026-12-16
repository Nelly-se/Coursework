package edu.course.demo.library;

/** 成功借阅后的内存记录。 */
public final class BorrowRecord {

    private final String borrowerId;
    private final String bookId;
    private final int loanDays;
    private final PatronType patronType;

    public BorrowRecord(String borrowerId, String bookId, int loanDays, PatronType patronType) {
        if (borrowerId == null || borrowerId.isBlank()) {
            throw new IllegalArgumentException("借阅者标识不能为空");
        }
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("图书标识不能为空");
        }
        if (loanDays <= 0) {
            throw new IllegalArgumentException("借期必须为正数");
        }
        if (patronType == null) {
            throw new IllegalArgumentException("身份类别不能为 null");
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
