package edu.course.demo.library;

/**
 * 图书状态对象（状态模式）。
 * AVAILABLE 可借不可还，BORROWED 可还可再借拒绝，MAINTENANCE 借还均拒绝。
 */
public interface BookState {

    boolean canBorrow();

    boolean canReturn();

    BookState onBorrow();

    BookState onReturn();

    String name();
}
