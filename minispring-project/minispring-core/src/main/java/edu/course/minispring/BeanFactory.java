package edu.course.minispring;

/** 统一的 Bean 获取接口，由后续核心工厂和访问统计装饰器共同实现。 */
public interface BeanFactory {

    Object getBean(String name);

    <T> T getBean(Class<T> requiredType);
}
