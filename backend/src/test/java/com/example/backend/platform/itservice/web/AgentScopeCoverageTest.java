package com.example.backend.platform.itservice.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class AgentScopeCoverageTest extends ApiTest {

    private static final Map<String, String> REVIEWED_ID_PATHS = Map.ofEntries(
            Map.entry("/api/account-setup/{token}", "ログインの前に使うリンク。サービスに属さない"),
            Map.entry("/api/account/tokens/{id}", "自分の API トークンだけを消せる"),
            Map.entry("/api/alert-intake/{secret}", "監視ツールからの受け口。秘密の URL で連携を特定する"),
            Map.entry("/api/webhooks/{secret}", "外部からの受け口。秘密の URL で Webhook を特定する"),
            Map.entry("/api/alerts/{id}", "AlertDesk がアラートのサービスを AgentScope で確かめる"),
            Map.entry("/api/alerts/{id}/acknowledge", "AlertDesk がアラートのサービスを AgentScope で確かめる"),
            Map.entry("/api/alerts/{id}/close", "AlertDesk がアラートのサービスを AgentScope で確かめる"),
            Map.entry("/api/alerts/{id}/request", "AlertDesk がアラートのサービスを AgentScope で確かめる"),
            Map.entry("/api/announcements/{id}", "AnnouncementBoard が、責任者の主管部のサービスのお知らせでなければ見つからないにする"),
            Map.entry("/api/announcements/{id}/mail", "AnnouncementBoard が、責任者の主管部のサービスのお知らせでなければ見つからないにする"),
            Map.entry("/api/asset-types/{id}", "管理者だけ"),
            Map.entry("/api/assets/{id}", "資産はサービスに属さない"),
            Map.entry("/api/assets/{id}/requests", "AssetLinks が担当外のサービスの依頼を除く"),
            Map.entry("/api/assets/{id}/relations", "資産はサービスに属さない"),
            Map.entry("/api/assets/{id}/services", "資産とサービスはサービスに属さない"),
            Map.entry("/api/assets/{id}/impact", "資産とサービスはサービスに属さない"),
            Map.entry("/api/service-catalog/{id}/assets", "資産とサービスはサービスに属さない"),
            Map.entry("/api/assets/{id}/relations/{relationId}", "資産はサービスに属さない"),
            Map.entry("/api/attachments/{id}", "RequestAttachments が依頼のサービスを AgentScope で確かめる"),
            Map.entry("/api/attachments/{id}/preview", "RequestAttachments が依頼のサービスを AgentScope で確かめる"),
            Map.entry("/api/customer-companies/{id}", "管理者だけ"),
            Map.entry("/api/customer-companies/{id}/contracts", "管理者だけ"),
            Map.entry("/api/customer-companies/{id}/monthly-report", "管理者だけ"),
            Map.entry("/api/change-freezes/{id}", "管理者だけ"),
            Map.entry("/api/customer-companies/{id}/maintenance-windows", "管理者だけ"),
            Map.entry("/api/customer-companies/{id}/report", "CustomerReports が担当する顧客と担当するサービスの契約に絞る"),
            Map.entry("/api/contracts/{id}", "ContractBook が、責任者の主管部のサービスの契約でなければ見つからないにする"),
            Map.entry("/api/departments/{id}", "主管部はサービスに属さない。変えるのは管理者だけ"),
            Map.entry("/api/departments/{id}/calendar", "主管部はサービスに属さない。営業時間はスタッフに見せてよく、変えるのは管理者と責任者だけ"),
            Map.entry("/api/departments/{id}/documents", "主管部はサービスに属さない。DepartmentDocuments が所属者と管理者だけに見せる"),
            Map.entry(
                    "/api/departments/{id}/documents/{documentId}",
                    "主管部はサービスに属さない。DepartmentDocuments が所属者と管理者だけに見せ、変えるのは派遣・外部委託を除く所属者と管理者だけ"),
            Map.entry("/api/departments/{id}/teams", "主管部はサービスに属さない。チームの名前と所属者はスタッフに見せてよい"),
            Map.entry("/api/departments/{id}/on-call", "主管部はサービスに属さない。当番はスタッフに見せてよい"),
            Map.entry("/api/departments/{id}/escalation", "主管部はサービスに属さない。エスカレーションの手順はスタッフに見せてよい"),
            Map.entry("/api/contracts/{id}/terms", "ContractBook が、責任者の主管部のサービスの契約でなければ見つからないにする"),
            Map.entry("/api/service-catalog/{id}/contracts", "ContractBook が、責任者の主管部のサービスでなければ見つからないにする"),
            Map.entry("/api/organizations/{id}", "管理者だけ"),
            Map.entry("/api/organizations/{id}/company", "管理者だけ"),
            Map.entry(
                    "/api/organizations/{id}/invitations",
                    "CustomerInvitations が、主管部の責任者の契約先の組織でなければ見つからないにする"),
            Map.entry("/api/organizations/{id}/members", "管理者だけ"),
            Map.entry("/api/organizations/{id}/members/{userId}", "管理者だけ"),
            Map.entry("/api/request-keys/{givenKey}", "RequestMoves.currentKeyOf が今の依頼の担当と見える人を確かめる"),
            Map.entry("/api/queue/filters/{id}", "保存した人だけが変えられる。結果はキューが担当外を除く"),
            Map.entry("/api/service-catalog/{id}/tier", "管理者と主管部の責任者だけ"),
            Map.entry("/api/service-catalog/{id}/offering", "サービスのプランとオプションはサービスに属さない"),
            Map.entry("/api/service-catalog/{id}/plans", "管理者だけ"),
            Map.entry("/api/service-catalog/{id}/plan-order", "管理者だけ"),
            Map.entry("/api/service-catalog/{id}/options", "管理者だけ"),
            Map.entry("/api/service-plans/{id}", "管理者だけ"),
            Map.entry("/api/service-options/{id}", "管理者だけ"),
            Map.entry("/api/service-catalog/{id}/open-requests", "AffectedServices が担当外のサービスの依頼を除く"),
            Map.entry("/api/legal-holds/{id}", "管理者だけ"),
            Map.entry("/api/vendors/{id}", "委託先の一覧はサービスに属さず、変えるのは管理者だけ"),
            Map.entry("/api/teams/{id}", "管理者だけ"),
            Map.entry("/api/users/{id}", "管理者だけ"),
            Map.entry("/api/users/{id}/invitation", "管理者だけ"),
            Map.entry("/api/work-logs/{id}", "記録した人と管理者だけが変えられる"));

    private static final Pattern KEY_VARIABLE = Pattern.compile("\\{(key|itServiceKey|requestKey)}");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void everyEndpointNamedByAItServiceOrRequestKeyIsCheckedForTheAgentsItServices() {
        List<String> unchecked = mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream())
                .filter(path -> KEY_VARIABLE.matcher(path).find())
                .filter(path -> AgentScopeInterceptor.itServiceOf(KEY_VARIABLE
                                .matcher(path)
                                .replaceAll(path.startsWith("/api/requests/") ? "AB-1" : "AB"))
                        .isEmpty())
                .sorted()
                .toList();

        assertThat(unchecked).isEmpty();
    }

    @Test
    void everyEndpointNamedByAnotherIdIsReviewedForTheAgentsItServices() {
        Set<String> named = mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream())
                .filter(path ->
                        path.contains("{") && !KEY_VARIABLE.matcher(path).find())
                .collect(Collectors.toSet());

        assertThat(named).containsExactlyInAnyOrderElementsOf(REVIEWED_ID_PATHS.keySet());
    }
}
