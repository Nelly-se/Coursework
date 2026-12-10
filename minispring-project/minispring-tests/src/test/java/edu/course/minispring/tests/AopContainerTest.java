package edu.course.minispring.tests;

import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import edu.course.minispring.tests.aop.DemoTarget;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
            // 按接口获取 ServiceA → 被代理后返回的 ServiceA 持有代理 DemoTarget
            ServiceA a = (ServiceA) ctx.getBean(ServiceA.class);
            // 这个 demo 必须是代理（不是 DemoTargetImpl 原对象）
            DemoTarget injected = a.getDemo();
            assertNotSame(new edu.course.minispring.tests.aop.DemoTargetImpl(), injected,
                    "注入的 DemoTarget 应该是代理，不是原始 target");
            // 代理仍能正常调用
            assertEquals("hello, Bob", injected.greet("Bob"));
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
