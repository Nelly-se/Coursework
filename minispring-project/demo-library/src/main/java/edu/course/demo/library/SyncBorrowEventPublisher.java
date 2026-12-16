package edu.course.demo.library;

import java.util.ArrayList;
import java.util.List;

/**
 * 同步借阅事件发布器（观察者模式中的主题）。
 *
 * <ul>
 *   <li>监听器在装配入口通过 {@link #addListener} 显式登记，不依赖框架级事件总线或集合注入；</li>
 *   <li>{@link #publish} 在调用线程内按登记顺序依次通知每个监听器，返回时所有监听器均已处理完毕；</li>
 *   <li>监听器抛出的异常原样传播给调用方，不做重试、回滚或补偿（任务书不要求）。</li>
 * </ul>
 */
public class SyncBorrowEventPublisher implements BorrowEventPublisher {

    private final List<BorrowEventListener> listeners = new ArrayList<>();

    public void addListener(BorrowEventListener listener) {
        if (listener == null) {
            throw new IllegalArgumentException("listener 不能为 null");
        }
        if (listeners.contains(listener)) {
            throw new IllegalStateException("监听器已登记，不能重复登记: " + listener.getClass().getSimpleName());
        }
        listeners.add(listener);
    }

    @Override
    public void publish(BorrowSucceededEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event 不能为 null");
        }
        for (BorrowEventListener listener : List.copyOf(listeners)) {
            listener.onBorrowSucceeded(event);
        }
    }

    public int getListenerCount() {
        return listeners.size();
    }
}
