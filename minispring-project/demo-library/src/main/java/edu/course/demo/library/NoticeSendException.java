package edu.course.demo.library;

/** 通知渠道明确报告发送失败时抛出的可识别异常。 */
public class NoticeSendException extends RuntimeException {

    private final String channel;
    private final String recipient;

    public NoticeSendException(String channel, String recipient, String message) {
        super(message);
        this.channel = channel;
        this.recipient = recipient;
    }

    public String getChannel() {
        return channel;
    }

    public String getRecipient() {
        return recipient;
    }
}
