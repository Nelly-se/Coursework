package edu.course.minispring.tests;

import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.Qualifier;
import edu.course.minispring.ScopeType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T04—T06：构造器依赖解析、歧义报告与 Qualifier 选择；含缺失依赖的明确失败。 */
class ConstructorInjectionTest {

    private MiniApplicationContext context;

    @BeforeEach
    void createContext() {
        context = new MiniApplicationContext();
    }

    @AfterEach
    void closeContext() {
        context.close();
    }

    @Test
    void constructorDependencyIsResolvedAndSingletonDependencyIsReusedT04() {
        MessageStore.constructorCalls = 0;
        context.register("messageStore", MessageStore.class, ScopeType.SINGLETON);
        context.register("libraryService", LibraryService.class, ScopeType.SINGLETON);
        context.start();

        LibraryService first = context.getBean(LibraryService.class);
        LibraryService second = context.getBean(LibraryService.class);
        MessageStore storeByName = (MessageStore) context.getBean("messageStore");

        assertSame(first, second);
        assertSame(first.getStore(), second.getStore());
        assertSame(first.getStore(), storeByName);
        assertEquals(1, MessageStore.constructorCalls);
    }

    @Test
    void ambiguousTypeCandidatesRequireQualifierT05() {
        context.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);
        context.register("campusNotice", CampusNotice.class, ScopeType.SINGLETON);
        context.start();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> context.getBean(NoticeSender.class));

        assertTrue(error.getMessage().contains("多个候选"));
        assertTrue(error.getMessage().contains("@Qualifier"));
    }

    @Test
    void qualifierSelectsExactRegisteredBeanT06() {
        context.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);
        context.register("campusNotice", CampusNotice.class, ScopeType.SINGLETON);
        context.register("venueService", QualifiedVenueService.class, ScopeType.SINGLETON);
        context.start();

        QualifiedVenueService service = context.getBean(QualifiedVenueService.class);

        assertTrue(service.getNotice() instanceof EmailNotice);
        assertSame(context.getBean("emailNotice"), service.getNotice());
    }

    @Test
    void unknownQualifierNameFailsClearlyT06() {
        context.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);
        context.register("wrongNameService", WrongNameService.class, ScopeType.SINGLETON);
        context.start();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> context.getBean(WrongNameService.class));

        assertTrue(error.getMessage().contains("noSuchNotice"));
    }

    @Test
    void incompatibleQualifierTypeFailsClearlyT06() {
        context.register("messageStore", MessageStore.class, ScopeType.SINGLETON);
        context.register("wrongTypeService", WrongTypeService.class, ScopeType.SINGLETON);
        context.start();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> context.getBean(WrongTypeService.class));

        assertTrue(error.getMessage().contains("类型不兼容"));
    }

    @Test
    void missingDependencyFailsAndFailedBeanIsNotCached() {
        context.register("orphanService", OrphanService.class, ScopeType.SINGLETON);
        context.start();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> context.getBean(OrphanService.class));

        assertTrue(error.getMessage().contains("未找到"));
        // 失败对象不进入缓存：再次获取重新尝试创建，仍然明确失败而不是返回半成品。
        assertThrows(IllegalStateException.class, () -> context.getBean(OrphanService.class));
    }

    // 以下都是测试专用类型，不是两个 demo 的业务实现。

    public interface NoticeSender {
    }

    public static class MessageStore {
        private static int constructorCalls;

        public MessageStore() {
            constructorCalls++;
        }
    }

    public static class LibraryService {
        private final MessageStore store;

        public LibraryService(MessageStore store) {
            this.store = store;
        }

        public MessageStore getStore() {
            return store;
        }
    }

    public static class EmailNotice implements NoticeSender {
    }

    public static class CampusNotice implements NoticeSender {
    }

    public static class QualifiedVenueService {
        private final NoticeSender notice;

        public QualifiedVenueService(@Qualifier("emailNotice") NoticeSender notice) {
            this.notice = notice;
        }

        public NoticeSender getNotice() {
            return notice;
        }
    }

    public static class WrongNameService {
        public WrongNameService(@Qualifier("noSuchNotice") NoticeSender notice) {
        }
    }

    public static class WrongTypeService {
        public WrongTypeService(@Qualifier("messageStore") NoticeSender notice) {
        }
    }

    public static class OrphanService {
        public OrphanService(UnregisteredDependency dependency) {
        }
    }

    public static class UnregisteredDependency {
    }
}
