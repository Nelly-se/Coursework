package edu.course.minispring.tests;

import edu.course.minispring.aop.InterceptorTrace;
import edu.course.minispring.aop.ProxyFactory;
import edu.course.minispring.tests.aop.DemoTarget;
import edu.course.minispring.tests.aop.DemoTargetImpl;
import edu.course.minispring.tests.aop.ExceptionTargetImpl;
import edu.course.minispring.tests.aop.NoInterfaceTarget;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * T09/T10/无接口异常单元测试。直接调用 ProxyFactory，不依赖容器。
 */
class AopProxyTest {

    @Test
    @DisplayName("T09: 拦截器顺序 log-enter→timer-start→target→timer-end→log-exit，目标只执行一次")
    void t09_interceptorOrderAndTargetOnce() throws Exception {
        DemoTargetImpl target = new DemoTargetImpl();
        DemoTarget proxy = (DemoTarget) ProxyFactory.wrapIfNecessary(target);

        InterceptorTrace.startCapture();
        String result = proxy.greet("Alice");
        List<String> trace = InterceptorTrace.stopCapture();

        assertEquals(1, target.getGreetCount());
        assertEquals("hello, Alice", result);
        assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"), trace);
    }

    @Test
    @DisplayName("未标注 @Monitored 的方法不走拦截器链")
    void nonMonitoredMethodNoEnhancement() throws Exception {
        DemoTargetImpl target = new DemoTargetImpl();
        DemoTarget proxy = (DemoTarget) ProxyFactory.wrapIfNecessary(target);

        InterceptorTrace.startCapture();
        proxy.doWork();
        assertTrue(InterceptorTrace.stopCapture().isEmpty());
    }

    @Test
    @DisplayName("JDK 代理能按接口取，不能按具体实现类取")
    void proxyCastableOnlyToInterface() {
        DemoTargetImpl target = new DemoTargetImpl();
        Object wrapped = ProxyFactory.wrapIfNecessary(target);
        assertInstanceOf(DemoTarget.class, wrapped);
        assertThrows(ClassCastException.class, () -> {
            @SuppressWarnings("unused")
            DemoTargetImpl impl = (DemoTargetImpl) wrapped;
        });
    }

    @Test
    @DisplayName("T10: 运行时异常原样传播，两层 finally 仍执行")
    void t10_exceptionPropagatesAndFinallyRuns() throws Exception {
        ExceptionTargetImpl target = new ExceptionTargetImpl();
        DemoTarget proxy = (DemoTarget) ProxyFactory.wrapIfNecessary(target);

        InterceptorTrace.startCapture();
        ExceptionTargetImpl.BoomException thrown = assertThrows(ExceptionTargetImpl.BoomException.class,
                () -> proxy.greet("Alice"));
        List<String> trace = InterceptorTrace.stopCapture();

        assertEquals("kaboom for Alice", thrown.getMessage());
        assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"), trace);
    }

    @Test
    @DisplayName("T10: void 方法抛异常同样保证两层 finally")
    void t10_voidMethodExceptionStillRunsFinally() throws Exception {
        ExceptionTargetImpl target = new ExceptionTargetImpl();
        DemoTarget proxy = (DemoTarget) ProxyFactory.wrapIfNecessary(target);

        InterceptorTrace.startCapture();
        assertThrows(ExceptionTargetImpl.BoomException.class, () -> proxy.doWork());
        assertEquals(List.of("log-enter", "timer-start", "timer-end", "log-exit"),
                InterceptorTrace.stopCapture());
    }

    @Test
    @DisplayName("每次代理调用使用新的 MethodInvocation，轨迹互不干扰")
    void eachInvocationIsFresh() throws Exception {
        DemoTargetImpl target = new DemoTargetImpl();
        DemoTarget proxy = (DemoTarget) ProxyFactory.wrapIfNecessary(target);

        InterceptorTrace.startCapture();
        proxy.greet("A");
        proxy.greet("B");
        List<String> trace = InterceptorTrace.stopCapture();

        assertEquals(2, target.getGreetCount());
        assertEquals(8, trace.size());
    }

    @Test
    @DisplayName("无 @Monitored → 返回原对象，不生成代理")
    void noMonitoredMethodReturnsOriginal() {
        Object obj = new Object();
        assertSame(obj, ProxyFactory.wrapIfNecessary(obj));
    }

    @Test
    @DisplayName("无接口 + @Monitored → IllegalStateException，消息含 @Monitored")
    void noInterfaceWithMonitoredThrows() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> ProxyFactory.wrapIfNecessary(new NoInterfaceTarget()));
        assertTrue(ex.getMessage().contains("@Monitored"));
    }
}
