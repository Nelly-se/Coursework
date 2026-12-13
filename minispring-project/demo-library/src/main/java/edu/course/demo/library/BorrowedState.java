package edu.course.demo.library;

/** 已借出状态。 */
public final class BorrowedState implements BookState {

    public static final BorrowedState INSTANCE = new BorrowedState();

    private BorrowedState() {
    }

    @Override
    public boolean canBorrow() {
        return false;
    }

    @Override
    public boolean canReturn() {
        return true;
    }

    @Override
    public BookState onBorrow() {
        throw new IllegalStateException("BORROWED 状态不可再次借出");
    }

    @Override
    public BookState onReturn() {
        return AvailableState.INSTANCE;
    }

    @Override
    public String name() {
        return "BORROWED";
    }
}
