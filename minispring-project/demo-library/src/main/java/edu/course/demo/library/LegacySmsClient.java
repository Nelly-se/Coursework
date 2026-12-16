package edu.course.demo.library;

import java.util.ArrayList;
import java.util.List;

/**
 * 模拟的第三方短信组件，视为不可修改：类声明 {@code public final class LegacySmsClient}
 * 与公开方法 {@code public boolean pushText(String phone, String text)} 均按任务书给定，
 * 业务代码只能通过 SmsNoticeAdapter 使用它。
 *
 * <p>不接入真实网络或网关，也没有凭据。每次 pushText 都会记录号码和内容；
 * 网关可用且号码非空时返回 true，否则返回 false。
 * {@link #unavailableGateway()} 用于模拟网关故障、观察 false 返回。
 * 记录读取方法只供演示和测试核对调用情况。</p>
 */
public final class LegacySmsClient {

    private final boolean gatewayAvailable;
    private final List<String> phones = new ArrayList<>();
    private final List<String> texts = new ArrayList<>();

    public LegacySmsClient() {
        this(true);
    }

    private LegacySmsClient(boolean gatewayAvailable) {
        this.gatewayAvailable = gatewayAvailable;
    }

    /** 构造一个模拟故障网关：所有 pushText 调用都返回 false。 */
    public static LegacySmsClient unavailableGateway() {
        return new LegacySmsClient(false);
    }

    public boolean pushText(String phone, String text) {
        // 模拟短信网关并记录调用；不接入真实网络
        phones.add(phone);
        texts.add(text);
        return gatewayAvailable && phone != null && !phone.isBlank();
    }

    public int getPushCount() {
        return phones.size();
    }

    public List<String> getPhones() {
        return List.copyOf(phones);
    }

    public List<String> getTexts() {
        return List.copyOf(texts);
    }
}
