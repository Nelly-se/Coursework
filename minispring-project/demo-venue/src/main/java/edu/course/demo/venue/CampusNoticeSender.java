package edu.course.demo.venue;

import java.util.ArrayList;
import java.util.List;

/**
 * 模拟校园通知实现（非邮件）。与 EmailNoticeSender 形成 NoticeSender 的两种实现，
 * 供 @Qualifier 精确选择 emailNotice 时作为对照。
 * 默认注册名由装配方决定，本类本身不指定 bean name。
 */
public class CampusNoticeSender implements NoticeSender {

    private final List<String> recipients = new ArrayList<>();
    private final List<String> messages = new ArrayList<>();

    @Override
    public void send(String recipient, String message) {
        recipients.add(recipient);
        messages.add(message);
    }

    public int getSendCount() {
        return recipients.size();
    }

    public List<String> getRecipients() {
        return List.copyOf(recipients);
    }

    public List<String> getMessages() {
        return List.copyOf(messages);
    }
}
