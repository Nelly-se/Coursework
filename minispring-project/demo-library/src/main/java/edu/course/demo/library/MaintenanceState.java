package edu.course.demo.library;

/** 维修中状态：不可借也不可还。 */
public final class MaintenanceState implements BookState {

    public static final MaintenanceState INSTANCE = new MaintenanceState();

    private MaintenanceState() {
    }

    @Override
    public boolean canBorrow() {
        return false;
    }

    @Override
    public boolean canReturn() {
        return false;
    }

    @Override
    public BookState onBorrow() {
        throw new IllegalStateException("MAINTENANCE 状态不可借出");
    }

    @Override
    public BookState onReturn() {
        throw new IllegalStateException("MAINTENANCE 状态不可归还");
    }

    @Override
    public String name() {
        return "MAINTENANCE";
    }
}
