package com.example.backend.servicedesk.request.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.EdgeCasesMode;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.lifecycle.AfterContainer;
import net.jqwik.api.lifecycle.BeforeContainer;
import org.flywaydb.core.Flyway;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

class CustomerVisibilityPropertyTest {

    private static final int COMPANIES = 2;
    private static final int ORGANIZATIONS = 3;
    private static final int CUSTOMERS = 4;
    private static final AtomicInteger SERVICE_KEYS = new AtomicInteger();

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18.7-alpine"));
    private static final SingleConnectionDataSource DATA_SOURCE = new SingleConnectionDataSource();
    private static final JdbcClient JDBC = JdbcClient.create(DATA_SOURCE);

    record Shared(boolean withCompany, int party) {}

    record RequestSpec(
            int reporter,
            Set<Integer> participants,
            @Nullable Shared shared) {}

    record World(List<Integer> companyOf, List<Set<Integer>> memberships, List<RequestSpec> requests) {

        boolean sees(int customer, RequestSpec request) {
            Shared shared = request.shared();
            return request.reporter() == customer
                    || request.participants().contains(customer)
                    || (shared != null && reaches(shared, memberships.get(customer)));
        }

        private boolean reaches(Shared shared, Set<Integer> organizations) {
            return shared.withCompany()
                    ? organizations.stream().anyMatch(o -> companyOf.get(o) == shared.party())
                    : organizations.contains(shared.party());
        }

        Set<Integer> seenBy(int customer) {
            return IntStream.range(0, requests.size())
                    .filter(r -> sees(customer, requests.get(r)))
                    .boxed()
                    .collect(Collectors.toSet());
        }
    }

    record Ids(
            List<CustomerCompanyId> companies,
            List<OrganizationId> organizations,
            List<User> customers,
            List<RequestKey> requests) {}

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
    }

    @AfterContainer
    static void stopDatabase() {
        DATA_SOURCE.destroy();
        POSTGRES.stop();
    }

    @Property(seed = "20261212", tries = 100, edgeCases = EdgeCasesMode.NONE)
    void aCustomerSeesExactlyTheRequestsTheRulesShowThem(@ForAll("worlds") World world) {
        Ids ids = insert(world);
        JdbcServiceRequests requests =
                new JdbcServiceRequests(JDBC, JsonMapper.builder().build(), Clock.systemUTC());

        for (int customer = 0; customer < CUSTOMERS; customer++) {
            User viewer = ids.customers().get(customer);
            Set<RequestKey> expected =
                    world.seenBy(customer).stream().map(ids.requests()::get).collect(Collectors.toSet());
            assertThat(requests.findVisibleToCustomer(viewer.id()).stream()
                            .map(ServiceRequest::key)
                            .filter(ids.requests()::contains)
                            .collect(Collectors.toSet()))
                    .as("requests listed for customer %d", customer)
                    .isEqualTo(expected);
            Memberships memberships = membershipsOf(world, customer, ids);
            for (int request = 0; request < ids.requests().size(); request++) {
                RequestKey key = ids.requests().get(request);
                assertThat(requests.findByKey(key).orElseThrow().isVisibleTo(viewer, memberships))
                        .as("customer %d may open request %d", customer, request)
                        .isEqualTo(expected.contains(key));
            }
        }
    }

    @Provide
    Arbitrary<World> worlds() {
        Arbitrary<Integer> customers = Arbitraries.integers().between(0, CUSTOMERS - 1);
        Arbitrary<Shared> shared = Combinators.combine(
                        Arbitraries.of(true, false), Arbitraries.integers().between(0, ORGANIZATIONS - 1))
                .as((withCompany, party) -> new Shared(withCompany, withCompany ? party % COMPANIES : party));
        Arbitrary<RequestSpec> requests = Combinators.combine(
                        customers, customers.set().ofMaxSize(2), shared.injectNull(0.4))
                .as(RequestSpec::new);
        return Combinators.combine(
                        Arbitraries.integers().between(0, COMPANIES - 1).list().ofSize(ORGANIZATIONS),
                        Arbitraries.integers()
                                .between(0, ORGANIZATIONS - 1)
                                .set()
                                .ofMaxSize(2)
                                .list()
                                .ofSize(CUSTOMERS),
                        requests.list().ofMinSize(1).ofMaxSize(5))
                .as(World::new);
    }

    private static Memberships membershipsOf(World world, int customer, Ids ids) {
        Set<Integer> organizations = world.memberships().get(customer);
        return new Memberships(
                organizations.stream().map(ids.organizations()::get).collect(Collectors.toSet()),
                organizations.stream()
                        .map(o -> ids.companies().get(world.companyOf().get(o)))
                        .collect(Collectors.toSet()));
    }

    private static Ids insert(World world) {
        String key = "V" + Integer.toString(SERVICE_KEYS.incrementAndGet(), 36).toUpperCase(Locale.ROOT);
        UUID service = JDBC.sql(
                        "INSERT INTO services (key, name, department_id) VALUES (:key, :name, :department) RETURNING id")
                .param("key", key)
                .param("name", UUID.randomUUID().toString())
                .param("department", insertNamed("departments"))
                .query(UUID.class)
                .single();
        UUID status = JDBC.sql("""
                        INSERT INTO workflow_statuses (service_id, name, category, position)
                        VALUES (:service, 'open', 'WAITING_FOR_SUPPORT', 0) RETURNING id
                        """).param("service", service).query(UUID.class).single();
        List<CustomerCompanyId> companies = IntStream.range(0, COMPANIES)
                .mapToObj(c -> new CustomerCompanyId(insertNamed("customer_companies")))
                .toList();
        List<OrganizationId> organizations = world.companyOf().stream()
                .map(company -> new OrganizationId(
                        JDBC.sql("INSERT INTO organizations (name, company_id) VALUES (:name, :company) RETURNING id")
                                .param("name", UUID.randomUUID().toString())
                                .param("company", companies.get(company).value())
                                .query(UUID.class)
                                .single()))
                .toList();
        List<User> customers = new ArrayList<>();
        for (int customer = 0; customer < CUSTOMERS; customer++) {
            EmailAddress email = new EmailAddress(UUID.randomUUID() + "@example.com");
            UUID id = JDBC.sql("""
                            INSERT INTO users (email, display_name, role) VALUES (:email, 'customer', 'CUSTOMER')
                            RETURNING id
                            """)
                    .param("email", email.value())
                    .query(UUID.class)
                    .single();
            customers.add(new User(new UserId(id), email, "customer", Role.CUSTOMER));
            for (int organization : world.memberships().get(customer)) {
                JDBC.sql("INSERT INTO organization_members (organization_id, user_id) VALUES (:organization, :user)")
                        .param("organization", organizations.get(organization).value())
                        .param("user", id)
                        .update();
            }
        }
        List<RequestKey> requests = new ArrayList<>();
        for (int index = 0; index < world.requests().size(); index++) {
            RequestSpec spec = world.requests().get(index);
            Shared shared = spec.shared();
            UUID id = JDBC.sql("""
                            INSERT INTO service_requests (service_id, number, request_type_name, summary, reporter_id,
                                status_id, shared_with, shared_with_company)
                            VALUES (:service, :number, 'type', 'summary', :reporter, :status, :organization, :company)
                            RETURNING id
                            """)
                    .param("service", service)
                    .param("number", index + 1)
                    .param("reporter", customers.get(spec.reporter()).id().value())
                    .param("status", status)
                    .param(
                            "organization",
                            shared != null && !shared.withCompany()
                                    ? organizations.get(shared.party()).value()
                                    : null)
                    .param(
                            "company",
                            shared != null && shared.withCompany()
                                    ? companies.get(shared.party()).value()
                                    : null)
                    .query(UUID.class)
                    .single();
            for (int participant : spec.participants()) {
                JDBC.sql("INSERT INTO request_participants (request_id, user_id) VALUES (:request, :user)")
                        .param("request", id)
                        .param("user", customers.get(participant).id().value())
                        .update();
            }
            requests.add(RequestKey.parse(key + "-" + (index + 1)));
        }
        return new Ids(companies, organizations, customers, requests);
    }

    private static UUID insertNamed(String table) {
        return JDBC.sql("INSERT INTO " + table + " (name) VALUES (:name) RETURNING id")
                .param("name", UUID.randomUUID().toString())
                .query(UUID.class)
                .single();
    }
}
