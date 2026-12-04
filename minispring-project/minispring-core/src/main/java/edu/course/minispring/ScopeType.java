package edu.course.minispring;

/** Bean 的两种作用域；后续核心工厂据此选择对应的 Scope 策略。 */
public enum ScopeType {
    SINGLETON,
    PROTOTYPE
}
