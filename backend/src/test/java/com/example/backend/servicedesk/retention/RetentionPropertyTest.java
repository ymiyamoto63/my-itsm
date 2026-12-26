package com.example.backend.servicedesk.retention;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.application.Administrators;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.retention.application.RetentionClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.sql.DataSource;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.EdgeCasesMode;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.RandomDistribution;
import net.jqwik.api.lifecycle.AfterContainer;
import net.jqwik.api.lifecycle.BeforeContainer;
import org.flywaydb.core.Flyway;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.support.BeanDefinitionDefaults;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

class RetentionPropertyTest {

    private static final int COMPANIES = 3;
    private static final int ORGANIZATIONS = 4;
    private static final int CUSTOMERS = 4;
    private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18.7-alpine"));
    private static final SingleConnectionDataSource DATA_SOURCE = new SingleConnectionDataSource();
    private static final JdbcClient JDBC = JdbcClient.create(DATA_SOURCE);
    private static final TransactionTemplate TRANSACTIONS =
            new TransactionTemplate(new DataSourceTransactionManager(DATA_SOURCE));
    private static final AtomicReference<Instant> NOW = new AtomicReference<>(Instant.EPOCH);
    private static final AnnotationConfigApplicationContext CONTEXT = new AnnotationConfigApplicationContext();

    record Policy(int requestYears, int attachmentYears, int serviceFileDays, int endedCompanyDays) {}

    record Party(boolean withCompany, int index) {

        int company(World world) {
            return withCompany ? index : world.companyOf().get(index);
        }
    }

    record ContractSpec(Party party, @Nullable Integer endsAfterCutoff) {}

    record AttachmentSpec(Duration uploadedAfterCutoff, boolean onComment) {}

    record RequestSpec(
            int reporter,
            StatusCategory status,
            Duration updatedAfterCutoff,
            @Nullable Party shared,
            @Nullable Integer contract,
            boolean held,
            List<AttachmentSpec> attachments) {}

    record Details(
            List<@Nullable Party> assets,
            List<@Nullable Duration> filesExpiredAfterCutoff,
            List<Duration> looseAttachments) {}

    record World(
            Instant now,
            Policy policy,
            List<Integer> companyOf,
            List<Set<Integer>> memberships,
            List<ContractSpec> contracts,
            Set<Integer> heldCompanies,
            List<RequestSpec> requests,
            Details details) {

        Instant yearsAgo(int years) {
            return now.atZone(ZONE).minusYears(years).toInstant();
        }

        Instant updatedAt(RequestSpec request) {
            return yearsAgo(policy.requestYears()).plus(request.updatedAfterCutoff());
        }

        Instant uploadedAt(Duration afterCutoff) {
            return yearsAgo(policy.attachmentYears()).plus(afterCutoff);
        }

        @Nullable
        Instant expiresAt(@Nullable Duration afterCutoff) {
            return afterCutoff == null
                    ? null
                    : now.minus(Duration.ofDays(policy.serviceFileDays())).plus(afterCutoff);
        }

        @Nullable
        LocalDate endsOn(ContractSpec contract) {
            Integer after = contract.endsAfterCutoff();
            return after == null
                    ? null
                    : LocalDate.ofInstant(now, ZONE)
                            .minusDays(policy.endedCompanyDays())
                            .plusDays(after);
        }

        boolean isDue(int company) {
            List<ContractSpec> signed = contracts.stream()
                    .filter(contract -> contract.party().company(this) == company)
                    .toList();
            return !signed.isEmpty()
                    && !heldCompanies.contains(company)
                    && signed.stream().map(ContractSpec::endsAfterCutoff).allMatch(after -> after != null && after < 0);
        }

        Set<Integer> companiesOf(int customer) {
            return memberships.get(customer).stream().map(companyOf::get).collect(Collectors.toSet());
        }

        boolean belongsOnlyToADueCompany(int customer) {
            Set<Integer> companies = companiesOf(customer);
            return companies.size() == 1 && companies.stream().allMatch(this::isDue);
        }

        boolean isHeld(RequestSpec request) {
            Party shared = request.shared();
            return request.held()
                    || (shared != null && heldCompanies.contains(shared.company(this)))
                    || companiesOf(request.reporter()).stream().anyMatch(heldCompanies::contains);
        }

        Set<Integer> ownersOf(RequestSpec request) {
            Party shared = request.shared();
            Integer contract = request.contract();
            Set<Integer> owners = Stream.of(
                            shared == null ? null : shared.company(this),
                            contract == null
                                    ? null
                                    : contracts.get(contract).party().company(this))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Set<Integer> employers = companiesOf(request.reporter());
            return owners.isEmpty() && employers.size() == 1 ? employers : owners;
        }

        boolean keeps(RequestSpec request) {
            Set<Integer> owners = ownersOf(request);
            boolean outlivedItsCompanies = !owners.isEmpty() && owners.stream().allMatch(this::isDue);
            boolean outdated =
                    !request.status().isOpen() && request.updatedAfterCutoff().isNegative();
            return isHeld(request) || !(outlivedItsCompanies || outdated);
        }

        boolean keeps(RequestSpec request, AttachmentSpec attachment) {
            return keeps(request)
                    && (isHeld(request) || !attachment.uploadedAfterCutoff().isNegative());
        }
    }

    record Row(String name, String table, UUID id, boolean kept) {

        boolean isUntouched() {
            String touched = table.equals("users") ? " AND deactivated_at IS NULL" : "";
            return JDBC.sql("SELECT count(*) FROM " + table + " WHERE id = :id" + touched)
                            .param("id", id)
                            .query(Integer.class)
                            .single()
                    == 1;
        }
    }

    @BeforeContainer
    static void startDatabase() {
        POSTGRES.start();
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .placeholders(Map.of("appDatabaseUser", "app_user", "appDatabasePassword", "app_user"))
                .load()
                .migrate();
        DATA_SOURCE.setSuppressClose(true);
        DATA_SOURCE.setUrl(POSTGRES.getJdbcUrl());
        DATA_SOURCE.setUsername("app_user");
        DATA_SOURCE.setPassword("app_user");
        BeanDefinitionDefaults lazy = new BeanDefinitionDefaults();
        lazy.setLazyInit(true);
        ClassPathBeanDefinitionScanner scanner = new ClassPathBeanDefinitionScanner(CONTEXT);
        scanner.setBeanDefinitionDefaults(lazy);
        scanner.scan(Stream.of(
                        "servicedesk.retention",
                        "servicedesk.servicefile",
                        "configuration.contract",
                        "configuration.asset",
                        "platform.identity")
                .flatMap(module -> Stream.of(".application", ".infrastructure")
                        .map(layer -> "com.example.backend." + module + layer))
                .toArray(String[]::new));
        CONTEXT.registerBean(DataSource.class, () -> DATA_SOURCE);
        CONTEXT.registerBean(JdbcClient.class, () -> JDBC);
        CONTEXT.registerBean(Administrators.class, () -> Set::of);
        CONTEXT.registerBean(TransactionTemplate.class, () -> TRANSACTIONS);
        CONTEXT.registerBean(JsonMapper.class, () -> JsonMapper.builder().build());
        CONTEXT.registerBean(Clock.class, () -> ((InstantSource) NOW::get).withZone(ZoneOffset.UTC));
        CONTEXT.refresh();
    }

    @AfterContainer
    static void stopDatabase() {
        CONTEXT.close();
        DATA_SOURCE.destroy();
        POSTGRES.stop();
    }

    @Property(seed = "20261226", tries = 300, edgeCases = EdgeCasesMode.NONE)
    @Requirement(id = "I16", value = "毎日の削除は、決めた期間が過ぎたデータだけを消し、期間が過ぎていないデータ、削除の保留が付いたデータ、契約の残る顧客企業のデータは消さない")
    void theDailyPurgeRemovesExactlyTheDataWhosePeriodIsOver(@ForAll("worlds") World world) {
        TRANSACTIONS.executeWithoutResult(status -> {
            status.setRollbackOnly();
            NOW.set(world.now());
            List<Row> rows = insert(world);

            CONTEXT.getBean(RetentionClock.class).tick();

            assertThat(rows.stream().filter(Row::isUntouched).map(Row::name))
                    .containsExactlyInAnyOrderElementsOf(
                            rows.stream().filter(Row::kept).map(Row::name).toList());
        });
    }

    @Provide
    Arbitrary<World> worlds() {
        Arbitrary<Policy> policies = Arbitraries.integers()
                .between(1, 30)
                .flatMap(requestYears -> Combinators.combine(
                                Arbitraries.integers().between(1, requestYears),
                                Arbitraries.integers().between(0, 3650),
                                Arbitraries.integers().between(0, 3650))
                        .as((attachmentYears, fileDays, companyDays) ->
                                new Policy(requestYears, attachmentYears, fileDays, companyDays)));
        Arbitrary<Instant> nows = Arbitraries.longs()
                .between(
                        Instant.parse("2026-01-01T00:00:00Z").getEpochSecond(),
                        Instant.parse("2034-01-01T00:00:00Z").getEpochSecond())
                .withDistribution(RandomDistribution.uniform())
                .map(Instant::ofEpochSecond);
        Arbitrary<Duration> aroundCutoff = Arbitraries.of(
                Duration.ofDays(-400),
                Duration.ofDays(-1),
                Duration.ofHours(-9),
                Duration.ofNanos(-1000),
                Duration.ZERO,
                Duration.ofNanos(1000),
                Duration.ofHours(9),
                Duration.ofDays(1),
                Duration.ofDays(300));
        Arbitrary<Party> parties = Combinators.combine(
                        Arbitraries.of(true, false), Arbitraries.integers().between(0, ORGANIZATIONS - 1))
                .as((withCompany, index) -> new Party(withCompany, withCompany ? index % COMPANIES : index));
        Arbitrary<List<ContractSpec>> contracts = Combinators.combine(
                        parties, Arbitraries.of(-400, -2, -1, -1, 0, 1, 300).injectNull(0.1))
                .as(ContractSpec::new)
                .list()
                .ofMinSize(1)
                .ofMaxSize(5);
        Arbitrary<List<AttachmentSpec>> attachments = Combinators.combine(aroundCutoff, Arbitraries.of(true, false))
                .as(AttachmentSpec::new)
                .list()
                .ofMaxSize(2);
        Arbitrary<Details> details = Combinators.combine(
                        parties.injectNull(0.2).list().ofMaxSize(3),
                        aroundCutoff.injectNull(0.2).list().ofMaxSize(3),
                        aroundCutoff.list().ofMaxSize(2))
                .as(Details::new);
        return contracts.flatMap(signed -> {
            Arbitrary<List<RequestSpec>> requests = Combinators.combine(
                            Arbitraries.integers().between(0, CUSTOMERS - 1),
                            Arbitraries.of(StatusCategory.class),
                            aroundCutoff,
                            parties.injectNull(0.4),
                            Arbitraries.integers().between(0, signed.size() - 1).injectNull(0.4),
                            Arbitraries.of(true, false, false, false, false),
                            attachments)
                    .as(RequestSpec::new)
                    .list()
                    .ofMinSize(1)
                    .ofMaxSize(6);
            return Combinators.combine(
                            nows,
                            policies,
                            Arbitraries.integers()
                                    .between(0, COMPANIES - 1)
                                    .list()
                                    .ofSize(ORGANIZATIONS),
                            Arbitraries.integers()
                                    .between(0, ORGANIZATIONS - 1)
                                    .set()
                                    .ofMaxSize(2)
                                    .list()
                                    .ofSize(CUSTOMERS),
                            Arbitraries.just(signed),
                            Arbitraries.integers()
                                    .between(0, COMPANIES - 1)
                                    .set()
                                    .ofMaxSize(1),
                            requests,
                            details)
                    .as(World::new);
        });
    }

    private static List<Row> insert(World world) {
        List<Row> rows = new ArrayList<>();
        UUID staff = insertUser("AGENT");
        UUID service = insertReturning(
                "INSERT INTO services (key, name, department_id) VALUES ('RETAIN', 'service', :department)",
                Map.of("department", insertNamed("departments")));
        UUID plan = insertReturning(
                "INSERT INTO service_plans (service_id, name, description, position) VALUES (:service, 'plan', '', 0)",
                Map.of("service", service));
        Map<StatusCategory, UUID> statuses = Arrays.stream(StatusCategory.values())
                .collect(Collectors.toMap(
                        category -> category,
                        category -> insertReturning("""
                                INSERT INTO workflow_statuses (service_id, name, category, position)
                                VALUES (:service, :category, :category, 0)
                                """, Map.of("service", service, "category", category.name()))));
        List<UUID> companies = IntStream.range(0, COMPANIES)
                .mapToObj(company -> insertNamed("customer_companies"))
                .toList();
        List<UUID> organizations = world.companyOf().stream()
                .map(company -> insertReturning(
                        "INSERT INTO organizations (name, company_id) VALUES (gen_random_uuid(), :company)",
                        Map.of("company", companies.get(company))))
                .toList();
        List<UUID> customers = new ArrayList<>();
        for (int customer = 0; customer < CUSTOMERS; customer++) {
            UUID id = insertUser("CUSTOMER");
            customers.add(id);
            for (int organization : world.memberships().get(customer)) {
                JDBC.sql("INSERT INTO organization_members (organization_id, user_id) VALUES (:organization, :user)")
                        .param("organization", organizations.get(organization))
                        .param("user", id)
                        .update();
            }
            rows.add(new Row("customer " + customer, "users", id, !world.belongsOnlyToADueCompany(customer)));
        }
        List<UUID> contracts = world.contracts().stream()
                .map(contract -> JDBC.sql("""
                                INSERT INTO contracts (service_id, company_id, organization_id, starts_on, ends_on, plan_id)
                                VALUES (:service, :company, :organization, '1980-01-01', :ends, :plan) RETURNING id
                                """)
                        .param("service", service)
                        .param("company", idOf(contract.party(), true, companies))
                        .param("organization", idOf(contract.party(), false, organizations))
                        .param("ends", world.endsOn(contract))
                        .param("plan", plan)
                        .query(UUID.class)
                        .single())
                .toList();
        world.heldCompanies()
                .forEach(
                        company -> JDBC.sql("INSERT INTO legal_holds (company_id, placed_by) VALUES (:company, :staff)")
                                .param("company", companies.get(company))
                                .param("staff", staff)
                                .update());
        Policy policy = world.policy();
        JDBC.sql("""
                        INSERT INTO retention_policies
                            (request_years, attachment_years, service_file_days, ended_company_days, set_by)
                        VALUES (:requestYears, :attachmentYears, :serviceFileDays, :endedCompanyDays, :staff)
                        """)
                .param("requestYears", policy.requestYears())
                .param("attachmentYears", policy.attachmentYears())
                .param("serviceFileDays", policy.serviceFileDays())
                .param("endedCompanyDays", policy.endedCompanyDays())
                .param("staff", staff)
                .update();
        for (int index = 0; index < world.requests().size(); index++) {
            RequestSpec request = world.requests().get(index);
            Integer contract = request.contract();
            UUID id = JDBC.sql("""
                            INSERT INTO service_requests (service_id, number, request_type_name, summary, reporter_id,
                                updated_at, status_id, shared_with, shared_with_company, contract_id)
                            VALUES (:service, :number, 'type', 'summary', :reporter,
                                :updatedAt, :status, :organization, :company, :contract)
                            RETURNING id
                            """)
                    .param("service", service)
                    .param("number", index + 1)
                    .param("reporter", customers.get(request.reporter()))
                    .param("updatedAt", utc(world.updatedAt(request)))
                    .param("status", statuses.get(request.status()))
                    .param("organization", idOf(request.shared(), false, organizations))
                    .param("company", idOf(request.shared(), true, companies))
                    .param("contract", contract == null ? null : contracts.get(contract))
                    .query(UUID.class)
                    .single();
            rows.add(new Row("request " + index, "service_requests", id, world.keeps(request)));
            if (request.held()) {
                JDBC.sql("INSERT INTO legal_holds (request_id, placed_by) VALUES (:request, :staff)")
                        .param("request", id)
                        .param("staff", staff)
                        .update();
            }
            for (int number = 0; number < request.attachments().size(); number++) {
                AttachmentSpec attachment = request.attachments().get(number);
                UUID comment = attachment.onComment() ? insertComment(id, staff) : null;
                rows.add(new Row(
                        "attachment " + number + " of request " + index,
                        "attachments",
                        insertAttachment(
                                staff,
                                world.uploadedAt(attachment.uploadedAfterCutoff()),
                                comment == null ? id : null,
                                comment),
                        world.keeps(request, attachment)));
            }
        }
        insertDetails(world, staff, service, companies, organizations, rows);
        return rows;
    }

    private static void insertDetails(
            World world, UUID staff, UUID service, List<UUID> companies, List<UUID> organizations, List<Row> rows) {
        UUID assetType = insertNamed("asset_types");
        List<@Nullable Party> assets = world.details().assets();
        for (int index = 0; index < assets.size(); index++) {
            Party party = assets.get(index);
            UUID id = JDBC.sql("""
                            INSERT INTO assets (type_id, name, company_id, organization_id)
                            VALUES (:type, gen_random_uuid(), :company, :organization) RETURNING id
                            """)
                    .param("type", assetType)
                    .param("company", idOf(party, true, companies))
                    .param("organization", idOf(party, false, organizations))
                    .query(UUID.class)
                    .single();
            rows.add(new Row("asset " + index, "assets", id, party == null || !world.isDue(party.company(world))));
        }
        List<@Nullable Duration> files = world.details().filesExpiredAfterCutoff();
        for (int index = 0; index < files.size(); index++) {
            Duration afterCutoff = files.get(index);
            Instant expiresAt = world.expiresAt(afterCutoff);
            UUID id = UUID.randomUUID();
            JDBC.sql("""
                            INSERT INTO service_files (id, service_id, title, file_name, content_type, size, content,
                                audience, state, uploader_id, expires_at)
                            VALUES (:id, :service, 'file', 'a.txt', 'text/plain', 1, '\\x41'::bytea,
                                'STAFF', 'PUBLISHED', :staff, :expiresAt)
                            """)
                    .param("id", id)
                    .param("service", service)
                    .param("staff", staff)
                    .param("expiresAt", expiresAt == null ? null : utc(expiresAt))
                    .update();
            rows.add(new Row("file " + index, "service_files", id, afterCutoff == null || !afterCutoff.isNegative()));
        }
        List<Duration> loose = world.details().looseAttachments();
        for (int index = 0; index < loose.size(); index++) {
            rows.add(new Row(
                    "loose attachment " + index,
                    "attachments",
                    insertAttachment(staff, world.uploadedAt(loose.get(index)), null, null),
                    !loose.get(index).isNegative()));
        }
    }

    private static @Nullable UUID idOf(@Nullable Party party, boolean withCompany, List<UUID> ids) {
        return party == null || party.withCompany() != withCompany ? null : ids.get(party.index());
    }

    private static UUID insertComment(UUID request, UUID staff) {
        UUID activity = insertReturning(
                "INSERT INTO request_activity (request_id, actor_id, kind) VALUES (:request, :staff, 'COMMENTED')",
                Map.of("request", request, "staff", staff));
        JDBC.sql("INSERT INTO request_comments (activity_id, body) VALUES (:activity, 'comment')")
                .param("activity", activity)
                .update();
        return activity;
    }

    private static UUID insertAttachment(
            UUID staff, Instant uploadedAt, @Nullable UUID request, @Nullable UUID comment) {
        UUID id = UUID.randomUUID();
        JDBC.sql("""
                        INSERT INTO attachments (id, uploader_id, file_name, content_type, size_bytes, content,
                            uploaded_at, request_id, activity_id)
                        VALUES (:id, :staff, 'a.txt', 'text/plain', 1, '\\x41'::bytea,
                            :uploadedAt, :request, :comment)
                        """)
                .param("id", id)
                .param("staff", staff)
                .param("uploadedAt", utc(uploadedAt))
                .param("request", request)
                .param("comment", comment)
                .update();
        return id;
    }

    private static UUID insertUser(String role) {
        return insertReturning(
                "INSERT INTO users (email, display_name, role) VALUES (:email, 'someone', :role)",
                Map.of("email", UUID.randomUUID() + "@example.com", "role", role));
    }

    private static UUID insertNamed(String table) {
        return insertReturning(
                "INSERT INTO " + table + " (name) VALUES (:name)",
                Map.of("name", UUID.randomUUID().toString()));
    }

    private static UUID insertReturning(String sql, Map<String, ?> params) {
        return JDBC.sql(sql + " RETURNING id").params(params).query(UUID.class).single();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
