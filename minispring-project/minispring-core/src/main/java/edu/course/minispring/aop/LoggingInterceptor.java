package edu.course.minispring.aop;

/** 日志拦截器：log-enter → proceed → finally log-exit */
public class LoggingInterceptor implements MethodInterceptor {

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        InterceptorTrace.record("log-enter");
        try {
            return invocation.proceed();
        } finally {
            InterceptorTrace.record("log-exit");
        }
    }
}
