package edu.course.minispring.tests;

import edu.course.minispring.BeanInstance;
import edu.course.minispring.PrototypeScope;
import edu.course.minispring.Scope;
import edu.course.minispring.SingletonScope;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 只验证实例保存和缓存策略，不代替真实容器的完整 T02、T03。 */
class ScopeTest {

    @Test
    void beanInstanceKeepsTargetAndExposedObjectSeparate() {
        Object target = new Object();
        // 这里只用不同引用模拟对外对象，不宣称已创建真实 AOP 代理。
        Object exposedObject = new Object();

        BeanInstance instance = new BeanInstance(target, exposedObject);

        assertSame(target, instance.getTarget());
        assertSame(exposedObject, instance.getExposedObject());
        assertNotSame(instance.getTarget(), instance.getExposedObject());
    }

    @Test
    void beanInstanceAllowsSameObjectWithoutProxy() {
        Object target = new Object();

        BeanInstance instance = new BeanInstance(target, target);

        assertSame(target, instance.getTarget());
        assertSame(target, instance.getExposedObject());
    }

    @Test
    void beanInstanceRejectsNullReferences() {
        Object target = new Object();

        assertThrows(IllegalArgumentException.class, () -> new BeanInstance(null, target));
        assertThrows(IllegalArgumentException.class, () -> new BeanInstance(target, null));
    }

    @Test
    void singletonReturnsNullBeforeSave() {
        Scope scope = new SingletonScope();

        assertNull(scope.find("service"));
    }

    @Test
    void singletonReusesSavedInstanceAndFinalExposedReference() {
        Scope scope = new SingletonScope();
        Object target = new Object();
        Object exposedObject = new Object();
        BeanInstance instance = new BeanInstance(target, exposedObject);

        scope.save("service", instance);

        BeanInstance first = scope.find("service");
        BeanInstance second = scope.find("service");
        assertSame(instance, first);
        assertSame(first, second);
        assertSame(target, first.getTarget());
        assertSame(exposedObject, first.getExposedObject());
        assertSame(first.getExposedObject(), second.getExposedObject());
    }

    @Test
    void singletonDistinguishesBeanNamesEvenForSameTargetClass() {
        Scope scope = new SingletonScope();
        Object firstTarget = new Object();
        Object secondTarget = new Object();
        BeanInstance first = new BeanInstance(firstTarget, firstTarget);
        BeanInstance second = new BeanInstance(secondTarget, secondTarget);

        scope.save("first", first);
        scope.save("second", second);

        assertSame(first, scope.find("first"));
        assertSame(second, scope.find("second"));
        assertNotSame(scope.find("first"), scope.find("second"));
    }

    @Test
    void singletonCachesAreIndependentBetweenScopeInstances() {
        Scope firstScope = new SingletonScope();
        Scope secondScope = new SingletonScope();
        Object target = new Object();
        BeanInstance instance = new BeanInstance(target, target);

        firstScope.save("service", instance);

        assertSame(instance, firstScope.find("service"));
        assertNull(secondScope.find("service"));
    }

    @Test
    void singletonClearRemovesAllCachedReferencesAndCanBeRepeated() {
        Scope scope = new SingletonScope();
        Object firstTarget = new Object();
        Object secondTarget = new Object();
        scope.save("first", new BeanInstance(firstTarget, firstTarget));
        scope.save("second", new BeanInstance(secondTarget, secondTarget));

        scope.clear();
        scope.clear();

        assertNull(scope.find("first"));
        assertNull(scope.find("second"));
    }

    @Test
    void prototypeNeverCachesSuppliedInstances() {
        Scope scope = new PrototypeScope();
        Object firstTarget = new Object();
        Object secondTarget = new Object();
        BeanInstance first = new BeanInstance(firstTarget, firstTarget);
        BeanInstance second = new BeanInstance(secondTarget, secondTarget);

        assertNull(scope.find("service"));
        scope.save("service", first);
        assertNull(scope.find("service"));
        scope.save("service", second);
        assertNull(scope.find("service"));
        scope.clear();
        assertNull(scope.find("service"));
    }
}
