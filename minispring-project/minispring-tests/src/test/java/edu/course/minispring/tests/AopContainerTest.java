package edu.course.minispring.tests;

import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.aop.InterceptorTrace;
import edu.course.minispring.tests.aop.DemoTarget;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * T11：代理经接口注入仍生效 + 代理缓存一致性 + 按实现类获取明确失败。
 * 用真实 MiniApplicationContext 装配 A→B 依赖，其中 B 被代理。
 */
class AopContainerTest {

    /** A 依赖 B 的接口，B 实际被代理。 */
    public static class ServiceA {
        private final DemoTarget demo;
        public ServiceA(DemoTarget demo) { this.demo = demo; }
        public DemoTarget getDemo() { return demo; }
    }

    @Test
    @DisplayName("T11: 经接口注入的 Bean 是代理，增强仍生效")
    void t11_proxyInjectedViaInterface() {
        MiniApplicationContext ctx = new MiniApplicationContext();
        ctx.register("demoTarget", edu.course.minispring.tests.aop.DemoTargetImpl.class, ScopeType.SINGLETON);
        ctx.register("serviceA", ServiceA.class, ScopeType.SINGLETON);
        ctx.start();

        try {
            // ServiceA 本身不增强，但它通过构造器注入的 DemoTarget 应是最终代理。
            ServiceA a = ctx.getBean(ServiceA.class);
            DemoTarget injected = a.getDemo();
            assertTrue(Proxy.isProxyClass(injected.getClass()), "注入的对象必须确实是 JDK 代理");
            assertSame(ctx.getBean(DemoTarget.class), injected,
                    "构造器注入与外部获取应复用同一最终单例代理");

            InterceptorTrace.startCapture();
            List<String> trace;
            try {
                assertEquals("hello, Bob", injected.greet("Bob"));
            } finally {
                trace = InterceptorTrace.stopCapture();
            }
            assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"), trace);
        } finally {
            ctx.close();
        }
    }

    @Test
    @DisplayName("T11: 单例缓存保存的是代理 exposedObject，两次 getBean 返回同一代理")
    void t11_proxyCachedConsistently() {
        MiniApplicationContext ctx = new MiniApplicationContext();
        ctx.register("demoTarget", edu.course.minispring.tests.aop.DemoTargetImpl.class, ScopeType.SINGLETON);
        ctx.start();

        try {
            Object first = ctx.getBean("demoTarget");
            Object second = ctx.getBean("demoTarget");

            assertInstanceOf(DemoTarget.class, first);
            assertTrue(Proxy.isProxyClass(first.getClass()));
            assertSame(first, second, "singleton 缓存应返回同一代理实例");
        } finally {
            ctx.close();
        }
    }

    @Test
    @DisplayName("按接口获取代理成功，按实现类获取明确失败")
    void proxyAccessibleOnlyViaInterface() {
        MiniApplicationContext ctx = new MiniApplicationContext();
        ctx.register("demoTarget", edu.course.minispring.tests.aop.DemoTargetImpl.class, ScopeType.SINGLETON);
        ctx.start();

        try {
            // 按接口类型获取 → 成功返回代理
            DemoTarget asInterface = ctx.getBean(DemoTarget.class);
            assertNotNull(asInterface);

            // 按实现类获取 → ClassCastException（代理只实现业务接口，不是 DemoTargetImpl）
            assertThrows(ClassCastException.class,
                    () -> ctx.getBean(edu.course.minispring.tests.aop.DemoTargetImpl.class),
                    "JDK 代理不能转换为具体实现类，容器应明确失败");
        } finally {
            ctx.close();
        }
    }
}
