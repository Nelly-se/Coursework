package edu.course.demo.library;

/** 图书领域对象：状态委托给 BookState 对象。 */
public class Book {

    private final String bookId;
    private BookState state;

    public Book(String bookId, BookState initialState) {
        if (bookId == null || bookId.isBlank()) {
            throw new IllegalArgumentException("bookId 不能为空");
        }
        if (initialState == null) {
            throw new IllegalArgumentException("initialState 不能为 null");
        }
        this.bookId = bookId;
        this.state = initialState;
    }

    public static Book available(String bookId) {
        return new Book(bookId, AvailableState.INSTANCE);
    }

    public static Book maintenance(String bookId) {
        return new Book(bookId, MaintenanceState.INSTANCE);
    }

    public String getBookId() {
        return bookId;
    }

    public BookState getState() {
        return state;
    }

    public String getStateName() {
        return state.name();
    }

    public boolean canBorrow() {
        return state.canBorrow();
    }

    public boolean canReturn() {
        return state.canReturn();
    }

    public void borrow() {
        state = state.onBorrow();
    }

    public void returnBook() {
        state = state.onReturn();
    }
}
