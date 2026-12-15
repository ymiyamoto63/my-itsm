package com.example.backend.servicedesk.stafffield;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.itservice.domain.FieldValue;
import com.example.backend.servicedesk.stafffield.application.StaffFieldBook;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class StaffFieldApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("staffield.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("staffield.agent@example.com", "担当 花子", "AGENT");
        alice = signedIn("staffield.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "SF" + RUNS.incrementAndGet();
        typeId = createItService(itServiceKey);
    }

    @Test
    @Requirement(id = "R69-0-116", value = "管理者はサービスのスタッフ用の項目を並べて決め、変更は監査ログに残る")
    void adminsDefineStaffFieldsAndTheChangesAreAudited() {
        assertThat(replace(List.of(
                        field(null, " 契約番号 ", "SHORT_TEXT", List.of()),
                        field(null, "影響度", "SELECT", List.of("高", " 低 ")))))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(
                        Map.of("label", "契約番号", "kind", "SHORT_TEXT", "options", List.of()),
                        Map.of("label", "影響度", "kind", "SELECT", "options", List.of("高", "低")))));
        String contract = read(get(fieldsPath(), agent), "$[0].id");
        String impact = read(get(fieldsPath(), agent), "$[1].id");

        assertThat(replace(List.of(
                        field(impact, "契約番号", "SELECT", List.of("高", "低")),
                        field(contract, "影響度", "SHORT_TEXT", List.of()))))
                .hasStatusOk();
        assertThat(readAll(get(fieldsPath(), agent), "$[*].id")).containsExactly(impact, contract);
        assertThat(replace(List.of(field(contract, "メモ", "LONG_TEXT", List.of()))))
                .hasStatusOk();
        assertThat(replace(List.of(field(contract, "メモ", "LONG_TEXT", List.of()))))
                .hasStatusOk();
        assertThat(readAll(get(fieldsPath(), agent), "$[*].label")).containsExactly("メモ");

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        String mine = "$.entries[?(@.subject == '" + itServiceKey + "' && @.action == 'STAFF_FIELDS_CHANGED')]";
        assertThat(JsonPath.<List<Map<String, String>>>read(body(log), mine + ".changes[*]"))
                .containsExactly(
                        Map.of("field", "staffFields", "before", "契約番号（選択肢: 高 / 低）、影響度（短いテキスト）", "after", "メモ（長いテキスト）"),
                        Map.of(
                                "field",
                                "staffFields",
                                "before",
                                "契約番号（短いテキスト）、影響度（選択肢: 高 / 低）",
                                "after",
                                "契約番号（選択肢: 高 / 低）、影響度（短いテキスト）"),
                        Map.of("field", "staffFields", "before", "", "after", "契約番号（短いテキスト）、影響度（選択肢: 高 / 低）"));
    }

    @Test
    @Requirement(id = "R69-0-117", value = "スタッフ用の項目は 1 つのサービスに 20 件までで名前は重ならず、選択肢の項目には選択肢が要り、決められるのは管理者だけ")
    void staffFieldsHaveLimitsAndOnlyAdminsChangeThem() {
        List<Map<String, Object>> tooMany = IntStream.rangeClosed(0, StaffFieldBook.MAX_FIELDS)
                .mapToObj(n -> field(null, "項目" + n, "SHORT_TEXT", List.of()))
                .toList();
        assertThat(replace(tooMany)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(replace(tooMany.subList(0, StaffFieldBook.MAX_FIELDS))).hasStatusOk();
        assertThat(replace(List.of(
                        field(null, "同じ", "SHORT_TEXT", List.of()), field(null, " 同じ", "LONG_TEXT", List.of()))))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(replace(List.of(field(null, "選択", "SELECT", List.of())))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(replace(List.of(field(null, "", "SHORT_TEXT", List.of())))).hasStatus(HttpStatus.BAD_REQUEST);

        createItService(itServiceKey + "X");
        assertThat(put(
                        "/api/services/" + itServiceKey + "X/staff-fields",
                        Map.of("fields", List.of(field(null, "外", "SHORT_TEXT", List.of()))),
                        admin))
                .hasStatusOk();
        String foreign = read(get("/api/services/" + itServiceKey + "X/staff-fields", agent), "$[0].id");
        assertThat(replace(List.of(field(foreign, "外", "SHORT_TEXT", List.of()))))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(fieldsPath(), agent), "$[*].label")).hasSize(StaffFieldBook.MAX_FIELDS);

        assertThat(put(fieldsPath(), Map.of("fields", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(fieldsPath(), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/NOPE/staff-fields", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-119", value = "スタッフ用の項目は日付・数値・チェックボックス・有効なエージェントか管理者を値に取り、形に合わない値は入れられない")
    void staffFieldsTakeDatesNumbersAndCheckboxes() {
        replace(List.of(
                field(null, "期限", "DATE", List.of()),
                field(null, "台数", "NUMBER", List.of()),
                field(null, "確認済み", "CHECKBOX", List.of())));
        String due = read(get(fieldsPath(), agent), "$[0].id");
        String count = read(get(fieldsPath(), agent), "$[1].id");
        String checked = read(get(fieldsPath(), agent), "$[2].id");
        String key = submit();

        assertThat(answer(key, due, "2026-12-24", agent)).hasStatusOk();
        assertThat(answer(key, count, "1,000", agent)).hasStatusOk();
        assertThat(answer(key, checked, "true", agent)).hasStatusOk();
        assertThat(readAll(get(answersPath(key), agent), "$[*].value")).containsExactly("2026-12-24", "1000", "true");
        assertThat(answer(key, due, "12月24日", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer(key, count, "たくさん", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer(key, checked, "false", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(fieldsPath(), agent), "$[*].kind")).containsExactly("DATE", "NUMBER", "CHECKBOX");
    }

    @Test
    @Requirement(id = "R69-0-118", value = "エージェントは依頼の画面でスタッフ用の項目に値を入れ、お客様にはその項目も値も見せない")
    void agentsFillInStaffFieldsThatCustomersNeverSee() {
        replace(List.of(
                field(null, "契約番号", "SHORT_TEXT", List.of()),
                field(null, "影響度", "SELECT", List.of("高", "低")),
                field(null, "メモ", "LONG_TEXT", List.of())));
        String contract = read(get(fieldsPath(), agent), "$[0].id");
        String impact = read(get(fieldsPath(), agent), "$[1].id");
        String memo = read(get(fieldsPath(), agent), "$[2].id");
        String key = submit();

        assertThat(answer(key, contract, "  C-100  ", agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of("id", contract, "label", "契約番号", "value", "C-100")));
        assertThat(answer(key, impact, "低", agent)).hasStatusOk();
        assertThat(answer(key, memo, "a".repeat(FieldValue.LONG_TEXT_LIMIT), agent))
                .hasStatusOk();
        assertThat(readAll(get(answersPath(key), agent), "$[*].value"))
                .containsExactly("C-100", "低", "a".repeat(FieldValue.LONG_TEXT_LIMIT));

        assertThat(answer(key, memo, "a".repeat(FieldValue.LONG_TEXT_LIMIT + 1), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer(key, contract, "a".repeat(FieldValue.SHORT_TEXT_LIMIT + 1), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer(key, contract, "a".repeat(FieldValue.SHORT_TEXT_LIMIT), agent))
                .hasStatusOk();
        assertThat(answer(key, impact, "中", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer(key, contract, " ", agent)).hasStatusOk();
        assertThat(answer(key, impact, "", agent)).hasStatusOk();
        assertThat(readAll(get(answersPath(key), agent), "$[*].value"))
                .containsExactly("", "", "a".repeat(FieldValue.LONG_TEXT_LIMIT));

        assertThat(answer(key, contract, "C-1", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(answersPath(key), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(body(get("/api/requests/" + key, alice))).doesNotContain("staff", "C-1");
        assertThat(get(answersPath(itServiceKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);

        createItService(itServiceKey + "Y");
        put(
                "/api/services/" + itServiceKey + "Y/staff-fields",
                Map.of("fields", List.of(field(null, "外", "SHORT_TEXT", List.of()))),
                admin);
        String foreign = read(get("/api/services/" + itServiceKey + "Y/staff-fields", agent), "$[0].id");
        assertThat(answer(key, foreign, "x", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-120", value = "スタッフ用の項目の形や選択肢を変えると、合わなくなった値は消える")
    void changingAFieldDropsTheValuesItNoLongerAllows() {
        replace(List.of(field(null, "影響度", "SELECT", List.of("高", "低")), field(null, "契約番号", "SHORT_TEXT", List.of())));
        String impact = read(get(fieldsPath(), agent), "$[0].id");
        String contract = read(get(fieldsPath(), agent), "$[1].id");
        String high = submit();
        String low = submit();
        answer(high, impact, "高", agent);
        answer(low, impact, "低", agent);
        answer(high, contract, "C-1", agent);

        replace(List.of(
                field(impact, "影響度", "SELECT", List.of("低", "中")), field(contract, "契約番号", "SHORT_TEXT", List.of())));
        assertThat(readAll(get(answersPath(high), agent), "$[*].value")).containsExactly("", "C-1");
        assertThat(readAll(get(answersPath(low), agent), "$[*].value")).containsExactly("低", "");

        replace(List.of(
                field(impact, "影響度", "SELECT", List.of("低", "中")), field(contract, "契約番号", "LONG_TEXT", List.of())));
        assertThat(readAll(get(answersPath(high), agent), "$[*].value")).containsExactly("", "");
        assertThat(readAll(get(answersPath(low), agent), "$[*].value")).containsExactly("低", "");

        replace(List.of(field(contract, "契約番号", "LONG_TEXT", List.of())));
        answer(high, contract, "残る", agent);
        replace(List.of(field(contract, "契約番号", "LONG_TEXT", List.of()), field(null, "影響度", "SHORT_TEXT", List.of())));
        assertThat(readAll(get(answersPath(high), agent), "$[*].value")).containsExactly("残る", "");
        assertThat(readAll(get(answersPath(low), agent), "$[*].value")).containsExactly("", "");
    }

    @Test
    @Requirement(id = "R69-0-120")
    void aMultiSelectKeepsOnlyTheChoicesTheOptionsStillAllow() {
        replace(List.of(field(null, "影響する拠点", "MULTI_SELECT", List.of("東京", "大阪", "福岡"))));
        String sites = read(get(fieldsPath(), agent), "$[0].id");
        String both = submit();
        String one = submit();

        assertThat(answer(both, sites, "福岡\n 東京 \n\n東京", agent)).hasStatusOk();
        assertThat(answer(one, sites, "東京", agent)).hasStatusOk();
        assertThat(answer(one, sites, "東京\n札幌", agent))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("影響する拠点 must be some of its options");
        assertThat(readAll(get(answersPath(both), agent), "$[*].value")).containsExactly("東京\n福岡");

        replace(List.of(field(sites, "影響する拠点", "MULTI_SELECT", List.of("東京", "大阪"))));
        assertThat(readAll(get(answersPath(both), agent), "$[*].value")).containsExactly("");
        assertThat(readAll(get(answersPath(one), agent), "$[*].value")).containsExactly("東京");
        assertThat(readAll(get(fieldsPath(), agent), "$[*].kind")).containsExactly("MULTI_SELECT");
        assertThat(replace(List.of(field(null, "拠点", "MULTI_SELECT", List.of()))))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-119")
    void aUserFieldHoldsAnActiveAgentOrAdmin() {
        signedIn("staffield.gone@example.com", "退職 太郎", "AGENT");
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = 'staffield.gone@example.com'")
                .update();
        replace(List.of(field(null, "二次対応", "USER", List.of())));
        String owner = read(get(fieldsPath(), agent), "$[0].id");
        String key = submit();

        assertThat(answer(key, owner, idOf("staffield.admin@example.com"), agent))
                .hasStatusOk();
        assertThat(readAll(get(answersPath(key), agent), "$[*].value"))
                .containsExactly(idOf("staffield.admin@example.com"));
        assertThat(answer(key, owner, idOf("staffield.alice@example.com"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("二次対応 must be an agent or an admin");
        assertThat(answer(key, owner, idOf("staffield.gone@example.com"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer(key, owner, "花子", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(answer(key, owner, "", agent)).hasStatusOk();
        assertThat(readAll(get(fieldsPath(), agent), "$[*].kind")).containsExactly("USER");
    }

    private String createItService(String key) {
        assertThat(post("/api/services", Map.of("key", key, "name", "スタッフ用", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        return read(
                post(
                        "/api/services/" + key + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "VPN", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult replace(List<Map<String, Object>> fields) {
        return put(fieldsPath(), Map.of("fields", fields), admin);
    }

    private MvcTestResult answer(String key, String field, String value, RequestPostProcessor as) {
        return put(answersPath(key) + "/" + field, Map.of("value", value), as);
    }

    private static Map<String, Object> field(@Nullable String id, String label, String kind, List<String> options) {
        Map<String, Object> field = new HashMap<>(Map.of("label", label, "kind", kind, "options", options));
        if (id != null) {
            field.put("id", id);
        }
        return field;
    }

    private String fieldsPath() {
        return "/api/services/" + itServiceKey + "/staff-fields";
    }

    private static String answersPath(String key) {
        return "/api/requests/" + key + "/staff-fields";
    }
}
