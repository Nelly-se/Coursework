package edu.course.minispring.tests;

import edu.course.minispring.MiniApplicationContext;
import edu.course.minispring.ScopeType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** T07：A→B→A 构造器循环依赖报告完整路径，失败后创建标记复位。 */
class CircularDependencyTest {

    @Test
    void circularDependencyReportsFullPath() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("cycA", CycA.class, ScopeType.SINGLETON);
            context.register("cycB", CycB.class, ScopeType.SINGLETON);
            context.start();

            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> context.getBean(CycA.class));

            assertTrue(error.getMessage().contains("循环依赖"));
            assertTrue(error.getMessage().contains("cycA -> cycB -> cycA"));
        }
    }

    @Test
    void markersResetSoOtherBeansRemainAccessibleAfterFailure() {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            context.register("cycA", CycA.class, ScopeType.SINGLETON);
            context.register("cycB", CycB.class, ScopeType.SINGLETON);
            context.register("healthy", HealthyBean.class, ScopeType.SINGLETON);
            context.start();

            assertThrows(IllegalStateException.class, () -> context.getBean(CycA.class));

            // 标记已复位：失败后其他获取正常进行，重复触发循环仍报告同样路径。
            assertNotNull(context.getBean(HealthyBean.class));

            IllegalStateException again = assertThrows(IllegalStateException.class,
                    () -> context.getBean(CycB.class));
            assertTrue(again.getMessage().contains("cycB -> cycA -> cycB"));
        }
    }

    // 以下都是测试专用类型，不是两个 demo 的业务实现。

    public static class CycA {
        private final CycB dependency;

        public CycA(CycB dependency) {
            this.dependency = dependency;
        }

        public CycB getDependency() {
            return dependency;
        }
    }

    public static class CycB {
        private final CycA dependency;

        public CycB(CycA dependency) {
            this.dependency = dependency;
        }
    }

    public static class HealthyBean {
        public HealthyBean() {
        }
    }
}
