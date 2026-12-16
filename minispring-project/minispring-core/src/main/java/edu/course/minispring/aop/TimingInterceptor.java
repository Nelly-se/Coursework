package edu.course.minispring.aop;

/** 计时拦截器：记录调用耗时，正常和异常退出都执行计时结束逻辑。 */
public class TimingInterceptor implements MethodInterceptor {

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        InterceptorTrace.record("timer-start");
        // nanoTime 的前后差值用于计算耗时，单位为纳秒，不是日历时间。
        long startNanos = System.nanoTime();
        try {
            return invocation.proceed();
        } finally {
            long elapsedNanos = System.nanoTime() - startNanos;
            InterceptorTrace.record("timer-end");
            // 输出与轨迹分开，保留既有的 timer-end 标记及责任链顺序。
            System.out.println("elapsed " + invocation.getTargetMethod().getName()
                    + ": " + elapsedNanos + " ns");
        }
    }
}
