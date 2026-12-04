package edu.course.minispring.tests;

import edu.course.minispring.BeanDefinition;
import edu.course.minispring.BeanDefinitionRegistry;
import edu.course.minispring.ScopeType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 注册表独立测试；尚不是 Context 的完整 T01、T05、T06。 */
class BeanDefinitionRegistryTest {

    @Test
    void registrationAndLookupDoNotInvokeConstructor() {
        CountedBean.constructorCalls = 0;
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();

        registry.register("countedBean", CountedBean.class, ScopeType.PROTOTYPE);
        BeanDefinition definition = registry.getBeanDefinition("countedBean");
        BeanDefinition selected = registry.resolveBeanDefinition(CountedBean.class, null);

        assertEquals("countedBean", definition.getName());
        assertEquals(CountedBean.class, definition.getBeanClass());
        assertEquals(ScopeType.PROTOTYPE, definition.getScopeType());
        assertSame(definition, selected);
        assertEquals(0, CountedBean.constructorCalls);
    }

    @Test
    void duplicateNameFailsAndKeepsOriginalDefinition() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("notice", EmailNotice.class, ScopeType.SINGLETON);
        BeanDefinition original = registry.getBeanDefinition("notice");

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registry.register("notice", CampusNotice.class, ScopeType.PROTOTYPE));

        assertTrue(error.getMessage().contains("notice"));
        assertSame(original, registry.getBeanDefinition("notice"));
    }

    @Test
    void nameLookupRequiresExactRegisteredName() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registry.getBeanDefinition("EmailNotice"));

        assertTrue(error.getMessage().contains("EmailNotice"));
    }

    @Test
    void typeLookupMatchesInterfaceAndSuperclassInCorrectDirection() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);
        registry.register("campusNotice", CampusNotice.class, ScopeType.SINGLETON);
        registry.register("otherBean", OtherBean.class, ScopeType.SINGLETON);

        List<BeanDefinition> notices = registry.getBeanDefinitionsByType(Notice.class);

        assertEquals(2, notices.size());
        assertEquals("emailNotice", notices.get(0).getName());
        assertEquals("campusNotice", notices.get(1).getName());
        assertEquals(1, registry.getBeanDefinitionsByType(EmailNotice.class).size());
        assertEquals(1, registry.getBeanDefinitionsByType(BaseNotice.class).size());
    }

    @Test
    void singleTypeCandidateIsSelected() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);

        assertSame(registry.getBeanDefinition("emailNotice"),
                registry.resolveBeanDefinition(Notice.class, null));
    }

    @Test
    void missingTypeFailsWithoutRegisteringItAutomatically() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registry.resolveBeanDefinition(CountedBean.class, null));

        assertTrue(error.getMessage().contains(CountedBean.class.getName()));
        assertTrue(registry.getBeanDefinitionsByType(Object.class).isEmpty());
    }

    @Test
    void multipleCandidatesReportTheirNamesAndRequireQualifier() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);
        registry.register("campusNotice", CampusNotice.class, ScopeType.SINGLETON);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registry.resolveBeanDefinition(Notice.class, null));

        assertTrue(error.getMessage().contains("emailNotice"));
        assertTrue(error.getMessage().contains("campusNotice"));
        assertTrue(error.getMessage().contains("@Qualifier"));
    }

    @Test
    void qualifierSelectsNamedCandidateAmongMultipleCandidates() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);
        registry.register("campusNotice", CampusNotice.class, ScopeType.SINGLETON);

        assertSame(registry.getBeanDefinition("emailNotice"),
                registry.resolveBeanDefinition(Notice.class, "emailNotice"));
    }

    @Test
    void missingQualifierDoesNotFallBackToTheOnlyTypeCandidate() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registry.resolveBeanDefinition(Notice.class, "missingNotice"));

        assertTrue(error.getMessage().contains("missingNotice"));
    }

    @Test
    void qualifierWithIncompatibleTypeFails() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("otherBean", OtherBean.class, ScopeType.SINGLETON);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> registry.resolveBeanDefinition(Notice.class, "otherBean"));

        assertTrue(error.getMessage().contains("otherBean"));
        assertTrue(error.getMessage().contains(Notice.class.getName()));
        assertTrue(error.getMessage().contains(OtherBean.class.getName()));
    }

    @Test
    void changingCandidateListDoesNotChangeRegistry() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("emailNotice", EmailNotice.class, ScopeType.SINGLETON);

        List<BeanDefinition> candidates = registry.getBeanDefinitionsByType(Notice.class);
        candidates.clear();

        assertFalse(registry.getBeanDefinitionsByType(Notice.class).isEmpty());
        assertEquals(EmailNotice.class, registry.getBeanDefinition("emailNotice").getBeanClass());
    }

    @Test
    void clearingRegistryRemovesDefinitionsAndAllowsRegistrationAgain() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();
        registry.register("notice", EmailNotice.class, ScopeType.SINGLETON);

        registry.clear();

        assertTrue(registry.getBeanDefinitionsByType(Object.class).isEmpty());
        assertThrows(IllegalStateException.class, () -> registry.getBeanDefinition("notice"));
        registry.register("notice", CampusNotice.class, ScopeType.PROTOTYPE);
        assertEquals(CampusNotice.class, registry.getBeanDefinition("notice").getBeanClass());
    }

    @Test
    void invalidRegistrationArgumentsDoNotLeaveDefinitions() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();

        assertThrows(IllegalArgumentException.class,
                () -> registry.register(null, EmailNotice.class, ScopeType.SINGLETON));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register(" ", EmailNotice.class, ScopeType.SINGLETON));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register("notice", null, ScopeType.SINGLETON));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register("notice", EmailNotice.class, null));

        assertTrue(registry.getBeanDefinitionsByType(Object.class).isEmpty());
    }

    @Test
    void invalidLookupArgumentsFailClearly() {
        BeanDefinitionRegistry registry = new BeanDefinitionRegistry();

        assertThrows(IllegalArgumentException.class, () -> registry.getBeanDefinition(null));
        assertThrows(IllegalArgumentException.class, () -> registry.getBeanDefinition(" "));
        assertThrows(IllegalArgumentException.class, () -> registry.getBeanDefinitionsByType(null));
        assertThrows(IllegalArgumentException.class, () -> registry.resolveBeanDefinition(null, null));
        assertThrows(IllegalArgumentException.class,
                () -> registry.resolveBeanDefinition(Notice.class, " "));
    }

    // 以下都是测试专用类型，不是两个 demo 的业务实现。
    public interface Notice {
    }

    public static class BaseNotice {
    }

    public static class EmailNotice extends BaseNotice implements Notice {
    }

    public static class CampusNotice implements Notice {
    }

    public static class OtherBean {
    }

    public static class CountedBean {
        private static int constructorCalls;

        public CountedBean() {
            constructorCalls++;
        }
    }
}
