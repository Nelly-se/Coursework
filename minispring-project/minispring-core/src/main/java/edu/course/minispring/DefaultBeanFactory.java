package edu.course.minispring;

/**
 * 核心工厂：组织状态检查、定义查找、作用域缓存、创建和销毁流程。
 * 外部获取经 MetricsBeanFactory 装饰器进入本类；内部依赖解析直接调用
 * resolveDependency，不经装饰器，因此不计入对外访问统计。
 */
public class DefaultBeanFactory implements BeanFactory, AutoCloseable {

    private final BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
    private final SingletonScope singletonScope = new SingletonScope();
    private final PrototypeScope prototypeScope = new PrototypeScope();
    private final SingletonLifecycle lifecycle = new SingletonLifecycle();
    private final BeanCreator creator;
    // 状态只在这里保存，Context 不维护第二份状态。
    private ContainerState state = ContainerState.NEW;

    public DefaultBeanFactory() {
        // 创建器需要回调核心工厂递归解析依赖，构造完成后互相持有引用。
        this.creator = new BeanCreator(this, lifecycle);
    }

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
    public Object getBean(String name) {
        requireRunning();
        BeanDefinition definition = registry.getBeanDefinition(name);
        return getOrCreateBean(definition);
    }

    @Override
    public <T> T getBean(Class<T> requiredType) {
        requireRunning();
        BeanDefinition definition = registry.resolveBeanDefinition(requiredType, null);
        return requiredType.cast(getOrCreateBean(definition));
    }

    /**
     * 依赖解析入口：创建器逐个解析构造器参数时调用。
     * 直接走核心获取逻辑，不经过外部统计装饰器。
     */
    public Object resolveDependency(Class<?> requiredType, String qualifierName) {
        requireRunning();
        BeanDefinition definition = registry.resolveBeanDefinition(requiredType, qualifierName);
        return getOrCreateBean(definition);
    }

    private void requireRunning() {
        if (state != ContainerState.RUNNING) {
            // 状态拒绝发生在核心工厂，外部请求经由装饰器按失败请求统计。
            throw new IllegalStateException("容器当前状态不允许获取 Bean，当前状态: " + state);
        }
    }

    private Object getOrCreateBean(BeanDefinition definition) {
        Scope scope = definition.getScopeType() == ScopeType.SINGLETON ? singletonScope : prototypeScope;
        BeanInstance cached = scope.find(definition.getName());
        if (cached != null) {
            // 缓存保存的是最终对外对象；增强时是同一代理，销毁仍使用其原始目标。
            return cached.getExposedObject();
        }
        Object target = creator.createBean(definition);
        Object exposedObject = wrapIfNecessary(target);
        // 创建、初始化和代理处理全部成功后才写缓存；失败对象不进入缓存。
        scope.save(definition.getName(), new BeanInstance(target, exposedObject));
        return exposedObject;
    }

    /** 代理接入点：成员3的 AOP 工厂。被初始化完成、写缓存前调用。 */
    private Object wrapIfNecessary(Object target) {
        return edu.course.minispring.aop.ProxyFactory.wrapIfNecessary(target);
    }

    @Override
    public void close() {
        if (state == ContainerState.CLOSED) {
            return;
        }
        try {
            // 先逆序销毁已成功初始化的单例原始目标，单个失败不阻断其余清理。
            lifecycle.destroyAll();
        } finally {
            // 无论销毁是否报告错误，都必须释放引用并进入 CLOSED，重复 close 不重复清理。
            singletonScope.clear();
            prototypeScope.clear();
            registry.clear();
            state = ContainerState.CLOSED;
        }
    }
}
