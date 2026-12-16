package edu.course.demo.library;

/** 可借出状态。 */
public final class AvailableState implements BookState {

    public static final AvailableState INSTANCE = new AvailableState();

    private AvailableState() {
    }

    @Override
    public boolean canBorrow() {
        return true;
    }

    @Override
    public boolean canReturn() {
        return false;
    }

    @Override
    public BookState onBorrow() {
        return BorrowedState.INSTANCE;
    }

    @Override
    public BookState onReturn() {
        throw new IllegalStateException("AVAILABLE 状态不可归还");
    }

    @Override
    public String name() {
        return "AVAILABLE";
    }
}
