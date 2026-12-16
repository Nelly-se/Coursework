package edu.course.minispring.aop;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

/**
 * 一次代理调用的执行上下文，负责推进拦截器链并最终反射调用目标方法。
 * 每次代理调用新建实例，避免并发或重复调用时游标错乱。
 *
 * proceed() 在反射调用 targetMethod 时会把 InvocationTargetException 解包，
 * 让真实业务异常（RuntimeException/Error）原样向外抛出，避免 JDK 二次包装。
 */
public class MethodInvocation {

    private final Object target;
    private final Method targetMethod;
    private final Object[] args;
    private final List<MethodInterceptor> interceptors;
    private int cursor = 0;

    public MethodInvocation(Object target, Method targetMethod, Object[] args,
                            List<MethodInterceptor> interceptors) {
        this.target = target;
        this.targetMethod = targetMethod;
        this.args = args;
        this.interceptors = interceptors;
    }

    /** 推进责任链，到末尾时实际调用目标方法。 */
    public Object proceed() throws Throwable {
        if (cursor < interceptors.size()) {
            return interceptors.get(cursor++).invoke(this);
        }
        try {
            return targetMethod.invoke(target, args);
        } catch (InvocationTargetException ite) {
            Throwable cause = ite.getCause();
            throw cause != null ? cause : ite;
        }
    }

    public Object getTarget() {
        return target;
    }

    public Method getTargetMethod() {
        return targetMethod;
    }

    public Object[] getArgs() {
        return args;
    }
}
