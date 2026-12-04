package edu.course.minispring.tests;

import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 只验证已实现的状态与注册行为，不使用假的创建器或代理工厂。 */
class MiniApplicationContextStateTest {

    @Test
    void registrationAndStartNeverInvokeBeanConstructor() {
        CountedBean.constructorCalls = 0;
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("singleton", CountedBean.class, ScopeType.SINGLETON);
            context.register("prototype", CountedBean.class, ScopeType.PROTOTYPE);

            assertEquals(0, CountedBean.constructorCalls);
            context.start();
            assertEquals(0, CountedBean.constructorCalls);
        }
        assertEquals(0, CountedBean.constructorCalls);
    }

    @Test
    void duplicateNameIsRejectedThroughContext() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("bean", CountedBean.class, ScopeType.SINGLETON);

            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> context.register("bean", OtherBean.class, ScopeType.PROTOTYPE));

            assertTrue(error.getMessage().contains("bean"));
            // 注册失败不应改变 NEW 状态，仍然能继续注册并启动。
            context.register("other", OtherBean.class, ScopeType.SINGLETON);
            context.start();
        }
    }

    @Test
    void runningContextRejectsRegistration() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.start();

            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> context.register("bean", OtherBean.class, ScopeType.SINGLETON));

            assertTrue(error.getMessage().contains("RUNNING"));
        }
    }

    @Test
    void runningContextRejectsRepeatedStart() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.start();

            IllegalStateException error = assertThrows(IllegalStateException.class, () -> context.start());

            assertTrue(error.getMessage().contains("RUNNING"));
        }
    }

    @Test
    void closedContextRejectsRegistration() {
        MiniApplicationContext context = new MiniApplicationContext();
        context.start();
        context.close();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> context.register("bean", OtherBean.class, ScopeType.SINGLETON));

        assertTrue(error.getMessage().contains("CLOSED"));
    }

    @Test
    void closedContextCannotRestart() {
        MiniApplicationContext context = new MiniApplicationContext();
        context.start();
        context.close();

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> context.start());

        assertTrue(error.getMessage().contains("CLOSED"));
    }

    @Test
    void closingNewContextCanBeRepeatedAndKeepsItClosed() {
        MiniApplicationContext context = new MiniApplicationContext();
        context.register("bean", OtherBean.class, ScopeType.SINGLETON);

        context.close();
        context.close();

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> context.start());
        assertTrue(error.getMessage().contains("CLOSED"));
    }

    @Test
    void closingRunningContextCanBeRepeatedAndKeepsItClosed() {
        MiniApplicationContext context = new MiniApplicationContext();
        context.start();

        context.close();
        context.close();

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> context.start());
        assertTrue(error.getMessage().contains("CLOSED"));
    }

    @Test
    void tryWithResourcesClosesOnNormalReturn() {
        MiniApplicationContext context = new MiniApplicationContext();
        try (MiniApplicationContext resource = context) {
            resource.start();
        }

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> context.start());

        assertTrue(error.getMessage().contains("CLOSED"));
    }

    @Test
    void tryWithResourcesClosesOnExceptionAndPreservesIt() {
        MiniApplicationContext context = new MiniApplicationContext();
        IllegalStateException original = new IllegalStateException("test failure");

        IllegalStateException actual = assertThrows(IllegalStateException.class, () -> {
            try (MiniApplicationContext resource = context) {
                resource.start();
                throw original;
            }
        });

        assertSame(original, actual);
        IllegalStateException closedError = assertThrows(IllegalStateException.class, () -> context.start());
        assertTrue(closedError.getMessage().contains("CLOSED"));
    }

    public static class CountedBean {
        private static int constructorCalls;

        public CountedBean() {
            constructorCalls++;
        }
    }

    public static class OtherBean {
    }
}
