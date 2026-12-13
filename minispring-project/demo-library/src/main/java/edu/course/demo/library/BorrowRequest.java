package edu.course.demo.library;

/** 一次借阅请求的输入数据。 */
public final class BorrowRequest {

    private final String borrowerId;
    private final PatronType patronType;
    private final String bookId;

    public BorrowRequest(String borrowerId, PatronType patronType, String bookId) {
        if (borrowerId == null || borrowerId.isBlank()) {
            throw new IllegalArgumentException("借阅者标识不能为空");
        }
        if (patronType == null) {
            throw new IllegalArgumentException("身份类别不能为 null");
        }
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("图书标识不能为空");
        }
        this.borrowerId = borrowerId;
        this.patronType = patronType;
        this.bookId = bookId;
    }

    public String getBorrowerId() {
        return borrowerId;
    }

    public PatronType getPatronType() {
        return patronType;
    }

    public String getBookId() {
        return bookId;
    }
}
