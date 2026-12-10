package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.department.application.DepartmentLeads;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class StewardCoverageTest extends ApiTest {

    private static final Set<String> SETTINGS = Set.of("/api/services/{", "/api/departments/{", "/api/teams/{");

    private static final Map<String, String> REVIEWED_FOR_MEMBERS = Map.ofEntries(
            Map.entry("POST /api/services/{itServiceKey}/requests", "依頼を出すのは設定ではない"),
            Map.entry("POST /api/services/{itServiceKey}/requests/on-behalf", "代わりに依頼を出すのは設定ではない"),
            Map.entry("POST /api/services/{key}/articles", "記事を書くのは担当者の仕事"),
            Map.entry("PUT /api/services/{key}/articles/{id}", "記事を書くのは担当者の仕事"),
            Map.entry("DELETE /api/services/{key}/articles/{id}", "記事を書くのは担当者の仕事"),
            Map.entry("PUT /api/services/{key}/articles/{id}/thumbnail", "記事を書くのは担当者の仕事"),
            Map.entry("DELETE /api/services/{key}/articles/{id}/thumbnail", "記事を書くのは担当者の仕事"),
            Map.entry("PUT /api/services/{key}/articles/{id}/feedback", "記事の評価は読んだ人がする"),
            Map.entry("POST /api/departments/{id}/documents", "資料は所属者 (派遣・外部委託を除く) が置く。主管部の設定ではない"),
            Map.entry("DELETE /api/departments/{id}/documents/{documentId}", "資料は所属者 (派遣・外部委託を除く) が消す。主管部の設定ではない"),
            Map.entry("POST /api/services/{key}/reply-templates", "返信の定型文は担当者が作って使う"),
            Map.entry("PUT /api/services/{key}/reply-templates/{id}", "返信の定型文は担当者が作って使う"),
            Map.entry("DELETE /api/services/{key}/reply-templates/{id}", "返信の定型文は担当者が作って使う"),
            Map.entry("POST /api/services/{key}/files", "配布ファイルは担当者が登録し、公開の要否を責任者の承認で決める"),
            Map.entry(
                    "DELETE /api/services/{key}/files/{id}",
                    "配布ファイルを消せるのは登録した人と責任者・管理者だけ (ServiceFileLibrary.delete)"));

    private static final List<Class<? extends Annotation>> ACCESS =
            List.of(StaffOnly.class, SignedIn.class, MailGatewayOnly.class, Anyone.class);

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ArchitectureTest.ROOT);

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void everySettingOfAServiceOrDepartmentIsChangedOnlyByAdminsAndLeadsOrIsReviewed() {
        Set<String> openToMembers = new TreeSet<>();
        mappings.getHandlerMethods().forEach((info, handler) -> {
            for (String endpoint : changesToSettings(info)) {
                if (!checksTheLead(handler)) {
                    openToMembers.add(endpoint);
                }
            }
        });

        assertThat(openToMembers).isEqualTo(new TreeSet<>(REVIEWED_FOR_MEMBERS.keySet()));
    }

    private static Set<String> changesToSettings(RequestMappingInfo info) {
        Set<String> endpoints = new HashSet<>();
        for (RequestMethod verb : info.getMethodsCondition().getMethods()) {
            if (verb == RequestMethod.GET) {
                continue;
            }
            for (String pattern : info.getPatternValues()) {
                if (SETTINGS.stream().anyMatch(pattern::startsWith)) {
                    endpoints.add(verb + " " + pattern);
                }
            }
        }
        return endpoints;
    }

    private static boolean checksTheLead(HandlerMethod handler) {
        Method method = handler.getMethod();
        JavaMethod handlerMethod =
                CLASSES.get(handler.getBeanType()).getMethod(method.getName(), method.getParameterTypes());
        return reachesACheck(handlerMethod, new HashSet<>());
    }

    private static boolean reachesACheck(JavaCodeUnit unit, Set<JavaCodeUnit> seen) {
        if (!seen.add(unit)) {
            return false;
        }
        if (isAdminOnly(unit)) {
            return true;
        }
        return unit.getCallsFromSelf().stream()
                .flatMap(call -> call.getTarget().resolveMember().stream())
                .filter(target -> target.getOwner().getPackageName().startsWith(ArchitectureTest.ROOT))
                .anyMatch(target -> isLeadCheck(target) || reachesACheck(target, seen));
    }

    private static boolean isLeadCheck(JavaCodeUnit target) {
        return target.getName().equals("check")
                && (target.getOwner().isEquivalentTo(ItServiceStewards.class)
                        || target.getOwner().isEquivalentTo(DepartmentLeads.class));
    }

    private static boolean isAdminOnly(JavaCodeUnit unit) {
        if (unit.isAnnotatedWith(AdminOnly.class)) {
            return true;
        }
        boolean guardedItself = ACCESS.stream().anyMatch(unit::isAnnotatedWith);
        return !guardedItself && unit.getOwner().isAnnotatedWith(AdminOnly.class);
    }
}
