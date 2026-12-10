package edu.course.minispring;

/**
 * 应用的统一入口（外观）。注册、启动和关闭委托核心工厂；
 * 对外获取经统计装饰器访问，内部递归依赖解析不会进入本类。
 */
public class MiniApplicationContext implements AutoCloseable {

    private final DefaultBeanFactory beanFactory = new DefaultBeanFactory();
    private final MetricsBeanFactory metricsBeanFactory = new MetricsBeanFactory(beanFactory);

    public void register(String name, Class<?> beanClass, ScopeType scopeType) {
        beanFactory.register(name, beanClass, scopeType);
    }

    public void start() {
        beanFactory.start();
    }

    public Object getBean(String name) {
        return metricsBeanFactory.getBean(name);
    }

    public <T> T getBean(Class<T> requiredType) {
        return metricsBeanFactory.getBean(requiredType);
    }

    public BeanAccessStats getBeanAccessStats() {
        return metricsBeanFactory.getBeanAccessStats();
    }

    @Override
    public void close() {
        beanFactory.close();
    }
}
