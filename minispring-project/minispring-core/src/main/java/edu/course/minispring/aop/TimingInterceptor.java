package edu.course.minispring.aop;

/** 计时拦截器：timer-start → proceed → finally timer-end */
public class TimingInterceptor implements MethodInterceptor {

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        InterceptorTrace.record("timer-start");
        try {
            return invocation.proceed();
        } finally {
            InterceptorTrace.record("timer-end");
        }
    }
}
