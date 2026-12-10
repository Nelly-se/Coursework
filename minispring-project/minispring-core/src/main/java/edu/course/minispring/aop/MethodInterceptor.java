package edu.course.minispring.aop;

/** 方法拦截器责任链节点。 */
public interface MethodInterceptor {
    Object invoke(MethodInvocation invocation) throws Throwable;
}
