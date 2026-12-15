package com.example.backend;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.example.backend.integration.notification.application.Outbox;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.servicedesk.request.application.RequestLocks;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.shared.application.ClockConfiguration;
import com.google.errorprone.annotations.CheckReturnValue;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.AccessTarget;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.properties.CanBeAnnotated;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.dependencies.SliceAssignment;
import com.tngtech.archunit.library.dependencies.SliceIdentifier;
import java.lang.annotation.Annotation;
import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "com.example.backend";
    private static final String SHARED = "shared";

    private static final String WEB = "..web..";
    private static final String APPLICATION = "..application..";
    private static final String DOMAIN = "..domain..";
    private static final String INFRASTRUCTURE = "..infrastructure..";
    private static final int MAX_CLASSES_PER_FEATURE = 100;
    private static final String[] AI_TOOLS = {ROOT + ".integration.assistant..", ROOT + ".integration.mcp.."};

    @ArchTest
    static final ArchRule layersDependInward = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("Web")
            .definedBy(WEB)
            .layer("Application")
            .definedBy(APPLICATION)
            .layer("Domain")
            .definedBy(DOMAIN)
            .layer("Infrastructure")
            .definedBy(INFRASTRUCTURE)
            .whereLayer("Web")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("Infrastructure")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("Application")
            .mayOnlyBeAccessedByLayers("Web", "Infrastructure")
            .whereLayer("Domain")
            .mayOnlyBeAccessedByLayers("Web", "Application", "Infrastructure");

    @ArchTest
    static final ArchRule applicationResultsAreUsed = classes()
            .that()
            .resideInAPackage(APPLICATION)
            .should(liveInAPackageAnnotatedWith(CheckReturnValue.class))
            .because("an ignored result of a use case or a port hides a missed step");

    @ArchTest
    static final ArchRule domainIsPlainJava = noClasses()
            .that()
            .resideInAPackage(DOMAIN)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "jakarta.servlet..", "java.sql..", "javax.sql..")
            .because("the domain model must stay testable without Spring, HTTP or a database");

    @ArchTest
    static final ArchRule onlyWebUsesHttp = noClasses()
            .that()
            .resideOutsideOfPackage(WEB)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.web..", "org.springframework.http..", "jakarta.servlet..")
            .because("HTTP concerns belong to the web layer");

    @ArchTest
    static final ArchRule onlyInfrastructureUsesJdbc = noClasses()
            .that()
            .resideOutsideOfPackage(INFRASTRUCTURE)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.jdbc..", "java.sql..", "javax.sql..")
            .because("SQL access belongs to the infrastructure layer");

    @ArchTest
    static final ArchRule transactionsStartInApplication = noClasses()
            .that()
            .resideOutsideOfPackage(APPLICATION)
            .should()
            .beAnnotatedWith("org.springframework.transaction.annotation.Transactional")
            .orShould()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.transaction.annotation.Transactional")
            .because("use cases in the application layer own transaction boundaries");

    @ArchTest
    static final ArchRule useCasesDeclareWhoMayCallThem = methods()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage(APPLICATION)
            .and()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(Service.class)
            .and()
            .arePublic()
            .should(beGuardedByAnAccessAnnotation())
            .because("authorization is decided in the application layer, so every use case must say who may call it"
                    + " with @AdminOnly, @StaffOnly, @SignedIn, @MailGatewayOnly or @Anyone");

    @ArchTest
    static final ArchRule scheduledJobsRunOnTokyoTime = methods()
            .that()
            .areAnnotatedWith(Scheduled.class)
            .should(new ArchCondition<JavaMethod>("run on Tokyo time") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    String zone = method.getAnnotationOfType(Scheduled.class).zone();
                    events.add(new SimpleConditionEvent(
                            method,
                            zone.equals(BusinessCalendar.standard().zone().getId()),
                            method.getFullName() + " runs in zone '" + zone + "'"));
                }
            })
            .because("a cron like 3:30 means 3:30 in Tokyo, which the manual promises, not the server's own zone");

    @ArchTest
    static final ArchRule servicesAreCalledThroughTheirPublicMethods = methods()
            .that()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(Service.class)
            .and()
            .areNotPublic()
            .should(onlyBeCalledByTheirOwnClass())
            .because("other beans hold the Spring proxy of a @Service, which does not forward non-public calls,"
                    + " so move shared logic into a @Component");

    @ArchTest
    static final ArchRule webCallsOnlyGuardedUseCases = noClasses()
            .that()
            .resideInAPackage(WEB)
            .should()
            .dependOnClassesThat(JavaClass.Predicates.resideInAPackage(APPLICATION)
                    .and(CanBeAnnotated.Predicates.annotatedWith(Component.class)))
            .because("a @Component in the application layer has no access annotation, so a controller that called it"
                    + " would skip the authorization of the @Service use cases");

    @ArchTest
    static final ArchRule aiToolsReadOtherFeaturesAsTheAsker = noClasses()
            .that()
            .resideInAnyPackage(AI_TOOLS)
            .should()
            .dependOnClassesThat(JavaClass.Predicates.resideInAPackage(APPLICATION)
                    .and(JavaClass.Predicates.resideOutsideOfPackages(AI_TOOLS))
                    .and(JavaClass.Predicates.resideOutsideOfPackage(ROOT + ".shared.."))
                    .and(JavaClass.Predicates.INTERFACES.or(CanBeAnnotated.Predicates.annotatedWith(Component.class))))
            .because("the AI assistant and the MCP tools must read other features through the guarded @Service use"
                    + " cases as the person who asked, not through ports or components that skip the screen's checks");

    @ArchTest
    static final ArchRule accessRulesAreSpelledOutOnce = noClasses()
            .that()
            .resideOutsideOfPackage(ROOT + ".shared.application..")
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(PreAuthorize.class.getName())
            .because(
                    "use @AdminOnly, @StaffOnly, @SignedIn, @MailGatewayOnly or @Anyone so each access rule is written in one place");

    @ArchTest
    static final ArchRule requestsAreLockedThroughRequestLocks = noClasses()
            .that()
            .doNotHaveFullyQualifiedName(RequestLocks.class.getName())
            .should()
            .callMethod(ServiceRequests.class, "lock", Set.class)
            .because("RequestLocks remembers which requests the transaction locked, so that a status change can refuse"
                    + " to run on a request that nobody locked (docs/architecture.md, the concurrency of requests)");

    @ArchTest
    static final ArchRule controllersLiveInWeb = classes()
            .that()
            .areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .or()
            .areAnnotatedWith("org.springframework.stereotype.Controller")
            .should()
            .resideInAPackage(WEB)
            .andShould()
            .haveSimpleNameEndingWith("Controller");

    @ArchTest
    static final ArchRule repositoriesLiveInInfrastructure = classes()
            .that()
            .areAnnotatedWith("org.springframework.stereotype.Repository")
            .should()
            .resideInAPackage(INFRASTRUCTURE);

    @ArchTest
    static final ArchRule featuresLiveInAGroup = classes()
            .that()
            .resideOutsideOfPackages(ROOT, ROOT + ".shared..")
            .should()
            .resideInAnyPackage(
                    ROOT + ".*.*.web..",
                    ROOT + ".*.*.application..",
                    ROOT + ".*.*.domain..",
                    ROOT + ".*.*.infrastructure..")
            .because("a feature belongs to a group of related features and splits its code into layers");

    @ArchTest
    static final ArchRule groupsAreFreeOfCycles =
            slices().matching(ROOT + ".(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule featuresAreFreeOfCycles = slices().assignedFrom(new SliceAssignment() {
                @Override
                public SliceIdentifier getIdentifierOf(JavaClass javaClass) {
                    return featureOf(javaClass).map(SliceIdentifier::of).orElseGet(SliceIdentifier::ignore);
                }

                @Override
                public String getDescription() {
                    return "features";
                }
            })
            .should()
            .beFreeOfCycles();

    @ArchTest
    static final ArchRule featuresTalkThroughApplicationOrDomain = classes()
            .that()
            .resideInAnyPackage(WEB, INFRASTRUCTURE)
            .should(onlyBeAccessedFromTheirOwnFeature())
            .because("another feature may use only the application and domain layers of a feature");

    @ArchTest
    static final ArchRule featuresStaySmall = classes()
            .that()
            .areTopLevelClasses()
            .and()
            .doNotHaveSimpleName("package-info")
            .should(belongToAFeatureOfAtMost(MAX_CLASSES_PER_FEATURE))
            .because("a feature that keeps growing hides several features, so split it before it passes the limit");

    @ArchTest
    static final ArchRule sharedDependsOnNoFeature = noClasses()
            .that()
            .resideInAPackage(ROOT + ".shared..")
            .should(dependOnAFeatureOtherThanShared())
            .because("shared code is reused by every feature, so it cannot know about any of them");

    @ArchTest
    static final ArchRule noFieldInjection = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule noStandardStreams = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule noGenericExceptions = NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @ArchTest
    static final ArchRule noJavaUtilLogging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

    @ArchTest
    static final ArchRule noLegacyDateTypes = noClasses()
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.util.Date")
            .orShould()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.util.Calendar")
            .orShould()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.sql.Timestamp")
            .because("use java.time types");

    @ArchTest
    static final ArchRule timeComesFromTheClock = noClasses()
            .that()
            .doNotHaveFullyQualifiedName(ClockConfiguration.class.getName())
            .should(readTheSystemClock())
            .because("a test can set the time only through the Clock bean, so code must not read the system clock");

    @ArchTest
    static final ArchRule mailIsQueuedWithTheChangeThatCausedIt = methods()
            .that()
            .areAnnotatedWith(TransactionalEventListener.class)
            .and()
            .areDeclaredInClassesThat(dependOn(Outbox.class))
            .should(listenBeforeTheCommit())
            .because("a mail queued after the commit is lost when the process stops in between");

    @ArchTest
    static final ArchRule noPublicFieldsOutsideConstants =
            noClasses().should(havePublicMutableFields()).because("expose state through methods or records");

    private static DescribedPredicate<JavaClass> dependOn(Class<?> target) {
        return DescribedPredicate.describe(
                "depend on " + target.getSimpleName(),
                javaClass -> javaClass.getDirectDependenciesFromSelf().stream()
                        .anyMatch(dependency -> dependency.getTargetClass().isEquivalentTo(target)));
    }

    private static ArchCondition<JavaMethod> listenBeforeTheCommit() {
        return new ArchCondition<>("listen before the commit") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                boolean before = method.getAnnotationOfType(TransactionalEventListener.class)
                                .phase()
                        == TransactionPhase.BEFORE_COMMIT;
                events.add(new SimpleConditionEvent(method, before, method.getFullName()));
            }
        };
    }

    private static Optional<String> featureOf(JavaClass javaClass) {
        String pkg = javaClass.getPackageName();
        if (!pkg.startsWith(ROOT + ".")) {
            return Optional.empty();
        }
        String[] segments = pkg.substring(ROOT.length() + 1).split("\\.", -1);
        if (segments[0].equals(SHARED) || segments.length < 2) {
            return Optional.of(segments[0]);
        }
        return Optional.of(segments[0] + "." + segments[1]);
    }

    private static ArchCondition<JavaClass> readTheSystemClock() {
        return new ArchCondition<>("read the system clock") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                origin.getMethodCallsFromSelf().stream()
                        .filter(call -> readsTheSystemClock(call.getTarget()))
                        .forEach(call -> events.add(SimpleConditionEvent.satisfied(call, call.getDescription())));
            }
        };
    }

    private static boolean readsTheSystemClock(AccessTarget.MethodCallTarget target) {
        String owner = target.getOwner().getName();
        String name = target.getName();
        List<String> parameters =
                target.getRawParameterTypes().stream().map(JavaClass::getName).toList();
        boolean now = owner.startsWith("java.time.")
                && name.equals("now")
                && !parameters.equals(List.of(Clock.class.getName()));
        boolean systemClock = owner.equals(Clock.class.getName()) && name.startsWith("system");
        boolean systemTime = owner.equals(System.class.getName()) && name.equals("currentTimeMillis");
        return now || systemClock || systemTime;
    }

    private static ArchCondition<JavaClass> onlyBeAccessedFromTheirOwnFeature() {
        return new ArchCondition<>("only be accessed from their own feature") {
            @Override
            public void check(JavaClass target, ConditionEvents events) {
                Optional<String> targetFeature = featureOf(target);
                target.getDirectDependenciesToSelf().forEach(dependency -> {
                    Optional<String> originFeature = featureOf(dependency.getOriginClass());
                    if (originFeature.isPresent() && !originFeature.equals(targetFeature)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                });
            }
        };
    }

    private static ArchCondition<JavaClass> belongToAFeatureOfAtMost(int limit) {
        return new ArchCondition<>("belong to a feature of at most " + limit + " classes") {
            private final Map<String, Integer> classesPerFeature = new HashMap<>();

            @Override
            public void init(Collection<JavaClass> allObjectsToTest) {
                classesPerFeature.clear();
            }

            @Override
            public void check(JavaClass item, ConditionEvents events) {
                featureOf(item).ifPresent(feature -> classesPerFeature.merge(feature, 1, Integer::sum));
            }

            @Override
            public void finish(ConditionEvents events) {
                classesPerFeature.forEach((feature, count) -> events.add(new SimpleConditionEvent(
                        feature,
                        count <= limit,
                        feature + " has " + count + " classes, more than " + limit + "; split it into features")));
            }
        };
    }

    private static ArchCondition<JavaClass> dependOnAFeatureOtherThanShared() {
        return new ArchCondition<>("depend on a feature package") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                origin.getDirectDependenciesFromSelf().forEach(dependency -> {
                    Optional<String> feature = featureOf(dependency.getTargetClass());
                    if (feature.isPresent() && !feature.get().equals(SHARED)) {
                        events.add(SimpleConditionEvent.satisfied(dependency, dependency.getDescription()));
                    }
                });
            }
        };
    }

    private static ArchCondition<JavaMethod> beGuardedByAnAccessAnnotation() {
        return new ArchCondition<>("be guarded by an access annotation") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                boolean guarded = method.isMetaAnnotatedWith(PreAuthorize.class)
                        || method.getOwner().isMetaAnnotatedWith(PreAuthorize.class);
                if (!guarded) {
                    events.add(
                            SimpleConditionEvent.violated(method, method.getFullName() + " has no access annotation"));
                }
            }
        };
    }

    private static ArchCondition<JavaMethod> onlyBeCalledByTheirOwnClass() {
        return new ArchCondition<>("only be called by their own class") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                method.getCallsOfSelf().stream()
                        .filter(call -> !call.getOriginOwner().equals(method.getOwner()))
                        .forEach(call -> events.add(SimpleConditionEvent.violated(call, call.getDescription())));
            }
        };
    }

    private static ArchCondition<JavaClass> havePublicMutableFields() {
        return new ArchCondition<>("have public non-final fields") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                javaClass.getFields().stream()
                        .filter(field -> field.getModifiers().contains(JavaModifier.PUBLIC))
                        .filter(field -> !field.getModifiers().contains(JavaModifier.FINAL))
                        .forEach(field -> events.add(SimpleConditionEvent.satisfied(field, field.getDescription())));
            }
        };
    }

    private static ArchCondition<JavaClass> liveInAPackageAnnotatedWith(Class<? extends Annotation> annotation) {
        return new ArchCondition<>("live in a package annotated with @" + annotation.getSimpleName()) {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                boolean annotated = item.getPackage().isAnnotatedWith(annotation);
                events.add(new SimpleConditionEvent(
                        item,
                        annotated,
                        item.getPackageName() + " is not annotated with @" + annotation.getSimpleName()));
            }
        };
    }
}
