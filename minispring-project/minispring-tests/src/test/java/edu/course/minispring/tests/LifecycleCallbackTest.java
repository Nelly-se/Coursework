package edu.course.minispring.tests;

import edu.course.minispring.Destroy;
import edu.course.minispring.Init;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T08：@Init/@Destroy 次数、逆序清理、重复 close 不重复释放、prototype 边界。 */
class LifecycleCallbackTest {

    private MiniApplicationContext context;

    @BeforeEach
    void createContext() {
        context = new MiniApplicationContext();
        LifecycleBean.events.clear();
    }

    @AfterEach
    void closeContext() {
        context.close();
    }

    @Test
    void initRunsOnceAndDestroyRunsInReverseOrderOnClose() {
        context.register("dependencyBean", DependencyBean.class, ScopeType.SINGLETON);
        context.register("consumerBean", ConsumerBean.class, ScopeType.SINGLETON);
        context.start();

        context.getBean("consumerBean");
        context.getBean("consumerBean"); // 重复获取不重复初始化

        assertEquals(List.of("dependencyBean:init", "consumerBean:init"), LifecycleBean.events);

        context.close();
        // 依赖先创建并初始化完成，销毁按成功初始化完成顺序的逆序执行。
        assertEquals(List.of("dependencyBean:init", "consumerBean:init",
                "consumerBean:destroy", "dependencyBean:destroy"), LifecycleBean.events);

        context.close(); // 重复 close 不重复释放
        assertEquals(4, LifecycleBean.events.size());
    }

    @Test
    void prototypeIsInitializedButNotDestroyedOnClose() {
        context.register("protoTask", ProtoTask.class, ScopeType.PROTOTYPE);
        context.start();

        ProtoTask first = context.getBean(ProtoTask.class);
        ProtoTask second = context.getBean(ProtoTask.class);

        assertNotSame(first, second);
        assertEquals(List.of("protoTask:init", "protoTask:init"), LifecycleBean.events);

        context.close();
        assertEquals(2, LifecycleBean.events.size()); // prototype 不由容器自动销毁
    }

    @Test
    void initFailureLeavesTargetUncachedAndNotRegisteredForDestroy() {
        context.register("brokenInit", BrokenInitBean.class, ScopeType.SINGLETON);
        context.start();

        assertThrows(IllegalStateException.class, () -> context.getBean("brokenInit"));
        // 失败对象不进入缓存：再次获取重新尝试创建，仍以失败告终。
        assertThrows(IllegalStateException.class, () -> context.getBean("brokenInit"));

        context.close();
        // 未成功初始化的目标不登记销毁。
        assertEquals(0, LifecycleBean.events.size());
    }

    @Test
    void destroyFailureContinuesReverseCleanupAndStillClosesContext() {
        // 刻意让注册顺序不同于创建顺序，验证依据初始化完成顺序销毁。
        context.register("last", CleanupLast.class, ScopeType.SINGLETON);
        context.register("bad", CleanupBad.class, ScopeType.SINGLETON);
        context.register("first", CleanupFirst.class, ScopeType.SINGLETON);
        context.start();
        context.getBean("first");
        context.getBean("bad");
        context.getBean("last");
        assertEquals(List.of("first:init", "bad:init", "last:init"), LifecycleBean.events);

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> context.close());

        assertTrue(error.getMessage().contains("CleanupBad"));
        assertTrue(error.getMessage().contains("expected destroy failure"));
        assertEquals(List.of("first:init", "bad:init", "last:init",
                "last:destroy", "bad:destroy", "first:destroy"), LifecycleBean.events);
        assertDoesNotThrow(() -> context.close());
        assertEquals(6, LifecycleBean.events.size());
        IllegalStateException closed = assertThrows(IllegalStateException.class,
                () -> context.getBean("first"));
        assertTrue(closed.getMessage().contains("CLOSED"));
        assertEquals(6, LifecycleBean.events.size());
    }

    // 以下都是测试专用类型，不是两个 demo 的业务实现。

    public abstract static class LifecycleBean {
        static final List<String> events = new ArrayList<>();
    }

    public static class DependencyBean extends LifecycleBean {
        public DependencyBean() {
        }

        @Init
        public void setUp() {
            events.add("dependencyBean:init");
        }

        @Destroy
        public void tearDown() {
            events.add("dependencyBean:destroy");
        }
    }

    public static class ConsumerBean extends LifecycleBean {
        private final DependencyBean dependency;

        public ConsumerBean(DependencyBean dependency) {
            this.dependency = dependency;
        }

        @Init
        public void setUp() {
            events.add("consumerBean:init");
        }

        @Destroy
        public void tearDown() {
            events.add("consumerBean:destroy");
        }
    }

    public static class ProtoTask extends LifecycleBean {
        public ProtoTask() {
        }

        @Init
        public void setUp() {
            events.add("protoTask:init");
        }
    }

    public static class BrokenInitBean extends LifecycleBean {
        public BrokenInitBean() {
        }

        @Init
        public void setUp() {
            throw new IllegalStateException("模拟初始化失败");
        }
    }

    public static class CleanupFirst extends LifecycleBean {
        @Init
        public void initialize() {
            events.add("first:init");
        }

        @Destroy
        public void destroy() {
            events.add("first:destroy");
        }
    }

    public static class CleanupBad extends LifecycleBean {
        @Init
        public void initialize() {
            events.add("bad:init");
        }

        @Destroy
        public void destroy() {
            events.add("bad:destroy");
            throw new IllegalStateException("expected destroy failure");
        }
    }

    public static class CleanupLast extends LifecycleBean {
        @Init
        public void initialize() {
            events.add("last:init");
        }

        @Destroy
        public void destroy() {
            events.add("last:destroy");
        }
    }
}
