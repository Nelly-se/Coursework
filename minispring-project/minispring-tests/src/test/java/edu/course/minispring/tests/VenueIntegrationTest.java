package edu.course.minispring.tests;

import edu.course.demo.venue.CampusNoticeSender;
import edu.course.demo.venue.EmailNoticeSender;
import edu.course.demo.venue.VenueOperations;
import edu.course.demo.venue.VenueService;
import edu.course.demo.venue.VenueStore;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.aop.InterceptorTrace;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * T14：场地登记业务完整集成，用真实 MiniApplicationContext 装配。
 * 验证 @Qualifier("emailNotice") 精确选择、AOP 增强、回执/通知/计数全部正确。
 */
class VenueIntegrationTest {

    @Test
    @DisplayName("T14: 真实容器装配场地业务，登记完整流程 + 通知内容 + 计数正确")
    void t14_venueReserveThroughContainer() {
        MiniApplicationContext ctx = new MiniApplicationContext();
        ctx.register("venueStore", VenueStore.class, ScopeType.SINGLETON);
        ctx.register("emailNotice", EmailNoticeSender.class, ScopeType.SINGLETON);
        ctx.register("venueService", VenueService.class, ScopeType.SINGLETON);
        ctx.start();

        try {
            VenueOperations service = ctx.getBean(VenueOperations.class);
            assertTrue(Proxy.isProxyClass(service.getClass()));

            // V01 验收场景
            InterceptorTrace.startCapture();
            String receipt;
            List<String> trace;
            try {
                receipt = service.reserve("A-801", "教学楼201", "小林");
            } finally {
                trace = InterceptorTrace.stopCapture();
            }
            assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"), trace);
            assertEquals("场地已登记:A-801:教学楼201", receipt);
            assertEquals(1, service.getRegisteredCount());
            assertTrue(ctx.getBean(VenueStore.class).contains("A-801", "教学楼201"),
                    "回执正确的同时，也必须真正保存活动编号和场地记录");

            EmailNoticeSender notice = ctx.getBean(EmailNoticeSender.class);
            assertEquals(1, notice.getSendCount());
            assertEquals("小林", notice.getLastRecipient());
            assertEquals("场地已登记:A-801:教学楼201", notice.getLastMessage());
        } finally {
            ctx.close();
        }
    }

    @Test
    @DisplayName("T14: @Qualifier 精确选择 emailNotice，而非不同类型的 CampusNoticeSender")
    void t14_qualifierPicksEmailNotice() {
        MiniApplicationContext ctx = new MiniApplicationContext();
        ctx.register("venueStore", VenueStore.class, ScopeType.SINGLETON);
        // 注册两个 NoticeSender 实现（不同类名），VenueService 用 @Qualifier("emailNotice")
        ctx.register("otherNotice", CampusNoticeSender.class, ScopeType.SINGLETON);
        ctx.register("emailNotice", EmailNoticeSender.class, ScopeType.SINGLETON);
        ctx.register("venueService", VenueService.class, ScopeType.SINGLETON);
        ctx.start();

        try {
            VenueOperations service = ctx.getBean(VenueOperations.class);
            String receipt = service.reserve("A-100", "行政楼101", "张三");
            assertEquals("场地已登记:A-100:行政楼101", receipt);
            assertEquals(1, service.getRegisteredCount());

            // emailNotice 有一次通知，CampusNoticeSender 一次没有
            EmailNoticeSender emailNotice = (EmailNoticeSender) ctx.getBean("emailNotice");
            CampusNoticeSender otherNotice = (CampusNoticeSender) ctx.getBean("otherNotice");
            assertEquals(1, emailNotice.getSendCount());
            assertEquals(0, otherNotice.getSendCount(),
                    "@Qualifier(\"emailNotice\") 应精确按名称选择 EmailNoticeSender，CampusNoticeSender 不应被调用");
        } finally {
            ctx.close();
        }
    }

    @Test
    @DisplayName("T14/V02: 两次获取同一场地代理，未监控查询不增强，按实现类获取失败")
    void t14_venueServiceProxyAccessibleOnlyViaInterface() {
        MiniApplicationContext ctx = new MiniApplicationContext();
        ctx.register("venueStore", VenueStore.class, ScopeType.SINGLETON);
        ctx.register("emailNotice", EmailNoticeSender.class, ScopeType.SINGLETON);
        ctx.register("venueService", VenueService.class, ScopeType.SINGLETON);
        ctx.start();

        try {
            VenueOperations first = ctx.getBean(VenueOperations.class);
            VenueOperations second = ctx.getBean(VenueOperations.class);
            assertSame(first, second);
            assertTrue(Proxy.isProxyClass(first.getClass()));

            InterceptorTrace.startCapture();
            List<String> trace;
            try {
                assertEquals(0, first.getRegisteredCount());
            } finally {
                trace = InterceptorTrace.stopCapture();
            }
            assertTrue(trace.isEmpty(), "未标注 Monitored 的查询方法不执行增强");
            assertThrows(ClassCastException.class,
                    () -> ctx.getBean(VenueService.class),
                    "代理只实现 VenueOperations 接口，不能转 VenueService 实现类");
        } finally {
            ctx.close();
        }
    }
}
