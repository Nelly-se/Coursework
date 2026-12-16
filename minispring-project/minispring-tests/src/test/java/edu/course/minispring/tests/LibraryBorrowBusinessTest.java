package edu.course.minispring.tests;

import edu.course.demo.library.Book;
import edu.course.demo.library.BookCatalog;
import edu.course.demo.library.BorrowPolicyRouter;
import edu.course.demo.library.BorrowRecord;
import edu.course.demo.library.BorrowRecordStore;
import edu.course.demo.library.BorrowRequest;
import edu.course.demo.library.BorrowSucceededEvent;
import edu.course.demo.library.DefaultBorrowWorkflow;
import edu.course.demo.library.LibraryOperations;
import edu.course.demo.library.LibraryService;
import edu.course.demo.library.PatronType;
import edu.course.demo.library.RecordingBorrowEventPublisher;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** T15：图书借阅业务规则（成员4）。 */
class LibraryBorrowBusinessTest {

    @Test
    @DisplayName("T15/L01: 学生借 AVAILABLE 图书，借期14天，状态与记录正确，发布一次成功事件")
    void t15_studentBorrowAvailableBook() {
        Fixture fx = Fixture.create();
        fx.catalog.add(Book.available("B-S1"));

        BorrowRecord record = fx.operations.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-S1"));

        assertEquals("stu-01", record.getBorrowerId());
        assertEquals("B-S1", record.getBookId());
        assertEquals(14, record.getLoanDays());
        assertEquals(PatronType.STUDENT, record.getPatronType());
        assertEquals("BORROWED", fx.catalog.getRequired("B-S1").getStateName());
        assertEquals(1, fx.operations.getRecordCount());
        assertEquals(1, fx.publisher.getPublishCount());
        BorrowSucceededEvent event = fx.publisher.getLastEvent();
        assertEquals("stu-01", event.getBorrowerId());
        assertEquals(14, event.getLoanDays());
        fx.close();
    }

    @Test
    @DisplayName("T15/L02: 教师借 AVAILABLE 图书，借期30天")
    void t15_teacherBorrowAvailableBook() {
        Fixture fx = Fixture.create();
        fx.catalog.add(Book.available("B-T1"));

        BorrowRecord record = fx.operations.borrow(new BorrowRequest("tea-01", PatronType.TEACHER, "B-T1"));

        assertEquals(30, record.getLoanDays());
        assertEquals("BORROWED", fx.catalog.getRequired("B-T1").getStateName());
        assertEquals(1, fx.operations.getRecordCount());
        assertEquals(1, fx.publisher.getPublishCount());
        assertEquals(30, fx.publisher.getLastEvent().getLoanDays());
        fx.close();
    }

    @Test
    @DisplayName("T15/L03: 再借 BORROWED 图书被拒绝，状态、记录、事件均不变")
    void t15_rejectBorrowWhenAlreadyBorrowed() {
        Fixture fx = Fixture.create();
        fx.catalog.add(Book.available("B-1"));
        fx.operations.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-1"));
        int records = fx.operations.getRecordCount();
        int events = fx.publisher.getPublishCount();

        assertThrows(IllegalStateException.class,
                () -> fx.operations.borrow(new BorrowRequest("stu-02", PatronType.STUDENT, "B-1")));

        assertEquals("BORROWED", fx.catalog.getRequired("B-1").getStateName());
        assertEquals(records, fx.operations.getRecordCount());
        assertEquals(events, fx.publisher.getPublishCount());
        fx.close();
    }

    @Test
    @DisplayName("T15/L04: 借 MAINTENANCE 图书被拒绝，状态、记录、事件均不变")
    void t15_rejectBorrowWhenMaintenance() {
        Fixture fx = Fixture.create();
        fx.catalog.add(Book.maintenance("B-M1"));

        assertThrows(IllegalStateException.class,
                () -> fx.operations.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-M1")));

        assertEquals("MAINTENANCE", fx.catalog.getRequired("B-M1").getStateName());
        assertEquals(0, fx.operations.getRecordCount());
        assertEquals(0, fx.publisher.getPublishCount());
        fx.close();
    }

    @Test
    @DisplayName("T15/L05: BORROWED 归还后恢复 AVAILABLE，并可再次借阅")
    void t15_returnBorrowedThenBorrowAgain() {
        Fixture fx = Fixture.create();
        fx.catalog.add(Book.available("B-R1"));
        fx.operations.borrow(new BorrowRequest("stu-01", PatronType.STUDENT, "B-R1"));
        assertEquals(1, fx.publisher.getPublishCount());

        fx.operations.returnBook("B-R1");
        assertEquals("AVAILABLE", fx.catalog.getRequired("B-R1").getStateName());

        assertThrows(IllegalStateException.class, () -> fx.operations.returnBook("B-R1"));
        assertEquals("AVAILABLE", fx.catalog.getRequired("B-R1").getStateName());

        BorrowRecord second = fx.operations.borrow(new BorrowRequest("tea-01", PatronType.TEACHER, "B-R1"));
        assertEquals("BORROWED", fx.catalog.getRequired("B-R1").getStateName());
        assertEquals(2, fx.operations.getRecordCount());
        assertEquals(2, fx.publisher.getPublishCount());
        assertEquals(30, second.getLoanDays());
        fx.close();
    }

    @Test
    @DisplayName("T15/B05: AVAILABLE 和 MAINTENANCE 归还均拒绝，状态、记录和事件不变")
    void t15_returnNonBorrowedBooksIsRejectedWithoutSideEffects() {
        Fixture fx = Fixture.create();
        try {
            fx.catalog.add(Book.available("B-AVAILABLE"));
            fx.catalog.add(Book.maintenance("B-MAINTENANCE"));

            assertThrows(IllegalStateException.class, () -> fx.operations.returnBook("B-AVAILABLE"));
            assertEquals("AVAILABLE", fx.catalog.getRequired("B-AVAILABLE").getStateName());
            assertEquals(0, fx.operations.getRecordCount());
            assertEquals(0, fx.publisher.getPublishCount());

            assertThrows(IllegalStateException.class, () -> fx.operations.returnBook("B-MAINTENANCE"));
            assertEquals("MAINTENANCE", fx.catalog.getRequired("B-MAINTENANCE").getStateName());
            assertEquals(0, fx.operations.getRecordCount());
            assertEquals(0, fx.publisher.getPublishCount());
        } finally {
            fx.close();
        }
    }

    @Test
    @DisplayName("T15: 通过真实容器按 LibraryOperations 接口获取并调用被监控的借阅方法")
    void t15_borrowThroughContainerInterface() {
        Fixture fx = Fixture.create();
        fx.catalog.add(Book.available("B-C1"));

        LibraryOperations ops = fx.ctx.getBean(LibraryOperations.class);
        BorrowRecord record = ops.borrow(new BorrowRequest("stu-09", PatronType.STUDENT, "B-C1"));
        assertEquals(14, record.getLoanDays());
        assertEquals(1, ops.getRecordCount());
        assertEquals(1, fx.publisher.getPublishCount());

        assertThrows(ClassCastException.class, () -> fx.ctx.getBean(LibraryService.class));
        fx.close();
    }

    @Test
    @DisplayName("T15: 策略按请求身份每次重新选择，学生14天、教师30天")
    void t15_policySelectedPerRequest() {
        Fixture fx = Fixture.create();
        fx.catalog.add(Book.available("B-P1"));
        fx.catalog.add(Book.available("B-P2"));

        fx.operations.borrow(new BorrowRequest("s1", PatronType.STUDENT, "B-P1"));
        fx.operations.borrow(new BorrowRequest("t1", PatronType.TEACHER, "B-P2"));

        List<BorrowRecord> records = fx.recordStore.snapshot();
        assertEquals(14, records.get(0).getLoanDays());
        assertEquals(30, records.get(1).getLoanDays());
        fx.close();
    }

    private static final class Fixture {
        final MiniApplicationContext ctx;
        final BookCatalog catalog;
        final BorrowRecordStore recordStore;
        final RecordingBorrowEventPublisher publisher;
        final LibraryOperations operations;

        private Fixture(MiniApplicationContext ctx, BookCatalog catalog, BorrowRecordStore recordStore,
                        RecordingBorrowEventPublisher publisher, LibraryOperations operations) {
            this.ctx = ctx;
            this.catalog = catalog;
            this.recordStore = recordStore;
            this.publisher = publisher;
            this.operations = operations;
        }

        static Fixture create() {
            MiniApplicationContext ctx = new MiniApplicationContext();
            ctx.register("bookCatalog", BookCatalog.class, ScopeType.SINGLETON);
            ctx.register("borrowRecordStore", BorrowRecordStore.class, ScopeType.SINGLETON);
            ctx.register("borrowPolicyRouter", BorrowPolicyRouter.class, ScopeType.SINGLETON);
            ctx.register("borrowEventPublisher", RecordingBorrowEventPublisher.class, ScopeType.SINGLETON);
            ctx.register("borrowWorkflow", DefaultBorrowWorkflow.class, ScopeType.SINGLETON);
            ctx.register("libraryService", LibraryService.class, ScopeType.SINGLETON);
            ctx.start();
            return new Fixture(
                    ctx,
                    ctx.getBean(BookCatalog.class),
                    ctx.getBean(BorrowRecordStore.class),
                    (RecordingBorrowEventPublisher) ctx.getBean("borrowEventPublisher"),
                    ctx.getBean(LibraryOperations.class));
        }

        void close() { ctx.close(); }
    }
}
