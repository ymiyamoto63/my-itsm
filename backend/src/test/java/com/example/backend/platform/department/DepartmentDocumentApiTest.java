package com.example.backend.platform.department;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.platform.department.application.DepartmentDocuments;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class DepartmentDocumentApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private RequestPostProcessor lead;
    private RequestPostProcessor regular;
    private RequestPostProcessor contract;
    private RequestPostProcessor outsider;
    private RequestPostProcessor customer;
    private String department = "";
    private String stamp = "";

    @BeforeEach
    void setUp() {
        stamp = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("documents.admin@example.com", "管理者", "ADMIN");
        lead = signedIn(email("lead"), "責任者", "AGENT");
        regular = signedIn(email("regular"), "社員", "AGENT");
        contract = signedIn(email("contract"), "派遣", "AGENT");
        outsider = signedIn(email("outsider"), "ほかの部", "AGENT");
        customer = signedIn(email("customer"), "お客様", "CUSTOMER");
        department = read(
                post(
                        "/api/departments",
                        Map.of(
                                "name",
                                "資料の部 " + stamp,
                                "members",
                                List.of(
                                        member(email("lead"), "LEAD"),
                                        member(email("regular"), "REGULAR"),
                                        member(email("contract"), "CONTRACT"))),
                        admin),
                "$.id");
    }

    @Test
    void membersReadTheDocumentsAndOnlyLeadsRegularsAndAdminsChangeThem() {
        MvcTestResult added = upload("vpn.txt", "text/plain", "VPN の再設定の手順", " VPN の手順 ", lead);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        assertThat(added)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "title", "VPN の手順",
                        "fileName", "vpn.txt",
                        "contentType", "text/plain",
                        "size", "VPN の再設定の手順".getBytes(StandardCharsets.UTF_8).length,
                        "readable", true,
                        "uploadedBy", "責任者")));
        String document = read(added, "$.id");
        assertThat(upload("logo.png", "image/png", "not text either", "", regular))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo("{\"title\": \"logo.png\", \"readable\": false}");
        assertThat(upload("x.txt", "text/plain", "x", "", contract)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(upload("x.txt", "text/plain", "x", "", outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(upload("x.txt", "text/plain", "x", "", customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(upload("x.txt", "text/plain", "x", "", admin)).hasStatus(HttpStatus.CREATED);

        for (RequestPostProcessor reader : List.of(lead, regular, contract, admin)) {
            assertThat(readAll(get(documents(), reader), "$[*].title")).containsExactly("x.txt", "logo.png", "VPN の手順");
        }
        assertThat(get(documents(), outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(documents(), customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/departments/" + UUID.randomUUID() + "/documents", admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        MvcTestResult downloaded = get(documents() + "/" + document, contract);
        assertThat(downloaded).hasStatusOk();
        assertThat(downloaded.getResponse().getContentAsByteArray())
                .isEqualTo("VPN の再設定の手順".getBytes(StandardCharsets.UTF_8));
        assertThat(downloaded.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment")
                .contains("vpn.txt");
        assertThat(get(documents() + "/" + document, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(documents() + "/" + UUID.randomUUID(), lead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/departments/" + testDepartment() + "/documents/" + document, admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(delete(documents() + "/" + document, contract)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(documents() + "/" + document, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(documents() + "/" + document, regular)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(documents() + "/" + document, regular)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(documents(), lead), "$[*].title")).containsExactly("x.txt", "logo.png");
    }

    @Test
    void addingAndDeletingADocumentIsAudited() {
        String document = read(upload("vpn.txt", "text/plain", "手順", "VPN の手順 " + stamp, lead), "$.id");
        assertThat(delete(documents() + "/" + document, lead)).hasStatus(HttpStatus.NO_CONTENT);

        String log = body(get("/api/audit-log?area=USERS", admin));
        assertThat(JsonPath.<List<String>>read(log, "$.entries[0:2].action"))
                .containsExactly("DEPARTMENT_DOCUMENT_DELETED", "DEPARTMENT_DOCUMENT_ADDED");
        assertThat(JsonPath.<List<Map<String, String>>>read(log, "$.entries[0].changes[*]"))
                .containsExactly(Map.of("field", "document", "before", "VPN の手順 " + stamp, "after", ""));
        assertThat(JsonPath.<List<Map<String, String>>>read(log, "$.entries[1].changes[*]"))
                .containsExactly(Map.of("field", "document", "before", "", "after", "VPN の手順 " + stamp));
        assertThat(JsonPath.<String>read(log, "$.entries[0].subject")).isEqualTo("資料の部 " + stamp);
    }

    @Test
    void refusesEmptyFilesAndKeepsAtMostTheLimitPerDepartment() {
        assertThat(upload("empty.txt", "text/plain", "", "", lead)).hasStatus(HttpStatus.BAD_REQUEST);
        jdbc.sql("""
                        INSERT INTO department_documents
                            (department_id, title, file_name, content_type, size_bytes, content, text_content)
                        SELECT :department, 'fill', 'fill.txt', 'text/plain', 1, '\\x41'::bytea, 'A'
                        FROM generate_series(1, :count)
                        """)
                .param("department", UUID.fromString(department))
                .param("count", DepartmentDocuments.MAX_PER_DEPARTMENT - 1)
                .update();

        assertThat(upload("last.txt", "text/plain", "last", "", lead)).hasStatus(HttpStatus.CREATED);
        assertThat(upload("over.txt", "text/plain", "over", "", lead)).hasStatus(HttpStatus.CONFLICT);
    }

    private MvcTestResult upload(String name, String type, String content, String title, RequestPostProcessor as) {
        return mvc.post()
                .uri(documents())
                .multipart()
                .file(new MockMultipartFile("file", name, type, content.getBytes(StandardCharsets.UTF_8)))
                .param("title", title)
                .with(as)
                .with(csrf())
                .exchange();
    }

    private String documents() {
        return "/api/departments/" + department + "/documents";
    }

    private Map<String, String> member(String email, String role) {
        return Map.of("userId", idOf(email), "role", role);
    }

    private String email(String who) {
        return "documents." + who + "." + stamp + "@example.com";
    }
}
