package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.organization.EndpointSweep.Endpoint;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class AnonymousSweepTest extends ApiTest {

    private static final Map<String, String> REVIEWED_FOR_ANYONE = Map.ofEntries(
            Map.entry("GET /api/account-setup/{token}", "1 回だけ使える期限付きのトークンが有効かと、そのアドレスだけを返す"),
            Map.entry("POST /api/account-setup/{token}", "1 回だけ使える期限付きのトークンでパスワードを決める"),
            Map.entry("POST /api/alert-intake/{secret}", "監視ツールからの受け口。推測できない秘密の URL で連携を特定する"),
            Map.entry("POST /api/webhooks/{secret}", "外部からの受け口。推測できない秘密の URL で Webhook を特定する"),
            Map.entry("GET /api/auth/me", "ログインしていないことを返すだけ"),
            Map.entry("GET /api/branding", "ログインの画面に出す名前と色"),
            Map.entry("GET /api/branding/logo", "ログインの画面に出すロゴ"),
            Map.entry("GET /api/sign-up", "登録を受け付けているかだけを返す"),
            Map.entry("POST /api/sign-up", "お客様の登録。アドレスの有無を答えない"),
            Map.entry("GET /.well-known/oauth-authorization-server", "MCP のクライアントに認可サーバーの入口を示すだけ"),
            Map.entry("GET /.well-known/oauth-protected-resource", "MCP のクライアントに認可サーバーの場所を示すだけ"),
            Map.entry("GET /.well-known/oauth-protected-resource/api/mcp", "MCP のクライアントに認可サーバーの場所を示すだけ"),
            Map.entry("POST /api/oauth/clients", "MCP のクライアントの登録。何の権限も渡さない"),
            Map.entry("POST /api/oauth/token", "1 回だけ使える 5 分の認可コードを、PKCE の検証子と合うときだけ API トークンと交換する"),
            Map.entry("POST /api/password-reset", "再設定のメールを送る。アドレスの有無を答えない"),
            Map.entry("GET /error", "Spring のエラーの画面。データを返さない"));

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    @Requirement(id = "I6", value = "ログインしていない人には、確かめて許した口のほかは、すべての API がログインを求める")
    void everyEndpointButTheReviewedOnesAsksPeopleToSignIn() {
        Set<String> open = new TreeSet<>();
        for (Endpoint endpoint : EndpointSweep.endpoints(
                mappings, (name, before) -> UUID.randomUUID().toString())) {
            MvcTestResult result = EndpointSweep.call(mvc, endpoint, anonymous());
            if (result.getResponse().getStatus() != HttpStatus.UNAUTHORIZED.value()) {
                open.add(endpoint.verb() + " " + endpoint.pattern());
            }
        }

        assertThat(open).isEqualTo(new TreeSet<>(REVIEWED_FOR_ANYONE.keySet()));
    }
}
