package edu.course.demo.venue;

import java.util.ArrayList;
import java.util.List;

/**
 * 模拟邮件通知实现。内部用 List 记录每次 send() 的收件人、消息与调用次数，
 * 供集成测试核对。默认注册名 "emailNotice"（由装配方声明）。
 */
public class EmailNoticeSender implements NoticeSender {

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

    public String getLastRecipient() {
        return recipients.isEmpty() ? null : recipients.get(recipients.size() - 1);
    }

    public String getLastMessage() {
        return messages.isEmpty() ? null : messages.get(messages.size() - 1);
    }
}
