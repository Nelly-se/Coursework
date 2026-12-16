package edu.course.demo.library;

import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;

/**
 * 图书借阅业务的装配入口：用 MiniSpring 显式注册协作组件，并在启动后登记监听器。
 *
 * <p>两套配置只在“通知渠道”一处不同：</p>
 * <ul>
 *   <li>EMAIL：noticeSender = MockEmailNoticeSender；</li>
 *   <li>SMS：legacySmsClient = LegacySmsClient，noticeSender = SmsNoticeAdapter。</li>
 * </ul>
 * 借阅主流程（LibraryService / DefaultBorrowWorkflow）、NoticeListener、AuditListener
 * 在两套配置中是同一批类，切换渠道不修改它们，也不修改 minispring-core。
 *
 * <p>监听器按任务书允许的方式在这里调用 addListener 显式登记，
 * 不使用框架级事件总线或集合注入。Book 等领域数据对象由业务代码直接创建。</p>
 */
public final class LibraryAssembly {

    private LibraryAssembly() {
    }

    /** 按渠道创建并启动容器，返回前已完成监听器登记；调用方负责 close()。 */
    public static MiniApplicationContext createContext(NoticeChannel channel) {
        if (channel == null) {
            throw new IllegalArgumentException("channel 不能为 null");
        }
        MiniApplicationContext ctx = new MiniApplicationContext();
        try {
            registerBorrowBeans(ctx);
            switch (channel) {
                case EMAIL -> registerEmailChannel(ctx);
                case SMS -> registerSmsChannel(ctx);
            }
            ctx.start();
            wireListeners(ctx);
            return ctx;
        } catch (RuntimeException ex) {
            ctx.close();
            throw ex;
        }
    }

    /** 两套配置共用：借阅主流程、事件发布器、通知与审计监听器。 */
    static void registerBorrowBeans(MiniApplicationContext ctx) {
        ctx.register("bookCatalog", BookCatalog.class, ScopeType.SINGLETON);
        ctx.register("borrowRecordStore", BorrowRecordStore.class, ScopeType.SINGLETON);
        ctx.register("borrowPolicyRouter", BorrowPolicyRouter.class, ScopeType.SINGLETON);
        ctx.register("borrowEventPublisher", SyncBorrowEventPublisher.class, ScopeType.SINGLETON);
        ctx.register("borrowWorkflow", DefaultBorrowWorkflow.class, ScopeType.SINGLETON);
        ctx.register("libraryService", LibraryService.class, ScopeType.SINGLETON);
        ctx.register("noticeListener", NoticeListener.class, ScopeType.SINGLETON);
        ctx.register("auditListener", AuditListener.class, ScopeType.SINGLETON);
    }

    /** 邮件配置：模拟邮件实现 NoticeSender。 */
    static void registerEmailChannel(MiniApplicationContext ctx) {
        ctx.register("noticeSender", MockEmailNoticeSender.class, ScopeType.SINGLETON);
    }

    /** 短信配置：第三方客户端 + 适配器实现 NoticeSender。 */
    static void registerSmsChannel(MiniApplicationContext ctx) {
        ctx.register("legacySmsClient", LegacySmsClient.class, ScopeType.SINGLETON);
        ctx.register("noticeSender", SmsNoticeAdapter.class, ScopeType.SINGLETON);
    }

    /** 启动后显式登记监听器：先通知、后审计。 */
    static void wireListeners(MiniApplicationContext ctx) {
        SyncBorrowEventPublisher publisher = ctx.getBean(SyncBorrowEventPublisher.class);
        publisher.addListener(ctx.getBean(NoticeListener.class));
        publisher.addListener(ctx.getBean(AuditListener.class));
    }
}
