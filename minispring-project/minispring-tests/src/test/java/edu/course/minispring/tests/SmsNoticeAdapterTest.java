package edu.course.minispring.tests;

import edu.course.demo.library.LegacySmsClient;
import edu.course.demo.library.NoticeSendException;
import edu.course.demo.library.NoticeSender;
import edu.course.demo.library.SmsNoticeAdapter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** T17：短信适配器调用第三方接口，正确映射 true/false 结果（成员5，适配器单独测试）。 */
class SmsNoticeAdapterTest {

    @Test
    @DisplayName("T17: pushText 返回 true 时，适配器正常返回，号码与内容原样传给第三方且只调用一次")
    void t17_successDelegatesToPushTextOnce() {
        LegacySmsClient client = new LegacySmsClient();
        NoticeSender sender = new SmsNoticeAdapter(client);

        assertDoesNotThrow(() -> sender.send("13800000001", "借阅成功:B-1，借期14天"));

        assertEquals(1, client.getPushCount());
        assertEquals(List.of("13800000001"), client.getPhones());
        assertEquals(List.of("借阅成功:B-1，借期14天"), client.getTexts());
    }

    @Test
    @DisplayName("T17/L08: pushText 返回 false 时，适配器抛出可识别的 NoticeSendException")
    void t17_falseResultMapsToNoticeSendException() {
        LegacySmsClient client = LegacySmsClient.unavailableGateway();
        NoticeSender sender = new SmsNoticeAdapter(client);

        NoticeSendException ex = assertThrows(NoticeSendException.class,
                () -> sender.send("13800000002", "借阅成功:B-2，借期30天"));

        assertEquals("SMS", ex.getChannel());
        assertEquals("13800000002", ex.getRecipient());
        assertTrue(ex.getMessage().contains("pushText 返回 false"));
        assertEquals(1, client.getPushCount(), "失败时第三方接口也只被调用一次，不重试");
        assertEquals(List.of("13800000002"), client.getPhones());
        assertEquals(List.of("借阅成功:B-2，借期30天"), client.getTexts());
    }

    @Test
    @DisplayName("T17: 空号码被模拟网关拒绝（返回 false），同样映射为 NoticeSendException")
    void t17_blankPhoneRejectedByGateway() {
        LegacySmsClient client = new LegacySmsClient();
        NoticeSender sender = new SmsNoticeAdapter(client);

        assertThrows(NoticeSendException.class, () -> sender.send(" ", "借阅成功:B-3，借期14天"));
        assertEquals(1, client.getPushCount());
    }

    @Test
    @DisplayName("T17: 第三方组件保持任务书给定的类声明和 pushText 签名")
    void t17_legacyClientContractUnchanged() throws Exception {
        assertTrue(Modifier.isPublic(LegacySmsClient.class.getModifiers()));
        assertTrue(Modifier.isFinal(LegacySmsClient.class.getModifiers()));
        assertEquals(Object.class, LegacySmsClient.class.getSuperclass());
        assertEquals(0, LegacySmsClient.class.getInterfaces().length);

        Method pushText = LegacySmsClient.class.getMethod("pushText", String.class, String.class);
        assertTrue(Modifier.isPublic(pushText.getModifiers()));
        assertEquals(boolean.class, pushText.getReturnType());
    }

    @Test
    @DisplayName("T17: 适配器以组合方式持有 LegacySmsClient，并实现 NoticeSender")
    void t17_adapterUsesComposition() {
        assertTrue(NoticeSender.class.isAssignableFrom(SmsNoticeAdapter.class));
        assertEquals(Object.class, SmsNoticeAdapter.class.getSuperclass());
        List<Class<?>> fieldTypes = Arrays.stream(SmsNoticeAdapter.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getType)
                .<Class<?>>map(type -> type)
                .toList();
        assertEquals(List.of(LegacySmsClient.class), fieldTypes);
    }

    @Test
    @DisplayName("T17: 适配器拒绝 null 第三方客户端")
    void t17_rejectsNullClient() {
        assertThrows(IllegalArgumentException.class, () -> new SmsNoticeAdapter(null));
    }
}
