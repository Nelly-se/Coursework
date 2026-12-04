package edu.course.minispring.tests;

import edu.course.minispring.BeanAccessStats;
import edu.course.minispring.BeanFactory;
import edu.course.minispring.MetricsBeanFactory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 使用测试替身验证装饰器，不把结果当作真实 Context 的完整 T12、T13。 */
class MetricsBeanFactoryTest {

    @Test
    void initialCountersAreZero() {
        MetricsBeanFactory metrics = new MetricsBeanFactory(new RecordingBeanFactory());

        assertStats(metrics, 0, 0, 0);
    }

    @Test
    void nameRequestIsDelegatedOnceAndPreservesReturnedReference() {
        RecordingBeanFactory delegate = new RecordingBeanFactory();
        MetricsBeanFactory metrics = new MetricsBeanFactory(delegate);

        Object result = metrics.getBean("service");

        assertSame(delegate.bean, result);
        assertEquals(1, delegate.nameRequests);
        assertEquals(0, delegate.typeRequests);
        assertEquals("service", delegate.lastName);
        assertStats(metrics, 1, 1, 0);
    }

    @Test
    void typeRequestIsDelegatedOnceWithoutCallingNameEntry() {
        RecordingBeanFactory delegate = new RecordingBeanFactory();
        MetricsBeanFactory metrics = new MetricsBeanFactory(delegate);

        Object result = metrics.getBean(Object.class);

        assertSame(delegate.bean, result);
        assertEquals(0, delegate.nameRequests);
        assertEquals(1, delegate.typeRequests);
        assertSame(Object.class, delegate.lastType);
        assertStats(metrics, 1, 1, 0);
    }

    @Test
    void nameFailureCountsOnceAndPropagatesOriginalException() {
        RecordingBeanFactory delegate = new RecordingBeanFactory();
        delegate.failure = new IllegalStateException("missingBean");
        MetricsBeanFactory metrics = new MetricsBeanFactory(delegate);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> metrics.getBean("missingBean"));

        assertSame(delegate.failure, error);
        assertEquals(1, delegate.nameRequests);
        assertEquals(0, delegate.typeRequests);
        assertStats(metrics, 1, 0, 1);
    }

    @Test
    void typeFailureCountsOnceAndPropagatesOriginalException() {
        RecordingBeanFactory delegate = new RecordingBeanFactory();
        delegate.failure = new IllegalStateException("missingType");
        MetricsBeanFactory metrics = new MetricsBeanFactory(delegate);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> metrics.getBean(Object.class));

        assertSame(delegate.failure, error);
        assertEquals(0, delegate.nameRequests);
        assertEquals(1, delegate.typeRequests);
        assertStats(metrics, 1, 0, 1);
    }

    @Test
    void twoSuccessesAndOneFailureKeepCountersConsistent() {
        RecordingBeanFactory delegate = new RecordingBeanFactory();
        MetricsBeanFactory metrics = new MetricsBeanFactory(delegate);

        metrics.getBean("service");
        delegate.failure = new IllegalStateException("missingBean");
        assertThrows(IllegalStateException.class, () -> metrics.getBean("missingBean"));
        delegate.failure = null;
        metrics.getBean(Object.class);

        assertStats(metrics, 3, 2, 1);
        assertEquals(2, delegate.nameRequests);
        assertEquals(1, delegate.typeRequests);
    }

    @Test
    void incompatibleTypeFromDelegateCountsAsFailure() {
        RecordingBeanFactory delegate = new RecordingBeanFactory();
        MetricsBeanFactory metrics = new MetricsBeanFactory(delegate);

        assertThrows(ClassCastException.class, () -> metrics.getBean(String.class));

        assertStats(metrics, 1, 0, 1);
    }

    @Test
    void snapshotsDoNotCountAsRequestsOrChangeAfterLaterRequests() {
        MetricsBeanFactory metrics = new MetricsBeanFactory(new RecordingBeanFactory());
        BeanAccessStats before = metrics.getBeanAccessStats();

        metrics.getBean("service");
        BeanAccessStats after = metrics.getBeanAccessStats();
        BeanAccessStats anotherSnapshot = metrics.getBeanAccessStats();

        assertEquals(0, before.getTotalRequests());
        assertEquals(0, before.getSuccessfulRequests());
        assertEquals(0, before.getFailedRequests());
        assertEquals(1, after.getTotalRequests());
        assertEquals(1, after.getSuccessfulRequests());
        assertEquals(0, after.getFailedRequests());
        assertNotSame(before, after);
        assertNotSame(after, anotherSnapshot);
        assertStats(metrics, 1, 1, 0);
    }

    @Test
    void internalDelegateRequestsDoNotPassThroughDecorator() {
        RecursiveBeanFactory delegate = new RecursiveBeanFactory();
        MetricsBeanFactory metrics = new MetricsBeanFactory(delegate);

        Object result = metrics.getBean("service");

        assertSame(delegate.service, result);
        assertEquals(2, delegate.requests);
        assertStats(metrics, 1, 1, 0);
    }

    @Test
    void separateDecoratorsKeepSeparateCounters() {
        RecordingBeanFactory delegate = new RecordingBeanFactory();
        MetricsBeanFactory first = new MetricsBeanFactory(delegate);
        MetricsBeanFactory second = new MetricsBeanFactory(delegate);

        first.getBean("service");

        assertStats(first, 1, 1, 0);
        assertStats(second, 0, 0, 0);
    }

    private void assertStats(MetricsBeanFactory metrics, long total, long successful, long failed) {
        BeanAccessStats stats = metrics.getBeanAccessStats();
        assertEquals(total, stats.getTotalRequests());
        assertEquals(successful, stats.getSuccessfulRequests());
        assertEquals(failed, stats.getFailedRequests());
        assertEquals(stats.getTotalRequests(), stats.getSuccessfulRequests() + stats.getFailedRequests());
    }

    /** 只记录委托和返回结果，不实现真实的容器查找、作用域或创建。 */
    private static class RecordingBeanFactory implements BeanFactory {
        private final Object bean = new Object();
        private int nameRequests;
        private int typeRequests;
        private String lastName;
        private Class<?> lastType;
        private RuntimeException failure;

        @Override
        public Object getBean(String name) {
            nameRequests++;
            lastName = name;
            if (failure != null) {
                throw failure;
            }
            return bean;
        }

        @Override
        public <T> T getBean(Class<T> requiredType) {
            typeRequests++;
            lastType = requiredType;
            if (failure != null) {
                throw failure;
            }
            return requiredType.cast(bean);
        }
    }

    /** 模拟工厂内部直接调用自身解析依赖，不实现反射或真实构造器注入。 */
    private static class RecursiveBeanFactory implements BeanFactory {
        private final Object service = new Object();
        private final Object dependency = new Object();
        private int requests;

        @Override
        public Object getBean(String name) {
            requests++;
            if ("service".equals(name)) {
                getBean("dependency");
                return service;
            }
            return dependency;
        }

        @Override
        public <T> T getBean(Class<T> requiredType) {
            return requiredType.cast(getBean("service"));
        }
    }
}
