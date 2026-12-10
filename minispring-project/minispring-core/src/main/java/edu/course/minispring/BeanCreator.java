package edu.course.minispring;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 反射创建引擎：校验具体类与唯一 public 构造器，逐个解析构造器参数并递归注入，
 * 构造完成后执行 @Init。不写作用域缓存、不生成代理、不执行 @Destroy。
 */
public class BeanCreator {

    private final DefaultBeanFactory factory;
    private final SingletonLifecycle lifecycle;

    // 正在创建中的 Bean 名称；递归解析依赖时再次遇到同一名称即为构造器循环依赖。
    private final Set<String> inProgress = new HashSet<>();
    // 当前创建链，用于在循环依赖错误中展示完整路径。
    private final List<String> creationPath = new ArrayList<>();

    public BeanCreator(DefaultBeanFactory factory, SingletonLifecycle lifecycle) {
        this.factory = factory;
        this.lifecycle = lifecycle;
    }

    /** 返回完成注入和初始化的原始目标；不返回代理、不写作用域缓存。 */
    public Object createBean(BeanDefinition definition) {
        String name = definition.getName();
        if (inProgress.contains(name)) {
            throw new IllegalStateException("检测到循环依赖: " + describePath(name)
                    + "，构造器注入的循环依赖不能自动解决");
        }
        inProgress.add(name);
        creationPath.add(name);
        try {
            Class<?> beanClass = definition.getBeanClass();
            checkConcreteClass(beanClass);
            Constructor<?> constructor = uniquePublicConstructor(beanClass);
            Object[] arguments = resolveConstructorArguments(constructor);
            Object target = newInstance(name, constructor, arguments);
            invokeInitMethod(name, beanClass, target);
            if (definition.getScopeType() == ScopeType.SINGLETON) {
                // @Init 成功后立刻登记；即使随后代理创建失败，清理责任仍然保留。
                lifecycle.register(target);
            }
            return target;
        } finally {
            // 成功或失败都必须复位标记与路径，保证失败后其他获取仍能正常进行。
            inProgress.remove(name);
            creationPath.remove(creationPath.size() - 1);
        }
    }

    private void checkConcreteClass(Class<?> beanClass) {
        if (beanClass.isInterface() || Modifier.isAbstract(beanClass.getModifiers())) {
            throw new IllegalStateException("注册的 Bean 必须是可以实例化的具体类: " + beanClass.getName());
        }
    }

    /** getConstructors 只返回 public 构造器，恰好一个即为合法。 */
    private Constructor<?> uniquePublicConstructor(Class<?> beanClass) {
        Constructor<?>[] constructors = beanClass.getConstructors();
        if (constructors.length == 0) {
            throw new IllegalStateException("Bean 必须恰好有一个 public 构造器，当前没有 public 构造器: "
                    + beanClass.getName());
        }
        if (constructors.length > 1) {
            throw new IllegalStateException("Bean 必须恰好有一个 public 构造器，当前有 "
                    + constructors.length + " 个: " + beanClass.getName());
        }
        return constructors[0];
    }

    private Object[] resolveConstructorArguments(Constructor<?> constructor) {
        Parameter[] parameters = constructor.getParameters();
        Object[] arguments = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            Qualifier qualifier = parameters[i].getAnnotation(Qualifier.class);
            String qualifierName = qualifier == null ? null : qualifier.value();
            // 缺失或歧义时核心工厂抛出异常，不会向业务对象注入 null。
            arguments[i] = factory.resolveDependency(parameters[i].getType(), qualifierName);
        }
        return arguments;
    }

    private Object newInstance(String name, Constructor<?> constructor, Object[] arguments) {
        try {
            return constructor.newInstance(arguments);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new IllegalStateException("Bean 构造器执行失败: " + name + "，原因: " + cause, cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Bean 实例化失败: " + name + "，原因: " + e.getMessage(), e);
        }
    }

    private void invokeInitMethod(String name, Class<?> beanClass, Object target) {
        Method initMethod = findLifecycleMethod(beanClass, Init.class, "@Init");
        if (initMethod == null) {
            return;
        }
        try {
            initMethod.invoke(target);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new IllegalStateException("@Init 方法执行失败: " + name + "#"
                    + initMethod.getName() + "，原因: " + cause, cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("@Init 方法调用失败: " + name + "#" + initMethod.getName(), e);
        }
    }

    /** 只扫描本类声明的方法；发现多个注解方法直接报错，避免执行次数歧义。 */
    private Method findLifecycleMethod(Class<?> beanClass,
            Class<? extends Annotation> annotationType, String annotationName) {
        Method found = null;
        for (Method method : beanClass.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(annotationType)) {
                continue;
            }
            if (!Modifier.isPublic(method.getModifiers())
                    || method.getParameterCount() != 0
                    || method.getReturnType() != void.class) {
                throw new IllegalStateException(annotationName + " 方法必须是 public 无参 void 方法: "
                        + beanClass.getName() + "#" + method.getName());
            }
            if (found != null) {
                throw new IllegalStateException("Bean 最多声明一个 " + annotationName
                        + " 方法: " + beanClass.getName());
            }
            found = method;
        }
        return found;
    }

    private String describePath(String reenteredName) {
        StringBuilder path = new StringBuilder();
        for (String step : creationPath) {
            if (path.length() > 0) {
                path.append(" -> ");
            }
            path.append(step);
        }
        path.append(" -> ").append(reenteredName);
        return path.toString();
    }
}
