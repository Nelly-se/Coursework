package edu.course.minispring.tests;

import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 补充构造器异常测试：注册类必须是恰好一个 public 构造器的具体类。 */
class ConstructorValidationTest {

    @Test
    void classWithoutPublicConstructorFailsClearly() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("hidden", HiddenConstructorBean.class, ScopeType.SINGLETON);
            context.start();

            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> context.getBean(HiddenConstructorBean.class));

            assertTrue(error.getMessage().contains("public 构造器"));
        }
    }

    @Test
    void classWithTwoPublicConstructorsFailsClearly() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("twoConstructors", TwoPublicConstructorsBean.class, ScopeType.SINGLETON);
            context.start();

            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> context.getBean(TwoPublicConstructorsBean.class));

            assertTrue(error.getMessage().contains("恰好有一个 public 构造器"));
            assertTrue(error.getMessage().contains("2 个"));
        }
    }

    @Test
    void abstractClassFailsClearly() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("abstractBean", AbstractBean.class, ScopeType.SINGLETON);
            context.start();

            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> context.getBean(AbstractBean.class));

            assertTrue(error.getMessage().contains("具体类"));
        }
    }

    // 以下都是测试专用类型，不是两个 demo 的业务实现。

    public static class HiddenConstructorBean {
        HiddenConstructorBean() {
        }
    }

    public static class TwoPublicConstructorsBean {
        public TwoPublicConstructorsBean() {
        }

        public TwoPublicConstructorsBean(String unused) {
        }
    }

    public abstract static class AbstractBean {
        public AbstractBean() {
        }
    }
}
