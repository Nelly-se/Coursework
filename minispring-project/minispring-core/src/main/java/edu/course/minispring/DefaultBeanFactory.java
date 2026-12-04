package edu.course.minispring;

/**
 * 当前负责定义注册和容器状态，尚未提供 Bean 获取功能。
 * 接入成员2、3后，再实现 BeanFactory 并组织创建、初始化、代理和缓存。
 */
public class DefaultBeanFactory implements AutoCloseable {

    private final BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
    // 状态只在这里保存，Context 不维护第二份状态。
    private ContainerState state = ContainerState.NEW;

    public void register(String name, Class<?> beanClass, ScopeType scopeType) {
        if (state != ContainerState.NEW) {
            throw new IllegalStateException("只有 NEW 状态允许注册 Bean，当前状态: " + state);
        }
        registry.register(name, beanClass, scopeType);
    }

    public void start() {
        if (state != ContainerState.NEW) {
            throw new IllegalStateException("只有 NEW 状态允许启动容器，当前状态: " + state);
        }
        // 只切换状态，不遍历定义创建对象，也不调用构造器。
        state = ContainerState.RUNNING;
    }

    @Override
    public void close() {
        if (state == ContainerState.CLOSED) {
            return;
        }
        // 当前不能创建 Bean，只需清理定义。生命周期接入后需先销毁单例目标，
        // 再在 finally 中清理实例缓存和定义，并确保最终状态为 CLOSED。
        registry.clear();
        state = ContainerState.CLOSED;
    }
}
