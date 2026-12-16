package edu.course.demo.library;

/**
 * 借阅成功事件监听器（观察者模式中的观察者）。
 * 通知、审计等后续动作各自实现本接口，借阅主流程只依赖 BorrowEventPublisher，
 * 不知道具体有哪些监听器。
 */
public interface BorrowEventListener {

    void onBorrowSucceeded(BorrowSucceededEvent event);
}
