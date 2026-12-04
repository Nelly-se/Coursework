package edu.course.minispring;

import java.util.HashMap;
import java.util.Map;

/** 按 Bean 名称保存实例；每个容器应持有自己的 SingletonScope。 */
public class SingletonScope implements Scope {

    // 使用实例字段而非 static，避免不同容器共享同一份缓存。
    private final Map<String, BeanInstance> instances = new HashMap<>();

    @Override
    public BeanInstance find(String beanName) {
        return instances.get(beanName);
    }

    @Override
    public void save(String beanName, BeanInstance instance) {
        instances.put(beanName, instance);
    }

    @Override
    public void clear() {
        // 生命周期回调由成员2负责，此处仅清除引用。
        instances.clear();
    }
}
