package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.properties.CanBeAnnotated;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.annotation.Annotation;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Service;

class CustomerReachableUseCasesTest {

    private static final List<Class<? extends Annotation>> ACCESS_ANNOTATIONS =
            List.of(AdminOnly.class, StaffOnly.class, SignedIn.class, MailGatewayOnly.class, Anyone.class);

    private static final Map<String, String> REVIEWED_FOR_ANYONE = Map.ofEntries(
            Map.entry("AlertIntake.receive", "監視ツールからの受け口。推測できない秘密の URL で連携を特定する"),
            Map.entry("AttemptLimits.admit", "試行の数を数えて上限なら断る。アドレスの有無を答えない"),
            Map.entry("AttemptLimits.forget", "ログインに成功した後に、そのアカウントの失敗を消す"),
            Map.entry("ApiTokenSignIn.authenticate", "API トークンでのログイン。ハッシュで突き合わせ、取り消されていないこと・期限・範囲・利用者が有効なことを確かめる"),
            Map.entry("ClientRegistration.register", "MCP のクライアントの登録。戻り先は https か手元のアドレスに限り、何の権限も渡さない"),
            Map.entry("PasswordSetup.complete", "1 回だけ使える期限付きのトークンでパスワードを決める"),
            Map.entry("PasswordSetup.find", "トークンが有効かと、そのアカウントのアドレスだけを返す"),
            Map.entry("PasswordSetup.requestReset", "再設定のメールを送る。アドレスの有無を答えない"),
            Map.entry("ServiceDeskBranding.current", "ログインの画面に出す名前と色"),
            Map.entry("ServiceDeskBranding.logo", "ログインの画面に出すロゴ"),
            Map.entry("TokenExchange.redeem", "1 回だけ使える 5 分の認可コードを、発行したクライアント・戻り先・PKCE の検証子が合うときだけ交換する"),
            Map.entry("WebhookIntake.receive", "外部からの受け口。推測できない秘密の URL で Webhook を特定する"));

    private static final Map<String, String> REVIEWED_FOR_SIGNED_IN = Map.ofEntries(
            Map.entry("AccountSettings.changePassword", "自分のパスワードだけ"),
            Map.entry("AccountSettings.rename", "自分の表示名だけ"),
            Map.entry("AgentScope.handles", "渡した人がサービスを扱うかを返すだけ"),
            Map.entry(
                    "AnnouncementBoard.shownNow", "サービスのお知らせは getItServiceFor で、お客様が使えるサービスに限り、見せる顧客が決まっていればそのメンバーに限る"),
            Map.entry("AnnouncementBoard.statusPage", "サービスは listItServicesFor で、お客様が使えるサービスに限り、お知らせは見せる顧客のメンバーに限る"),
            Map.entry("AppAuthorizations.approve", "自分の API トークンを、自分が許したアプリにだけ渡す"),
            Map.entry("AppAuthorizations.check", "登録したクライアントの名前だけ"),
            Map.entry("AppAuthorizations.deny", "登録した戻り先に断ったことだけを返す"),
            Map.entry("ApiTokenSettings.issue", "自分のトークンだけ"),
            Map.entry("ApiTokenSettings.list", "自分のトークンだけ"),
            Map.entry("ApiTokenSettings.revoke", "自分のトークンだけ"),
            Map.entry("ApprovalDesk.awaiting", "自分が承認者の依頼だけ"),
            Map.entry("ApprovalDesk.decide", "RequestPortal.get で見える依頼のうち、自分が承認者のものだけ"),
            Map.entry("CustomerOrganizations.mine", "自分が属する組織だけ"),
            Map.entry("CustomerOrganizations.myCompanies", "自分が属する会社だけ"),
            Map.entry("HelpCenter.search", "listItServicesFor と KnowledgeBase.search で、使えるサービスの公開した記事だけ"),
            Map.entry(
                    "ItServiceAdministration.departmentPortals",
                    "主管部のポータルの URL だけ (名前や所属者は返さない)。画面へは見せてよいサービスの応答に付けて返す"),
            Map.entry("ItServiceAdministration.getItServiceFor", "お客様は契約などで使えるサービスだけ"),
            Map.entry("ItServiceAdministration.getRequestTypeFor", "getItServiceFor に加え、お客様に出さないリクエストタイプを除く"),
            Map.entry("ItServiceAdministration.listItServicesFor", "お客様は使えるサービス、エージェントは扱うサービスだけ"),
            Map.entry("ItServiceAdministration.listRequestTypesFor", "getRequestTypeFor と同じ絞り込み"),
            Map.entry("ItServiceAdministration.manages", "自分がサービスを管理するかを返すだけ"),
            Map.entry("ItServiceReach.sharableBy", "getItServiceFor に加え、自分が属する組織と会社だけ"),
            Map.entry("AssistantReplies.answer", "prepare で作った会話だけ。ツールは自分として HelpCenter・RequestPortal を呼ぶ"),
            Map.entry(
                    "AssistantReplies.prepare",
                    "画面の文脈は RequestPortal.get と KnowledgeBase.read で見えるものだけ。社内メモと添付はスタッフだけ"),
            Map.entry("AssistantSettings.status", "使えるかと接続しているかだけ"),
            Map.entry("CustomerAssets.mine", "自分が入っている組織と、その顧客企業の資産と、自分が利用者の資産だけ"),
            Map.entry("KnowledgeBase.rate", "read で見える記事だけ"),
            Map.entry("KnowledgeBase.read", "getItServiceFor に加え、お客様は公開した記事だけ"),
            Map.entry("KnowledgeBase.search", "read と同じ絞り込み"),
            Map.entry("KnowledgeBase.suggest", "getItServiceFor に加え、公開した記事だけ"),
            Map.entry("KnowledgeBase.thumbnail", "read で見える記事だけ"),
            Map.entry("MyContracts.of", "自分に当たる契約だけ"),
            Map.entry("CustomerReports.mine", "自分に当たる契約の件数と達成率だけで、依頼の中身やほかのお客様の名前は返さない"),
            Map.entry("RequestPeople.add", "RequestPortal.get で見える依頼のうち、報告者かスタッフだけ。アカウントの無いアドレスは報告者の会社のドメインだけ"),
            Map.entry("RequestPeople.list", "RequestPortal.get で見える依頼の関係者だけ"),
            Map.entry("RequestPeople.removeAccount", "RequestPortal.get で見える依頼。ほかの人を外すのは報告者かスタッフだけ"),
            Map.entry("RequestPeople.removeAddress", "RequestPortal.get で見える依頼のうち、報告者かスタッフだけ"),
            Map.entry("RequestAttachments.download", "アップロードした本人か、RequestPortal で見える依頼とコメントの添付だけ"),
            Map.entry("RequestAttachments.ofRequest", "RequestPortal.get で見える依頼だけ"),
            Map.entry("RequestAttachments.preview", "download と同じ絞り込み"),
            Map.entry("RequestAttachments.upload", "まだ依頼に付けていない自分の添付として保存する"),
            Map.entry("RequestMoves.currentKeyOf", "移した先の依頼が RequestPortal で見えるときだけ"),
            Map.entry("RequestPortal.activity", "get で見える依頼の、お客様に見せる活動だけ"),
            Map.entry("RequestPortal.assetsOf", "get で見える依頼の資産のうち、CustomerAssets.mine に入るものだけ"),
            Map.entry("RequestPortal.get", "ServiceRequest.isVisibleTo (報告者・参加者・組織の共有・承認者・スタッフ)"),
            Map.entry("RequestPortal.listMine", "findVisibleToCustomer が get と同じ範囲に絞る"),
            Map.entry("RequestPortal.reopen", "get で見える依頼のうち、mayTake で許した人だけ"),
            Map.entry("RequestPortal.reply", "get で見える依頼のうち、mayTake で許した人だけ"),
            Map.entry("RequestPortal.resolve", "get で見える依頼のうち、mayTake で許した人だけ"),
            Map.entry("RequestPortal.share", "get で見える依頼の報告者だけ。共有先は自分の組織と会社だけ"),
            Map.entry(
                    "RequestPortal.submit",
                    "getRequestTypeFor で使えるリクエストタイプだけ。共有先は自分の組織と会社だけ。資産は CustomerAssets.mine のものだけ"),
            Map.entry("RequestUpdates.watch", "RequestWatchers が見える依頼の変更だけを送る"),
            Map.entry("SatisfactionSurvey.of", "RequestPortal.get で見える依頼。お客様は報告者だけ"),
            Map.entry("SatisfactionSurvey.rate", "RequestPortal.get で見える依頼の報告者だけ"),
            Map.entry("ServiceFileLibrary.download", "list と同じ絞り込み。お客様は公開中で期限内の、公開範囲に入るファイルだけ"),
            Map.entry("ServiceFileLibrary.preview", "download と同じ絞り込みのうえ、ブラウザで安全に表示できる形式だけ"),
            Map.entry(
                    "ServiceFileLibrary.list",
                    "ServiceFile.isShownTo で、お客様は公開中で期限内の、公開範囲 (Reader) に入るファイルだけ。登録した人と承認の依頼は返さない"));

    private static final List<JavaMethod> USE_CASES = new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages(ArchitectureTest.ROOT)
                    .stream()
                    .filter(owner -> owner.getPackageName().contains(".application"))
                    .filter(owner -> owner.isAnnotatedWith(Service.class))
                    .flatMap(owner -> owner.getMethods().stream())
                    .filter(method -> method.getModifiers().contains(JavaModifier.PUBLIC))
                    .filter(method -> !method.getModifiers().contains(JavaModifier.SYNTHETIC))
                    .toList();

    @Test
    void everyUseCaseOpenToPeopleWhoAreNotSignedInIsReviewed() {
        assertThat(useCasesGuardedBy(Anyone.class)).isEqualTo(new TreeSet<>(REVIEWED_FOR_ANYONE.keySet()));
    }

    @Test
    void everyUseCaseOpenToCustomersIsReviewedForWhatTheyMaySee() {
        assertThat(useCasesGuardedBy(SignedIn.class)).isEqualTo(new TreeSet<>(REVIEWED_FOR_SIGNED_IN.keySet()));
    }

    private static Set<String> useCasesGuardedBy(Class<? extends Annotation> guard) {
        Set<String> names = new TreeSet<>();
        for (JavaMethod method : USE_CASES) {
            if (guardOf(method).equals(Optional.of(guard)) && isEntryPoint(method)) {
                names.add(method.getOwner().getSimpleName() + "." + method.getName());
            }
        }
        return names;
    }

    private static boolean isEntryPoint(JavaMethod method) {
        return Stream.concat(Stream.of(method), portsOf(method))
                .flatMap(callee -> callee.getCallsOfSelf().stream())
                .anyMatch(call -> !call.getOriginOwner().getPackageName().contains(".application"));
    }

    private static Stream<JavaMethod> portsOf(JavaMethod method) {
        String[] parameters =
                method.getRawParameterTypes().stream().map(JavaClass::getName).toArray(String[]::new);
        return method.getOwner().getAllRawInterfaces().stream()
                .flatMap(port -> port.tryGetMethod(method.getName(), parameters).stream());
    }

    private static Optional<Class<? extends Annotation>> guardOf(JavaMethod method) {
        return declaredGuard(method).or(() -> declaredGuard(method.getOwner()));
    }

    private static Optional<Class<? extends Annotation>> declaredGuard(CanBeAnnotated element) {
        return ACCESS_ANNOTATIONS.stream().filter(element::isAnnotatedWith).findFirst();
    }
}
