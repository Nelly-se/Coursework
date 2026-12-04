package edu.course.minispring;

/** 不缓存实例，使后续核心工厂的每次请求都进入创建流程。 */
public class PrototypeScope implements Scope {

    @Override
    public BeanInstance find(String beanName) {
        return null;
    }

    @Override
    public void save(String beanName, BeanInstance instance) {
        // prototype 使用后交给调用方，作用域不保存它。
    }

    @Override
    public void clear() {
        // 没有缓存可清理，也不负责自动销毁 prototype。
    }
}
