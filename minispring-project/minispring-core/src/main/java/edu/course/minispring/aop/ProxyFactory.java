package edu.course.minispring.aop;

import edu.course.minispring.Monitored;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * JDK 接口代理工厂。根据目标实现类 public 方法上的 @Monitored 注解决定是否需要增强。
 *
 * 职责边界（HANDOFF L92）：
 *  - 只关心"要不要代理、怎么代理"，不处理注册、访问统计、作用域缓存或销毁登记；
 *  - 被 DefaultBeanFactory 在初始化完成后、写入 BeanInstance 前调用；
 *  - 不需增强时返回原 target；需要增强时返回 JDK 代理；
 *  - 需要增强但目标没有业务接口时抛出明确异常。
 *
 * 固定拦截器顺序：外层日志 → 内层计时 → 目标 → 计时结束 → 日志结束。
 * 每次代理调用使用新的 MethodInvocation（HANDOFF L96）。
 */
public final class ProxyFactory {

    private static final List<MethodInterceptor> INTERCEPTORS = List.of(
            new LoggingInterceptor(),
            new TimingInterceptor()
    );

    private ProxyFactory() {
    }

    /**
     * 根据 @Monitored 决定是否对目标做 JDK 接口代理。
     *
     * @param target 已经创建、已经完成依赖注入和 @Init 的原始目标对象
     * @return 不需增强时返回 target 本身；需要增强时返回 JDK 代理
     * @throws IllegalStateException 需要增强但目标未实现任何业务接口
     */
    public static Object wrapIfNecessary(Object target) {
        if (target == null) {
            return null;
        }

        Class<?> targetClass = target.getClass();
        boolean hasMonitored = hasMonitoredMethod(targetClass);

        if (!hasMonitored) {
            return target;
        }

        Class<?>[] interfaces = filterBusinessInterfaces(targetClass.getInterfaces());
        if (interfaces.length == 0) {
            throw new IllegalStateException(
                    "目标类 " + targetClass.getName()
                            + " 标注了 @Monitored 但没有实现任何业务接口，无法生成 JDK 代理"
            );
        }

        return Proxy.newProxyInstance(
                targetClass.getClassLoader(),
                interfaces,
                new MonitoringInvocationHandler(target)
        );
    }

    private static boolean hasMonitoredMethod(Class<?> targetClass) {
        for (Method m : targetClass.getMethods()) {
            if (m.isAnnotationPresent(Monitored.class)) {
                return true;
            }
        }
        return false;
    }

    /** 过滤掉 java.* 开头的接口，保留真正的业务接口。 */
    private static Class<?>[] filterBusinessInterfaces(Class<?>[] interfaces) {
        List<Class<?>> result = new ArrayList<>();
        for (Class<?> iface : interfaces) {
            if (!iface.getPackageName().startsWith("java.")) {
                result.add(iface);
            }
        }
        return result.toArray(new Class<?>[0]);
    }

    private static final class MonitoringInvocationHandler implements InvocationHandler {

        private final Object target;

        MonitoringInvocationHandler(Object target) {
            this.target = target;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.getDeclaringClass() == Object.class) {
                return method.invoke(target, args);
            }

            Method targetMethod = resolveTargetMethod(target.getClass(), method);
            boolean shouldEnhance = targetMethod != null
                    && targetMethod.isAnnotationPresent(Monitored.class);

            if (!shouldEnhance) {
                try {
                    return targetMethod.invoke(target, args);
                } catch (InvocationTargetException ex) {
                    Throwable cause = ex.getCause();
                    throw cause == null ? ex : cause;
                }
            }

            MethodInvocation invocation = new MethodInvocation(
                    target,
                    targetMethod,
                    args == null ? new Object[0] : args.clone(),
                    INTERCEPTORS
            );
            return invocation.proceed();
        }

        /** 从接口方法找到目标实现类上的对应 public 方法。 */
        private static Method resolveTargetMethod(Class<?> targetClass, Method interfaceMethod) {
            String name = interfaceMethod.getName();
            Class<?>[] paramTypes = interfaceMethod.getParameterTypes();
            try {
                return targetClass.getMethod(name, paramTypes);
            } catch (NoSuchMethodException ignored) {
                for (Method m : targetClass.getDeclaredMethods()) {
                    if (Modifier.isPublic(m.getModifiers())
                            && m.getName().equals(name)
                            && Arrays.equals(m.getParameterTypes(), paramTypes)) {
                        return m;
                    }
                }
                return null;
            }
        }
    }
}
