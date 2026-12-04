package edu.course.minispring;

/**
 * 保存一次创建的原始目标和最终对外对象。
 * 没有增强时二者可以相同；需要增强时，对外对象由后续代理工厂提供。
 */
public class BeanInstance {

    private final Object target;
    private final Object exposedObject;

    public BeanInstance(Object target, Object exposedObject) {
        if (target == null || exposedObject == null) {
            throw new IllegalArgumentException("Bean 原始目标和对外对象不能为空");
        }
        this.target = target;
        this.exposedObject = exposedObject;
    }

    public Object getTarget() {
        return target;
    }

    public Object getExposedObject() {
        return exposedObject;
    }
}
