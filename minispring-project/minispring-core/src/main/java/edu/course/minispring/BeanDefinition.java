package edu.course.minispring;

/**
 * 保存注册信息，不保存 Bean 实例。
 * 登记一个类与调用该类的构造器是两个不同阶段。
 */
public class BeanDefinition {

    private final String name;
    private final Class<?> beanClass;
    private final ScopeType scopeType;

    public BeanDefinition(String name, Class<?> beanClass, ScopeType scopeType) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bean 名称不能为空");
        }
        if (beanClass == null) {
            throw new IllegalArgumentException("Bean 实现类不能为空: " + name);
        }
        if (scopeType == null) {
            throw new IllegalArgumentException("Bean 作用域不能为空: " + name);
        }
        this.name = name;
        this.beanClass = beanClass;
        this.scopeType = scopeType;
    }

    public String getName() {
        return name;
    }

    public Class<?> getBeanClass() {
        return beanClass;
    }

    public ScopeType getScopeType() {
        return scopeType;
    }
}
