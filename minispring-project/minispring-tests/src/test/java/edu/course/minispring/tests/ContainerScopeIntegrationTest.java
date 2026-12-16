package edu.course.minispring.tests;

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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T01—T03：通过真实 Context 验证最终对象身份、构造及每个目标的初始化。 */
class ContainerScopeIntegrationTest {

    @BeforeEach
    void resetCounters() {
        TrackedBean.constructorCalls = 0;
        TrackedBean.totalInitCalls = 0;
        TrackedBean.destroyCalls = 0;
        PrototypeBean.constructorCalls = 0;
        PrototypeBean.destroyCalls = 0;
    }

    @Test
    void singletonNameAndInterfaceRequestsReuseOneInitializedProxyT01T02() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("tracked", TrackedBean.class, ScopeType.SINGLETON);
            context.start();
            assertEquals(0, TrackedBean.constructorCalls);
            assertEquals(0, TrackedBean.totalInitCalls);

            TrackedOperations first = (TrackedOperations) context.getBean("tracked");
            TrackedOperations second = context.getBean(TrackedOperations.class);

            assertTrue(Proxy.isProxyClass(first.getClass()));
            assertSame(first, second);
            assertEquals(1, TrackedBean.constructorCalls);
            assertEquals(1, TrackedBean.totalInitCalls);
            assertEquals(1, first.getInitCalls());

            InterceptorTrace.startCapture();
            List<String> trace;
            try {
                assertEquals(1, first.execute());
            } finally {
                trace = InterceptorTrace.stopCapture();
            }
            assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"), trace);
        }
        // 销毁的是已经初始化的原始目标，不要求代理实现生命周期方法。
        assertEquals(1, TrackedBean.destroyCalls);
    }

    @Test
    void prototypeCreatesAndInitializesEachTargetButDoesNotDestroyItT03() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("prototype", PrototypeBean.class, ScopeType.PROTOTYPE);
            context.start();
            assertEquals(0, PrototypeBean.constructorCalls);

            PrototypeBean first = (PrototypeBean) context.getBean("prototype");
            PrototypeBean second = context.getBean(PrototypeBean.class);

            assertNotSame(first, second);
            assertEquals(2, PrototypeBean.constructorCalls);
            assertEquals(1, first.initCalls);
            assertEquals(1, second.initCalls);
        }
        assertEquals(0, PrototypeBean.destroyCalls);
    }

    @Test
    void enhancedPrototypeReturnsDifferentProxiesForDifferentInitializedTargetsT03() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("tracked", TrackedBean.class, ScopeType.PROTOTYPE);
            context.start();

            TrackedOperations first = context.getBean(TrackedOperations.class);
            TrackedOperations second = (TrackedOperations) context.getBean("tracked");

            assertTrue(Proxy.isProxyClass(first.getClass()));
            assertTrue(Proxy.isProxyClass(second.getClass()));
            assertNotSame(first, second);
            assertEquals(2, TrackedBean.constructorCalls);
            assertEquals(2, TrackedBean.totalInitCalls);
            assertEquals(1, first.getInitCalls());
            assertEquals(1, second.getInitCalls());
            assertEquals(1, first.execute());
            assertEquals(1, second.execute(), "两个代理应各自持有目标，而不是共享业务调用次数");
        }
        assertEquals(0, TrackedBean.destroyCalls);
    }

    @Test
    void singletonKeepsThePrototypeInjectedAtItsCreation() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("prototype", PrototypeBean.class, ScopeType.PROTOTYPE);
            context.register("holder", SingletonHolder.class, ScopeType.SINGLETON);
            context.start();

            SingletonHolder first = context.getBean(SingletonHolder.class);
            PrototypeBean injected = first.dependency;
            PrototypeBean separate = context.getBean(PrototypeBean.class);
            SingletonHolder second = (SingletonHolder) context.getBean("holder");

            assertSame(first, second);
            assertSame(injected, second.dependency);
            assertNotSame(injected, separate);
            assertEquals(2, PrototypeBean.constructorCalls);
            assertEquals(1, injected.initCalls);
            assertEquals(1, separate.initCalls);
        }
        assertEquals(0, PrototypeBean.destroyCalls);
    }

    @Test
    void separateContextsDoNotShareSingletonTargetsOrProxies() {
        try (MiniApplicationContext firstContext = new MiniApplicationContext();
             MiniApplicationContext secondContext = new MiniApplicationContext()) {
            firstContext.register("tracked", TrackedBean.class, ScopeType.SINGLETON);
            secondContext.register("tracked", TrackedBean.class, ScopeType.SINGLETON);
            firstContext.start();
            secondContext.start();

            TrackedOperations first = firstContext.getBean(TrackedOperations.class);
            TrackedOperations second = secondContext.getBean(TrackedOperations.class);

            assertNotSame(first, second);
            assertSame(first, firstContext.getBean("tracked"));
            assertSame(second, secondContext.getBean("tracked"));
            assertEquals(2, TrackedBean.constructorCalls);
            assertEquals(2, TrackedBean.totalInitCalls);
        }
        assertEquals(2, TrackedBean.destroyCalls);
    }

    public interface TrackedOperations {
        int execute();

        int getInitCalls();
    }

    public static class TrackedBean implements TrackedOperations {
        private static int constructorCalls;
        private static int totalInitCalls;
        private static int destroyCalls;
        private int initCalls;
        private int executions;

        public TrackedBean() {
            constructorCalls++;
        }

        @Init
        public void initialize() {
            initCalls++;
            totalInitCalls++;
        }

        @Override
        @Monitored
        public int execute() {
            InterceptorTrace.record("target");
            return ++executions;
        }

        @Override
        public int getInitCalls() {
            return initCalls;
        }

        @Destroy
        public void destroy() {
            destroyCalls++;
        }
    }

    public static class PrototypeBean {
        private static int constructorCalls;
        private static int destroyCalls;
        private int initCalls;

        public PrototypeBean() {
            constructorCalls++;
        }

        @Init
        public void initialize() {
            initCalls++;
        }

        @Destroy
        public void destroy() {
            destroyCalls++;
        }
    }

    public static class SingletonHolder {
        private final PrototypeBean dependency;

        public SingletonHolder(PrototypeBean dependency) {
            this.dependency = dependency;
        }
    }
}
