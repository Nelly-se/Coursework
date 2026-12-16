package edu.course.minispring.tests;

import edu.course.minispring.BeanAccessStats;
import edu.course.minispring.Destroy;
import edu.course.minispring.Init;
import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.Monitored;
import edu.course.minispring.ScopeType;
import edu.course.minispring.aop.InterceptorTrace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T12、T13：真实 Context、创建/注入、作用域和代理参与的访问统计测试。 */
class ContainerMetricsIntegrationTest {

    @BeforeEach
    void resetCounters() {
        Leaf.constructorCalls = 0;
        Middle.constructorCalls = 0;
        MonitoredService.constructorCalls = 0;
        MonitoredService.initCalls = 0;
        FailingInitBean.constructorCalls = 0;
        FailingInitBean.destroyCalls = 0;
    }

    @Test
    void registerStartCloseAndReadingSnapshotsDoNotCountAsRequests() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            registerService(context, ScopeType.SINGLETON);
            assertStats(context, 0, 0, 0);
            context.start();
            assertStats(context, 0, 0, 0);
            context.close();
            context.close();
            assertStats(context, 0, 0, 0);
        }
        assertEquals(0, MonitoredService.constructorCalls);
    }

    @Test
    void twoSuccessesAndOneFailureThroughBothEntriesHaveExactCountsT12() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            registerService(context, ScopeType.SINGLETON);
            context.start();
            BeanAccessStats before = context.getBeanAccessStats();

            Object byName = context.getBean("service");
            assertStats(context, 1, 1, 0);
            ServiceOperations byType = context.getBean(ServiceOperations.class);
            assertStats(context, 2, 2, 0);
            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> context.getBean("missing"));

            assertTrue(error.getMessage().contains("missing"));
            assertSame(byName, byType);
            assertTrue(Proxy.isProxyClass(byType.getClass()));
            assertStats(context, 3, 2, 1);
            assertEquals(0, before.getTotalRequests(), "旧快照不会随着新请求变化");
            assertEquals(0, before.getSuccessfulRequests());
            assertEquals(0, before.getFailedRequests());
            assertEquals(1, MonitoredService.constructorCalls);
            assertEquals(1, Middle.constructorCalls);
            assertEquals(1, Leaf.constructorCalls);
        }
    }

    @Test
    void firstTypeRequestCountsOnceDespiteRecursiveDependenciesT13() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            registerService(context, ScopeType.SINGLETON);
            context.start();

            ServiceOperations service = context.getBean(ServiceOperations.class);

            assertEquals(1, Leaf.constructorCalls);
            assertEquals(1, Middle.constructorCalls);
            assertEquals(1, MonitoredService.constructorCalls);
            assertEquals(1, MonitoredService.initCalls);
            assertStats(context, 1, 1, 0);
            assertEquals(1, service.execute());
            assertStats(context, 1, 1, 0);
        }
    }

    @Test
    void businessCallsAndBusinessFailuresDoNotCountAsBeanRequests() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            registerService(context, ScopeType.SINGLETON);
            context.start();
            ServiceOperations service = context.getBean(ServiceOperations.class);

            InterceptorTrace.startCapture();
            List<String> trace;
            try {
                assertEquals(1, service.execute());
            } finally {
                trace = InterceptorTrace.stopCapture();
            }
            assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"), trace);
            IllegalStateException error = assertThrows(IllegalStateException.class, () -> service.fail());
            assertSame(MonitoredService.BUSINESS_FAILURE, error);
            assertStats(context, 1, 1, 0);
        }
    }

    @Test
    void missingNameAndMissingTypeAreBothCountedAsFailures() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.start();

            IllegalStateException named = assertThrows(IllegalStateException.class,
                    () -> context.getBean("missing"));
            assertTrue(named.getMessage().contains("missing"));
            assertStats(context, 1, 0, 1);
            IllegalStateException typed = assertThrows(IllegalStateException.class,
                    () -> context.getBean(MissingOperations.class));
            assertTrue(typed.getMessage().contains(MissingOperations.class.getName()));
            assertStats(context, 2, 0, 2);
        }
    }

    @Test
    void implementationTypeFailureDoesNotDiscardTheCachedProxy() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            registerService(context, ScopeType.SINGLETON);
            context.start();
            ServiceOperations first = context.getBean(ServiceOperations.class);

            assertThrows(ClassCastException.class, () -> context.getBean(MonitoredService.class));
            assertStats(context, 2, 1, 1);
            assertSame(first, context.getBean("service"));
            assertStats(context, 3, 2, 1);
            assertEquals(1, MonitoredService.constructorCalls);
            assertEquals(1, MonitoredService.initCalls);
        }
    }

    @Test
    void prototypeRequestsKeepScopeAndProxySemanticsT13() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            registerService(context, ScopeType.PROTOTYPE);
            context.start();

            ServiceOperations first = context.getBean(ServiceOperations.class);
            ServiceOperations second = (ServiceOperations) context.getBean("service");

            assertNotSame(first, second);
            assertTrue(Proxy.isProxyClass(first.getClass()));
            assertTrue(Proxy.isProxyClass(second.getClass()));
            assertEquals(2, MonitoredService.constructorCalls);
            assertEquals(2, MonitoredService.initCalls);
            assertEquals(1, Middle.constructorCalls);
            assertEquals(1, Leaf.constructorCalls);
            assertStats(context, 2, 2, 0);
            assertEquals(1, first.execute());
            assertEquals(1, second.execute(), "prototype 目标的业务计数也应相互独立");
            assertStats(context, 2, 2, 0);
        }
    }

    @Test
    void initializationFailureIsCountedAndFailedTargetCanBeRetried() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("broken", FailingInitBean.class, ScopeType.SINGLETON);
            context.start();

            IllegalStateException first = assertThrows(IllegalStateException.class,
                    () -> context.getBean("broken"));
            assertSame(FailingInitBean.FAILURE, first.getCause());
            assertStats(context, 1, 0, 1);
            IllegalStateException second = assertThrows(IllegalStateException.class,
                    () -> context.getBean(FailingInitBean.class));
            assertSame(FailingInitBean.FAILURE, second.getCause());
            assertEquals(2, FailingInitBean.constructorCalls);
            assertStats(context, 2, 0, 2);
        }
        assertEquals(0, FailingInitBean.destroyCalls);
    }

    private void registerService(MiniApplicationContext context, ScopeType serviceScope) {
        context.register("leaf", Leaf.class, ScopeType.SINGLETON);
        context.register("middle", Middle.class, ScopeType.SINGLETON);
        context.register("service", MonitoredService.class, serviceScope);
    }

    private void assertStats(MiniApplicationContext context, long total, long successful, long failed) {
        BeanAccessStats stats = context.getBeanAccessStats();
        assertEquals(total, stats.getTotalRequests());
        assertEquals(successful, stats.getSuccessfulRequests());
        assertEquals(failed, stats.getFailedRequests());
        assertEquals(stats.getTotalRequests(), stats.getSuccessfulRequests() + stats.getFailedRequests());
    }

    public interface ServiceOperations {
        int execute();

        void fail();
    }

    public interface MissingOperations {
    }

    public static class Leaf {
        private static int constructorCalls;

        public Leaf() {
            constructorCalls++;
        }
    }

    public static class Middle {
        private static int constructorCalls;
        private final Leaf leaf;

        public Middle(Leaf leaf) {
            this.leaf = leaf;
            constructorCalls++;
        }
    }

    public static class MonitoredService implements ServiceOperations {
        private static final IllegalStateException BUSINESS_FAILURE = new IllegalStateException("business failure");
        private static int constructorCalls;
        private static int initCalls;
        private final Middle middle;
        private int executions;

        public MonitoredService(Middle middle) {
            this.middle = middle;
            constructorCalls++;
        }

        @Init
        public void initialize() {
            initCalls++;
        }

        @Override
        @Monitored
        public int execute() {
            if (middle.leaf == null) {
                throw new IllegalStateException("dependency missing");
            }
            InterceptorTrace.record("target");
            return ++executions;
        }

        @Override
        @Monitored
        public void fail() {
            throw BUSINESS_FAILURE;
        }
    }

    public static class FailingInitBean {
        private static final IllegalStateException FAILURE = new IllegalStateException("initialization failure");
        private static int constructorCalls;
        private static int destroyCalls;

        public FailingInitBean() {
            constructorCalls++;
        }

        @Init
        public void initialize() {
            throw FAILURE;
        }

        @Destroy
        public void destroy() {
            destroyCalls++;
        }
    }
}
