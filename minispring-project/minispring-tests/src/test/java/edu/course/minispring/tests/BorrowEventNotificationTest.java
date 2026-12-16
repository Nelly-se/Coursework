package edu.course.minispring.tests;

import edu.course.demo.library.AuditListener;
import edu.course.demo.library.Book;
import edu.course.demo.library.BookCatalog;
import edu.course.demo.library.BorrowEventListener;
import edu.course.demo.library.BorrowRequest;
import edu.course.demo.library.BorrowSucceededEvent;
import edu.course.demo.library.LibraryAssembly;
import edu.course.demo.library.LibraryOperations;
import edu.course.demo.library.MockEmailNoticeSender;
import edu.course.demo.library.NoticeChannel;
import edu.course.demo.library.NoticeListener;
import edu.course.demo.library.PatronType;
import edu.course.demo.library.SyncBorrowEventPublisher;
import edu.course.minispring.MiniApplicationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** T16：借阅成功事件触发通知与审计各一次；失败不触发（成员5，邮件配置）。 */
class BorrowEventNotificationTest {

    private MiniApplicationContext ctx;
    private BookCatalog catalog;
    private LibraryOperations library;
    private NoticeListener noticeListener;
    private AuditListener auditListener;
    private MockEmailNoticeSender email;

    @BeforeEach
    void setUp() {
        ctx = LibraryAssembly.createContext(NoticeChannel.EMAIL);
        catalog = ctx.getBean(BookCatalog.class);
        library = ctx.getBean(LibraryOperations.class);
        noticeListener = ctx.getBean(NoticeListener.class);
        auditListener = ctx.getBean(AuditListener.class);
        email = ctx.getBean(MockEmailNoticeSender.class);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    @DisplayName("T16/L01: 学生借阅成功一次，通知与审计监听器各收到一次，邮件收件人与内容正确")
    void t16_successNotifiesEachListenerOnce() {
        catalog.add(Book.available("B-1"));

        library.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-1"));

        assertEquals(1, noticeListener.getReceivedCount());
        assertEquals(1, auditListener.getReceivedCount());
        assertEquals(List.of("stu-01"), email.getRecipients());
        assertEquals(List.of("借阅成功:B-1，借期14天"), email.getMessages());
        assertEquals(List.of("BORROW borrower=stu-01 book=B-1 type=STUDENT days=14"),
                auditListener.getEntries());
    }

    @Test
    @DisplayName("T16/L02: 教师借阅成功，通知内容带30天借期，审计记录身份为 TEACHER")
    void t16_teacherSuccessCarriesLoanDays() {
        catalog.add(Book.available("B-2"));

        library.borrow(new BorrowRequest("tea-01", PatronType.TEACHER, "B-2"));

        assertEquals(List.of("借阅成功:B-2，借期30天"), email.getMessages());
        assertEquals(List.of("BORROW borrower=tea-01 book=B-2 type=TEACHER days=30"),
                auditListener.getEntries());
    }

    @Test
    @DisplayName("T16/L03: 再借 BORROWED 图书被拒绝，不产生成功事件")
    void t16_rejectedBorrowedBookPublishesNothing() {
        catalog.add(Book.available("B-3"));
        library.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-3"));

        assertThrows(IllegalStateException.class,
                () -> library.borrow(new BorrowRequest("stu-02", PatronType.STUDENT, "B-3")));

        assertEquals(1, noticeListener.getReceivedCount());
        assertEquals(1, auditListener.getReceivedCount());
        assertEquals(1, email.getSendCount());
    }

    @Test
    @DisplayName("T16/L04: 借 MAINTENANCE 图书被拒绝，两个监听器均未触发")
    void t16_rejectedMaintenanceBookPublishesNothing() {
        catalog.add(Book.maintenance("B-4"));

        assertThrows(IllegalStateException.class,
                () -> library.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-4")));

        assertEquals(0, noticeListener.getReceivedCount());
        assertEquals(0, auditListener.getReceivedCount());
        assertEquals(0, email.getSendCount());
    }

    @Test
    @DisplayName("T16/L05: 归还后再次借阅成功，每次成功借阅各触发一次")
    void t16_eachSuccessfulBorrowPublishesOnce() {
        catalog.add(Book.available("B-5"));
        library.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-5"));
        library.returnBook("B-5");
        library.borrow(new BorrowRequest("tea-01", PatronType.TEACHER, "B-5"));

        assertEquals(2, noticeListener.getReceivedCount());
        assertEquals(2, auditListener.getReceivedCount());
        assertEquals(List.of("stu-01", "tea-01"), email.getRecipients());
    }

    @Test
    @DisplayName("T16: 容器中的发布器恰好登记通知与审计两个监听器")
    void t16_assemblyRegistersTwoListeners() {
        SyncBorrowEventPublisher publisher = ctx.getBean(SyncBorrowEventPublisher.class);
        assertEquals(2, publisher.getListenerCount());
    }

    @Test
    @DisplayName("T16: 同步发布按登记顺序通知监听器，publish 返回前全部处理完毕")
    void t16_publisherDispatchesSynchronouslyInOrder() {
        SyncBorrowEventPublisher publisher = new SyncBorrowEventPublisher();
        List<String> calls = new ArrayList<>();
        publisher.addListener(event -> calls.add("first:" + event.getBookId()));
        publisher.addListener(event -> calls.add("second:" + event.getBookId()));

        publisher.publish(new BorrowSucceededEvent("stu-01", "B-9", 14, PatronType.STUDENT));

        assertEquals(List.of("first:B-9", "second:B-9"), calls);
    }

    @Test
    @DisplayName("T16: 发布器拒绝 null 监听器、重复登记与 null 事件")
    void t16_publisherRejectsInvalidInput() {
        SyncBorrowEventPublisher publisher = new SyncBorrowEventPublisher();
        BorrowEventListener listener = event -> { };
        publisher.addListener(listener);

        assertThrows(IllegalArgumentException.class, () -> publisher.addListener(null));
        assertThrows(IllegalStateException.class, () -> publisher.addListener(listener));
        assertThrows(IllegalArgumentException.class, () -> publisher.publish(null));
        assertEquals(1, publisher.getListenerCount());
    }
}
