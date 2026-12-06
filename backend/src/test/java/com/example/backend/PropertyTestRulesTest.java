package com.example.backend;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import net.jqwik.api.Property;

@AnalyzeClasses(packages = "com.example.backend", importOptions = ImportOption.OnlyIncludeTests.class)
class PropertyTestRulesTest {

    @ArchTest
    static final ArchRule propertiesUseAFixedSeed =
            methods().that().areAnnotatedWith(Property.class).should(haveAFixedSeed());

    private static ArchCondition<JavaMethod> haveAFixedSeed() {
        return new ArchCondition<>("fix the random seed, so that CI tries the same inputs every time") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                boolean fixed =
                        !method.getAnnotationOfType(Property.class).seed().isEmpty();
                events.add(new SimpleConditionEvent(method, fixed, method.getFullName() + " has no seed"));
            }
        };
    }
}
