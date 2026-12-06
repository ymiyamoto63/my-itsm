package com.example.backend;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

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
class TestRulesTest {

    @ArchTest
    static final ArchRule propertiesUseAFixedSeed =
            methods().that().areAnnotatedWith(Property.class).should(haveAFixedSeed());

    @ArchTest
    static final ArchRule architectureRulesCheckSomething = noClasses()
            .should()
            .callMethodWhere(target(name("allowEmptyShould")))
            .because("a rule that may match no class passes unnoticed once a package is renamed");

    @ArchTest
    static final ArchRule testsAreNeverSkipped = noClasses()
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.junit.jupiter.api.Assumptions")
            .orShould()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.junit.jupiter.api.Disabled")
            .orShould()
            .dependOnClassesThat()
            .resideInAPackage("org.junit.jupiter.api.condition..")
            .because("a skipped test reports success without checking anything");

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
