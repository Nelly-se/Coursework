package edu.course.demo.library;

/**
 * 借阅成功事件发布入口。
 * 成员4只依赖此接口；成员5提供真实同步分发实现。
 */
public interface BorrowEventPublisher {

    void publish(BorrowSucceededEvent event);
}
