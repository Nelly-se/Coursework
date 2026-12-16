package edu.course.demo.library;

/**
 * 短信适配器（适配器模式，对象适配器）：把不兼容的第三方 LegacySmsClient
 * 适配成本系统的 NoticeSender。
 *
 * <ul>
 *   <li>send(recipient, message) 转为 pushText(phone, text)，每次只调用一次；</li>
 *   <li>pushText 返回 false 时抛出 NoticeSendException，不吞掉失败；</li>
 *   <li>以组合方式持有 LegacySmsClient，不继承、不修改第三方组件。</li>
 * </ul>
 */
public class SmsNoticeAdapter implements NoticeSender {

    public static final String CHANNEL = "SMS";

    private final LegacySmsClient smsClient;

    public SmsNoticeAdapter(LegacySmsClient smsClient) {
        if (smsClient == null) {
            throw new IllegalArgumentException("LegacySmsClient 不能为 null");
        }
        this.smsClient = smsClient;
    }

    @Override
    public void send(String recipient, String message) {
        boolean accepted = smsClient.pushText(recipient, message);
        if (!accepted) {
            throw new NoticeSendException(CHANNEL, recipient,
                    "短信发送失败: 第三方 pushText 返回 false，接收者=" + recipient);
        }
    }
}
