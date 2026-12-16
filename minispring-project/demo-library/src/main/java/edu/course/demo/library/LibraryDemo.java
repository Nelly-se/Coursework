package edu.course.demo.library;

import edu.course.minispring.BeanAccessStats;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.aop.InterceptorTrace;

import java.util.List;

/**
 * 图书借阅演示入口，依次运行任务书 L01—L08 情境并打印可核对的结果。
 *
 * <p>参数：email 只运行邮件配置；sms 只运行短信配置；不带参数两者都运行。
 * 自动化断言见 minispring-tests 中的 T15—T18 测试，本入口只用于演示。</p>
 */
public final class LibraryDemo {

    private LibraryDemo() {
    }

    public static void main(String[] args) {
        String mode = args.length == 0 ? "all" : args[0].toLowerCase();
        switch (mode) {
            case "email" -> runEmailDemo();
            case "sms" -> runSmsDemo();
            case "all" -> {
                runEmailDemo();
                System.out.println();
                runSmsDemo();
            }
            default -> {
                System.err.println("用法: LibraryDemo [email|sms]");
                System.exit(2);
            }
        }
    }

    /** 邮件配置：L01—L06。 */
    static void runEmailDemo() {
        System.out.println("===== 图书借阅演示：邮件通知配置 =====");
        try (MiniApplicationContext ctx = LibraryAssembly.createContext(NoticeChannel.EMAIL)) {
            BookCatalog catalog = ctx.getBean(BookCatalog.class);
            catalog.add(Book.available("B-001"));
            catalog.add(Book.available("B-002"));
            catalog.add(Book.maintenance("B-003"));

            LibraryOperations library = ctx.getBean(LibraryOperations.class);
            MockEmailNoticeSender email = ctx.getBean(MockEmailNoticeSender.class);
            AuditListener audit = ctx.getBean(AuditListener.class);

            System.out.println("[L01] 学生 stu-01 借 B-001");
            borrowAndReport(library, catalog, new BorrowRequest("stu-01", PatronType.STUDENT, "B-001"));
            System.out.println("[L02] 教师 tea-01 借 B-002");
            borrowAndReport(library, catalog, new BorrowRequest("tea-01", PatronType.TEACHER, "B-002"));
            System.out.println("[L03] 学生 stu-02 再借已借出的 B-001");
            borrowAndReport(library, catalog, new BorrowRequest("stu-02", PatronType.STUDENT, "B-001"));
            System.out.println("[L04] 学生 stu-02 借维修中的 B-003");
            borrowAndReport(library, catalog, new BorrowRequest("stu-02", PatronType.STUDENT, "B-003"));

            System.out.println("[L05] 归还 B-001 后由 stu-02 再次借阅");
            library.returnBook("B-001");
            System.out.println("  归还后状态=" + catalog.getRequired("B-001").getStateName());
            borrowAndReport(library, catalog, new BorrowRequest("stu-02", PatronType.STUDENT, "B-001"));

            System.out.println("[L06] 经 LibraryOperations 代理调用被 @Monitored 的 borrow");
            catalog.add(Book.available("B-004"));
            InterceptorTrace.startCapture();
            try {
                library.borrow(new BorrowRequest("tea-02", PatronType.TEACHER, "B-004"));
            } finally {
                List<String> trace = InterceptorTrace.stopCapture();
                System.out.println("  拦截器轨迹=" + trace);
            }

            System.out.println("-- 邮件发送 " + email.getSendCount() + " 次");
            for (int i = 0; i < email.getSendCount(); i++) {
                System.out.println("   to " + email.getRecipients().get(i) + ": " + email.getMessages().get(i));
            }
            System.out.println("-- 审计记录 " + audit.getReceivedCount() + " 条");
            audit.getEntries().forEach(entry -> System.out.println("   " + entry));
            printStats(ctx.getBeanAccessStats());
        }
    }

    /** 短信配置：L07、L08。 */
    static void runSmsDemo() {
        System.out.println("===== 图书借阅演示：短信适配器配置 =====");
        try (MiniApplicationContext ctx = LibraryAssembly.createContext(NoticeChannel.SMS)) {
            BookCatalog catalog = ctx.getBean(BookCatalog.class);
            catalog.add(Book.available("B-101"));
            LibraryOperations library = ctx.getBean(LibraryOperations.class);
            LegacySmsClient sms = ctx.getBean(LegacySmsClient.class);
            AuditListener audit = ctx.getBean(AuditListener.class);

            System.out.println("[L07] 学生 13800000001 借 B-101，通知经 SmsNoticeAdapter 发送");
            borrowAndReport(library, catalog, new BorrowRequest("13800000001", PatronType.STUDENT, "B-101"));
            System.out.println("  pushText 调用 " + sms.getPushCount() + " 次: phone="
                    + sms.getPhones() + " text=" + sms.getTexts());
            System.out.println("  审计记录 " + audit.getReceivedCount() + " 条");
            printStats(ctx.getBeanAccessStats());
        }

        System.out.println("[L08] 第三方网关返回 false，单独验证适配器");
        LegacySmsClient failingClient = LegacySmsClient.unavailableGateway();
        NoticeSender adapter = new SmsNoticeAdapter(failingClient);
        try {
            adapter.send("13800000002", "借阅成功:B-102，借期14天");
            System.out.println("  未抛出异常（不符合预期）");
        } catch (NoticeSendException ex) {
            System.out.println("  适配器抛出 " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            System.out.println("  pushText 调用 " + failingClient.getPushCount() + " 次");
        }
    }

    private static void borrowAndReport(LibraryOperations library, BookCatalog catalog, BorrowRequest request) {
        try {
            BorrowRecord record = library.borrow(request);
            System.out.println("  成功: 借期" + record.getLoanDays() + "天，图书状态="
                    + catalog.getRequired(request.getBookId()).getStateName()
                    + "，记录数=" + library.getRecordCount());
        } catch (IllegalStateException ex) {
            System.out.println("  拒绝: " + ex.getMessage() + "，记录数=" + library.getRecordCount());
        }
    }

    private static void printStats(BeanAccessStats stats) {
        System.out.println("-- 容器 getBean 统计: total=" + stats.getTotalRequests()
                + " success=" + stats.getSuccessfulRequests()
                + " failed=" + stats.getFailedRequests());
    }
}
