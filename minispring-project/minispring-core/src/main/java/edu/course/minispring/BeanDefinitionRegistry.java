package edu.course.minispring;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 只管理 Bean 定义及选择规则，不负责状态检查、对象创建或依赖注入。 */
public class BeanDefinitionRegistry {

    // 保留注册顺序，便于在歧义错误中稳定列出候选名称；不需要并发集合。
    private final Map<String, BeanDefinition> definitions = new LinkedHashMap<>();

    public void register(String name, Class<?> beanClass, ScopeType scopeType) {
        BeanDefinition definition = new BeanDefinition(name, beanClass, scopeType);
        if (definitions.containsKey(name)) {
            throw new IllegalStateException("Bean 名称已注册，不能覆盖: " + name);
        }
        definitions.put(name, definition);
    }

    public BeanDefinition getBeanDefinition(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bean 名称不能为空");
        }
        BeanDefinition definition = definitions.get(name);
        if (definition == null) {
            throw new IllegalStateException("未找到已注册的 Bean: " + name);
        }
        return definition;
    }

    public List<BeanDefinition> getBeanDefinitionsByType(Class<?> requiredType) {
        if (requiredType == null) {
            throw new IllegalArgumentException("要求的 Bean 类型不能为空");
        }
        // 返回新的候选列表，调用者修改列表不会修改注册表。
        List<BeanDefinition> candidates = new ArrayList<>();
        for (BeanDefinition definition : definitions.values()) {
            if (requiredType.isAssignableFrom(definition.getBeanClass())) {
                candidates.add(definition);
            }
        }
        return candidates;
    }

    /**
     * 为后续核心工厂选择定义。没有 Qualifier 时传 null。
     * 即使按名称找到定义，仍必须检查它是否符合构造器参数要求的类型。
     */
    public BeanDefinition resolveBeanDefinition(Class<?> requiredType, String qualifierName) {
        if (requiredType == null) {
            throw new IllegalArgumentException("要求的 Bean 类型不能为空");
        }
        if (qualifierName != null) {
            BeanDefinition definition = getBeanDefinition(qualifierName);
            if (!requiredType.isAssignableFrom(definition.getBeanClass())) {
                throw new IllegalStateException("Bean 类型不兼容: " + qualifierName
                        + "，要求 " + requiredType.getName()
                        + "，已注册 " + definition.getBeanClass().getName());
            }
            return definition;
        }

        List<BeanDefinition> candidates = getBeanDefinitionsByType(requiredType);
        if (candidates.isEmpty()) {
            throw new IllegalStateException("未找到符合类型的已注册 Bean: " + requiredType.getName());
        }
        if (candidates.size() > 1) {
            List<String> names = new ArrayList<>();
            for (BeanDefinition candidate : candidates) {
                names.add(candidate.getName());
            }
            throw new IllegalStateException("Bean 类型存在多个候选: " + requiredType.getName()
                    + "，候选名称 " + names + "，请使用 @Qualifier 指定名称");
        }
        return candidates.get(0);
    }

    public void clear() {
        definitions.clear();
    }
}
