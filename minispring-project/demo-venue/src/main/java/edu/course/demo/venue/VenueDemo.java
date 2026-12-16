package edu.course.demo.venue;

import edu.course.minispring.BeanAccessStats;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.aop.InterceptorTrace;

import java.lang.reflect.Proxy;
import java.util.List;

/**
 * 场地登记演示入口，运行任务书 V01、V02 情境并打印可核对的结果。
 *
 * <p>装配方式与任务书“外部调用示例”一致：显式注册 venueStore、emailNotice、venueService，
 * VenueService 通过 @Qualifier("emailNotice") 选定邮件通知。
 * 自动化断言见 minispring-tests 中的 VenueIntegrationTest（T14），本入口只用于演示。</p>
 *
 * <p>由成员5在最终集成时补充；没有修改成员3已有的场地业务类。</p>
 */
public final class VenueDemo {

    private VenueDemo() {
    }

    public static void main(String[] args) {
        System.out.println("===== 场地登记演示 =====");
        try (MiniApplicationContext ctx = new MiniApplicationContext()) {
            ctx.register("venueStore", VenueStore.class, ScopeType.SINGLETON);
            ctx.register("emailNotice", EmailNoticeSender.class, ScopeType.SINGLETON);
            ctx.register("venueService", VenueService.class, ScopeType.SINGLETON);
            ctx.start();

            System.out.println("[V01] A-801 登记教学楼201，邮件通知小林");
            VenueOperations service = ctx.getBean(VenueOperations.class);
            String receipt = service.reserve("A-801", "教学楼201", "小林");
            VenueStore store = ctx.getBean(VenueStore.class);
            EmailNoticeSender email = ctx.getBean(EmailNoticeSender.class);
            System.out.println("  回执=" + receipt);
            System.out.println("  记录 A-801:教学楼201 已保存=" + store.contains("A-801", "教学楼201")
                    + "，登记总数=" + service.getRegisteredCount());
            System.out.println("  邮件通知 " + email.getSendCount() + " 次: to "
                    + email.getLastRecipient() + ": " + email.getLastMessage());

            System.out.println("[V02] 两次获取场地服务接口");
            VenueOperations again = ctx.getBean(VenueOperations.class);
            System.out.println("  两次获取为同一对象=" + (service == again)
                    + "，是 JDK 代理=" + Proxy.isProxyClass(again.getClass()));
            InterceptorTrace.startCapture();
            try {
                again.reserve("A-802", "教学楼305", "小王");
            } finally {
                List<String> trace = InterceptorTrace.stopCapture();
                System.out.println("  reserve 拦截器轨迹=" + trace);
            }
            InterceptorTrace.startCapture();
            try {
                again.getRegisteredCount();
            } finally {
                List<String> trace = InterceptorTrace.stopCapture();
                System.out.println("  getRegisteredCount（未标注 @Monitored）拦截器轨迹=" + trace);
            }
            System.out.println("  登记总数=" + again.getRegisteredCount()
                    + "，邮件通知共 " + email.getSendCount() + " 次");

            BeanAccessStats stats = ctx.getBeanAccessStats();
            System.out.println("-- 容器 getBean 统计: total=" + stats.getTotalRequests()
                    + " success=" + stats.getSuccessfulRequests()
                    + " failed=" + stats.getFailedRequests());
        }
    }
}
