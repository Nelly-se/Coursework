package edu.course.demo.library;

import java.util.ArrayList;
import java.util.List;

/**
 * 可观察的事件发布替身，供 T15 断言成功/失败是否发布事件。
 * 成员5接入真实发布器后，装配时替换即可，借阅主流程无需修改。
 */
public class RecordingBorrowEventPublisher implements BorrowEventPublisher {

    private final List<BorrowSucceededEvent> events = new ArrayList<>();

    @Override
    public void publish(BorrowSucceededEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event 不能为 null");
        }
        events.add(event);
    }

    public int getPublishCount() {
        return events.size();
    }

    public List<BorrowSucceededEvent> getEvents() {
        return List.copyOf(events);
    }

    public BorrowSucceededEvent getLastEvent() {
        if (events.isEmpty()) {
            return null;
        }
        return events.get(events.size() - 1);
    }
}
