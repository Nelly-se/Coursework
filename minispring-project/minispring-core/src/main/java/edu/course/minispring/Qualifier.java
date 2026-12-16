package edu.course.minispring;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注在构造器参数上，按已注册 Bean 的精确名称限定依赖。
 * 只处理已经注册的 Bean，不负责自动发现；候选多于一个时必须依靠它选择。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface Qualifier {

    /** 依赖 Bean 的精确注册名称。 */
    String value();
}
