package edu.course.minispring;

/**
 * 应用的统一入口。目前提供注册、启动和关闭，实际规则委托给核心工厂。
 * 获取、依赖解析、代理及统计接线在对应组件接入后再实现，不提供占位获取方法。
 */
public class MiniApplicationContext implements AutoCloseable {

    private final DefaultBeanFactory beanFactory = new DefaultBeanFactory();

    public void register(String name, Class<?> beanClass, ScopeType scopeType) {
        beanFactory.register(name, beanClass, scopeType);
    }

    public void start() {
        beanFactory.start();
    }

    @Override
    public void close() {
        beanFactory.close();
    }
}
