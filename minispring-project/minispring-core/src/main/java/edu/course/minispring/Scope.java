package edu.course.minispring;

/**
 * 作用域的缓存策略。由后续核心工厂传入已注册名称和成功创建的 BeanInstance。
 * 本接口不负责对象创建、初始化、代理生成或销毁回调。
 */
public interface Scope {

    /** 返回缓存对象；null 只表示缓存未命中，不能作为依赖注入值。 */
    BeanInstance find(String beanName);

    /** 核心工厂在创建、初始化和代理处理全部成功后才调用本方法。 */
    void save(String beanName, BeanInstance instance);

    /** 只释放本策略保存的引用，不执行生命周期回调。 */
    void clear();
}
