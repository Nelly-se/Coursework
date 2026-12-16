package edu.course.minispring;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 按成功初始化完成顺序登记单例原始目标，容器关闭时逆序执行 @Destroy。
 * prototype 不登记，因此不由容器自动销毁。
 */
public class SingletonLifecycle {

    /** 登记时同时缓存目标与销毁方法，销毁阶段不再重复扫描注解。 */
    private static final class DestroyRecord {
        private final Object target;
        private final Method destroyMethod; // null 表示该目标没有 @Destroy 方法

        private DestroyRecord(Object target, Method destroyMethod) {
            this.target = target;
            this.destroyMethod = destroyMethod;
        }
    }

    private final List<DestroyRecord> records = new ArrayList<>();

    /** 在 @Init 成功后调用；即使随后代理创建失败，已登记目标的清理责任仍然保留。 */
    public void register(Object target) {
        records.add(new DestroyRecord(target, findDestroyMethod(target.getClass())));
    }

    /**
     * 按登记顺序的逆序销毁；某个销毁失败后记录并继续处理其余目标，
     * 全部处理完后汇总报告失败，不吞掉单个错误。
     */
    public void destroyAll() {
        if (records.isEmpty()) {
            return;
        }
        List<DestroyRecord> reversed = new ArrayList<>(records);
        Collections.reverse(reversed);
        // 先清空登记再执行销毁，保证销毁只发生一次。
        records.clear();

        List<String> failures = new ArrayList<>();
        for (DestroyRecord record : reversed) {
            if (record.destroyMethod == null) {
                continue;
            }
            try {
                record.destroyMethod.invoke(record.target);
            } catch (ReflectiveOperationException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                failures.add(record.target.getClass().getName() + "#" + record.destroyMethod.getName()
                        + "，原因: " + cause);
            }
        }
        if (!failures.isEmpty()) {
            throw new IllegalStateException("容器关闭时有 " + failures.size()
                    + " 个 @Destroy 方法执行失败: " + String.join("; ", failures));
        }
    }

    /** 只扫描本类声明的方法；多个 @Destroy 直接报错，避免销毁次数歧义。 */
    private Method findDestroyMethod(Class<?> beanClass) {
        Method found = null;
        for (Method method : beanClass.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(Destroy.class)) {
                continue;
            }
            if (!Modifier.isPublic(method.getModifiers())
                    || method.getParameterCount() != 0
                    || method.getReturnType() != void.class) {
                throw new IllegalStateException("@Destroy 方法必须是 public 无参 void 方法: "
                        + beanClass.getName() + "#" + method.getName());
            }
            if (found != null) {
                throw new IllegalStateException("Bean 最多声明一个 @Destroy 方法: " + beanClass.getName());
            }
            found = method;
        }
        return found;
    }
}
