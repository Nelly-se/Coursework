package edu.course.minispring.tests;

import edu.course.demo.library.AuditListener;
import edu.course.demo.library.Book;
import edu.course.demo.library.BookCatalog;
import edu.course.demo.library.BorrowRecord;
import edu.course.demo.library.BorrowRequest;
import edu.course.demo.library.LegacySmsClient;
import edu.course.demo.library.LibraryAssembly;
import edu.course.demo.library.LibraryOperations;
import edu.course.demo.library.MockEmailNoticeSender;
import edu.course.demo.library.NoticeChannel;
import edu.course.demo.library.NoticeListener;
import edu.course.demo.library.PatronType;
import edu.course.demo.library.SmsNoticeAdapter;
import edu.course.demo.library.SyncBorrowEventPublisher;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.aop.InterceptorTrace;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * T18：不修改 minispring-core，用真实 MiniSpring 容器装配图书借阅与短信适配器并执行，AOP 仍生效（成员5）。
 */
class LibrarySmsIntegrationTest {

    @Test
    @DisplayName("T18/L07: 短信配置下借阅成功，pushText 调用一次，接收者与内容正确，审计一次")
    void t18_smsChannelBorrowSucceeds() {
        try (MiniApplicationContext ctx = LibraryAssembly.createContext(NoticeChannel.SMS)) {
            ctx.getBean(BookCatalog.class).add(Book.available("B-101"));
            LibraryOperations library = ctx.getBean(LibraryOperations.class);

            BorrowRecord record = library.borrow(new BorrowRequest("13800000001", PatronType.STUDENT, "B-101"));

            LegacySmsClient sms = ctx.getBean(LegacySmsClient.class);
            assertEquals(14, record.getLoanDays());
            assertEquals("13800000001", record.getBorrowerId());
            assertEquals("B-101", record.getBookId());
            assertEquals("BORROWED", ctx.getBean(BookCatalog.class).getRequired("B-101").getStateName());
            assertEquals(1, library.getRecordCount());
            assertEquals(1, sms.getPushCount());
            assertEquals(List.of("13800000001"), sms.getPhones());
            assertEquals(List.of("借阅成功:B-101，借期14天"), sms.getTexts());
            assertEquals(1, ctx.getBean(NoticeListener.class).getReceivedCount());
            assertEquals(1, ctx.getBean(AuditListener.class).getReceivedCount());
        }
    }

    @Test
    @DisplayName("T18/L06: 短信配置下经 LibraryOperations 代理调用，拦截器轨迹正确且目标只执行一次")
    void t18_aopStillAppliesWithSmsChannel() {
        try (MiniApplicationContext ctx = LibraryAssembly.createContext(NoticeChannel.SMS)) {
            ctx.getBean(BookCatalog.class).add(Book.available("B-102"));
            // 测试用监听器：事件在 borrow 目标方法内部同步发布，借此记录目标执行位置。
            ctx.getBean(SyncBorrowEventPublisher.class).addListener(event -> InterceptorTrace.record("target"));
            LibraryOperations library = ctx.getBean(LibraryOperations.class);
            assertTrue(Proxy.isProxyClass(library.getClass()), "LibraryOperations 应为 JDK 代理");

            InterceptorTrace.startCapture();
            List<String> trace;
            try {
                library.borrow(new BorrowRequest("13800000003", PatronType.TEACHER, "B-102"));
            } finally {
                trace = InterceptorTrace.stopCapture();
            }

            assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"), trace);
            assertEquals(1, library.getRecordCount(), "目标只执行一次，只新增一条借阅记录");
            assertEquals("BORROWED", ctx.getBean(BookCatalog.class).getRequired("B-102").getStateName());
            assertEquals(1, ctx.getBean(LegacySmsClient.class).getPushCount());
        }
    }

    @Test
    @DisplayName("T18: 短信配置下借阅被拒绝，不调用第三方短信、不写审计")
    void t18_rejectedBorrowDoesNotSendSms() {
        try (MiniApplicationContext ctx = LibraryAssembly.createContext(NoticeChannel.SMS)) {
            ctx.getBean(BookCatalog.class).add(Book.maintenance("B-103"));
            LibraryOperations library = ctx.getBean(LibraryOperations.class);

            assertThrows(IllegalStateException.class,
                    () -> library.borrow(new BorrowRequest("13800000004", PatronType.STUDENT, "B-103")));

            assertEquals(0, ctx.getBean(LegacySmsClient.class).getPushCount());
            assertEquals(0, ctx.getBean(AuditListener.class).getReceivedCount());
        }
    }

    @Test
    @DisplayName("T18: 两套配置只替换 noticeSender，借阅主流程与监听器使用同一批类")
    void t18_switchChannelOnlyChangesAssembly() {
        try (MiniApplicationContext emailCtx = LibraryAssembly.createContext(NoticeChannel.EMAIL);
             MiniApplicationContext smsCtx = LibraryAssembly.createContext(NoticeChannel.SMS)) {

            assertInstanceOf(MockEmailNoticeSender.class, emailCtx.getBean("noticeSender"));
            assertInstanceOf(SmsNoticeAdapter.class, smsCtx.getBean("noticeSender"));

            assertSame(emailCtx.getBean("noticeListener").getClass(), smsCtx.getBean("noticeListener").getClass());
            assertSame(emailCtx.getBean("borrowWorkflow").getClass(), smsCtx.getBean("borrowWorkflow").getClass());
            assertTrue(Proxy.isProxyClass(emailCtx.getBean("libraryService").getClass()));
            assertTrue(Proxy.isProxyClass(smsCtx.getBean("libraryService").getClass()));

            assertThrows(RuntimeException.class, () -> smsCtx.getBean(MockEmailNoticeSender.class),
                    "短信配置中不应存在邮件实现");
            assertThrows(RuntimeException.class, () -> emailCtx.getBean(LegacySmsClient.class),
                    "邮件配置中不应存在短信客户端");
        }
    }

    @Test
    @DisplayName("T18: 短信适配器经构造器注入为同一个 LegacySmsClient 单例")
    void t18_adapterReceivesContainerManagedClient() {
        try (MiniApplicationContext ctx = LibraryAssembly.createContext(NoticeChannel.SMS)) {
            ctx.getBean(BookCatalog.class).add(Book.available("B-104"));
            LegacySmsClient sms = ctx.getBean(LegacySmsClient.class);
            assertSame(sms, ctx.getBean("legacySmsClient"));

            ctx.getBean(LibraryOperations.class)
                    .borrow(new BorrowRequest("13800000005", PatronType.STUDENT, "B-104"));

            assertEquals(1, sms.getPushCount(), "容器获取的客户端就是适配器实际调用的客户端");
        }
    }
}
