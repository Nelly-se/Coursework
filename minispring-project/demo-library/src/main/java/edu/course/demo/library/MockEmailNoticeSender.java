package edu.course.demo.library;

import java.util.ArrayList;
import java.util.List;

/**
 * 模拟邮件通知：不发送真实邮件，只记录收件人、内容与调用次数，供演示和测试核对。
 */
public class MockEmailNoticeSender implements NoticeSender {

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
