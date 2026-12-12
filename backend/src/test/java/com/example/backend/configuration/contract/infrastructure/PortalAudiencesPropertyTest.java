package com.example.backend.configuration.contract.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.backend.Requirement;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

class PortalAudiencesPropertyTest {

    private static final int SERVICES = 3;
    private static final int PLANS = 2;
    private static final int OPTIONS = 2;
    private static final int REQUEST_TYPES = 3;
    private static final int COMPANIES = 2;
    private static final int ORGANIZATIONS = 3;
    private static final int USERS = 3;
    private static final LocalDate ORIGIN = LocalDate.of(2026, 3, 10);
    private static final List<ZoneId> ZONES = List.of(
            ZoneId.of("Pacific/Kiritimati"),
            ZoneId.of("Pacific/Pago_Pago"),
            ZoneId.of("Asia/Tokyo"),
            ZoneId.of("America/New_York"));
    private static final AtomicInteger SERVICE_KEYS = new AtomicInteger();

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18.7-alpine"));
    private static final SingleConnectionDataSource DATA_SOURCE = new SingleConnectionDataSource();
    private static final JdbcClient JDBC = JdbcClient.create(DATA_SOURCE);

    record ContractSpec(
            int service, boolean withCompany, int party, int plan, Set<Integer> options, int start, int length) {

        boolean covers(int organization, List<Integer> companyOf) {
            return withCompany ? companyOf.get(organization) == party : organization == party;
        }

        boolean effectiveOn(LocalDate today) {
            LocalDate starts = ORIGIN.plusDays(start);
            return !starts.isAfter(today)
                    && (length < 0 || !starts.plusDays(length).isBefore(today));
        }
    }

    record World(
            ZoneId calendarZone,
            List<Integer> departmentOf,
            List<Set<Integer>> planOptions,
            List<Integer> requiredOption,
            List<Integer> companyOf,
            List<Set<Integer>> memberships,
            List<Boolean> customer,
            List<Boolean> active,
            List<ContractSpec> contracts,
            Set<Integer> open,
            Instant now) {

        LocalDate today(int service) {
            ZoneId zone = departmentOf.get(service) == 0
                    ? calendarZone
                    : BusinessCalendar.standard().zone();
            return LocalDate.ofInstant(now, zone);
        }

        List<ContractSpec> effective() {
            return contracts.stream()
                    .filter(c -> c.effectiveOn(today(c.service())))
                    .toList();
        }

        Set<Integer> organizationsReached(int service) {
            return IntStream.range(0, ORGANIZATIONS)
                    .filter(o -> effective().stream().anyMatch(c -> c.service() == service && c.covers(o, companyOf)))
                    .boxed()
                    .collect(Collectors.toSet());
        }

        Set<Integer> admitting(int user) {
            Set<Integer> admitted = new HashSet<>(open);
            for (int service = 0; service < SERVICES; service++) {
                Set<Integer> reached = organizationsReached(service);
                if (memberships.get(user).stream().anyMatch(reached::contains)) {
                    admitted.add(service);
                }
            }
            return admitted;
        }

        Set<Integer> customersOf(int service) {
            Set<Integer> reached = organizationsReached(service);
            return IntStream.range(0, USERS)
                    .filter(u -> customer.get(u) && active.get(u))
                    .filter(u -> open.contains(service)
                            || memberships.get(u).stream().anyMatch(reached::contains))
                    .boxed()
                    .collect(Collectors.toSet());
        }

        boolean admitsOrganization(int service, int organization) {
            return open.contains(service) || organizationsReached(service).contains(organization);
        }

        boolean admitsCompany(int service, int company) {
            return open.contains(service)
                    || effective().stream()
                            .anyMatch(c -> c.service() == service && c.withCompany() && c.party() == company);
        }

        Optional<Reach> reachOf(Set<Integer> handled) {
            if (handled.stream().anyMatch(open::contains)) {
                return Optional.empty();
            }
            Set<Integer> organizations = handled.stream()
                    .flatMap(s -> organizationsReached(s).stream())
                    .collect(Collectors.toSet());
            Set<Integer> users = IntStream.range(0, USERS)
                    .filter(u -> memberships.get(u).stream().anyMatch(organizations::contains))
                    .boxed()
                    .collect(Collectors.toSet());
            return Optional.of(new Reach(users, organizations));
        }

        Set<Integer> withheldFrom(int user, int service) {
            if (open.contains(service)) {
                return Set.of();
            }
            Set<Integer> granted = effective().stream()
                    .filter(c -> c.service() == service)
                    .filter(c -> memberships.get(user).stream().anyMatch(o -> c.covers(o, companyOf)))
                    .flatMap(c -> {
                        Set<Integer> options = new HashSet<>(c.options());
                        options.addAll(planOptions.get(service * PLANS + c.plan()));
                        return options.stream();
                    })
                    .collect(Collectors.toSet());
            return IntStream.range(0, REQUEST_TYPES)
                    .filter(t -> {
                        int required = requiredOption.get(service * REQUEST_TYPES + t);
                        return required >= 0 && !granted.contains(required);
                    })
                    .boxed()
                    .collect(Collectors.toSet());
        }
    }

    record Reach(Set<Integer> users, Set<Integer> organizations) {}

    static Set<Integer> applyingTo(World world, int user) {
        return IntStream.range(0, world.contracts().size())
                .filter(c -> world.memberships().get(user).stream()
                        .anyMatch(o -> world.contracts().get(c).covers(o, world.companyOf())))
                .boxed()
                .collect(Collectors.toSet());
    }

    static Set<Integer> governing(World world, int user, int service) {
        List<Integer> candidates = applyingTo(world, user).stream()
                .filter(c -> world.contracts().get(c).service() == service)
                .filter(c -> world.contracts().get(c).effectiveOn(world.today(service)))
                .toList();
        Comparator<Integer> rank = Comparator.<Integer>comparingInt(
                        c -> world.contracts().get(c).plan())
                .thenComparingInt(c -> world.contracts().get(c).start());
        return candidates.stream()
                .filter(c -> candidates.stream().noneMatch(other -> rank.compare(other, c) > 0))
                .collect(Collectors.toSet());
    }

    record Ids(
            List<ItServiceId> services,
            List<UUID> plans,
            List<UUID> options,
            List<RequestTypeId> requestTypes,
            List<CustomerCompanyId> companies,
            List<OrganizationId> organizations,
            List<UserId> users,
            List<ContractId> contracts) {}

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

    @Property(seed = "20261207", tries = 100, edgeCases = EdgeCasesMode.NONE)
    @Requirement(id = "I8", value = "サービスは、契約の規則が認める人、組織、顧客企業にだけ開き、契約は規則の言う範囲にだけ効く")
    void contractsAdmitExactlyWhomTheRulesAdmit(@ForAll("worlds") World world) {
        Ids ids = insert(world);
        ItServices itServices = mock(ItServices.class);
        when(itServices.openToEveryone())
                .thenReturn(world.open().stream().map(ids.services()::get).collect(Collectors.toSet()));
        JdbcPortalAudiences audiences =
                new JdbcPortalAudiences(JDBC, itServices, Clock.fixed(world.now(), ZoneOffset.UTC));

        for (int user = 0; user < USERS; user++) {
            assertThat(audiences.admitting(ids.users().get(user)))
                    .as("services admitting user %d", user)
                    .isEqualTo(map(world.admitting(user), ids.services()));
        }
        for (int service = 0; service < SERVICES; service++) {
            Set<UserId> customers = audiences.customersOf(ids.services().get(service));
            Set<UserId> scenarioCustomers = world.open().contains(service)
                    ? customers.stream().filter(ids.users()::contains).collect(Collectors.toSet())
                    : customers;
            assertThat(scenarioCustomers)
                    .as("customers of service %d", service)
                    .isEqualTo(map(world.customersOf(service), ids.users()));
            for (int organization = 0; organization < ORGANIZATIONS; organization++) {
                assertThat(audiences.admitsOrganization(
                                ids.services().get(service), ids.organizations().get(organization)))
                        .as("service %d admits organization %d", service, organization)
                        .isEqualTo(world.admitsOrganization(service, organization));
            }
            for (int company = 0; company < COMPANIES; company++) {
                assertThat(audiences.admitsCompany(
                                ids.services().get(service), ids.companies().get(company)))
                        .as("service %d admits company %d", service, company)
                        .isEqualTo(world.admitsCompany(service, company));
            }
            for (int user = 0; user < USERS; user++) {
                assertThat(audiences.withheldFrom(
                                ids.users().get(user), ids.services().get(service)))
                        .as("request types of service %d withheld from user %d", service, user)
                        .isEqualTo(map(world.withheldFrom(user, service), typesOf(service, ids)));
            }
        }
        for (int mask = 1; mask < 1 << SERVICES; mask++) {
            int handledMask = mask;
            Set<Integer> handled = IntStream.range(0, SERVICES)
                    .filter(s -> (handledMask & (1 << s)) != 0)
                    .boxed()
                    .collect(Collectors.toSet());
            CustomerReach expected = world.reachOf(handled)
                    .map(reach -> new CustomerReach(
                            false, map(reach.users(), ids.users()), map(reach.organizations(), ids.organizations())))
                    .orElse(CustomerReach.EVERYONE);
            assertThat(audiences.reachOf(map(handled, ids.services())))
                    .as("reach of services %s", handled)
                    .isEqualTo(expected);
        }
    }

    @Property(seed = "20261211", tries = 100, edgeCases = EdgeCasesMode.NONE)
    @Requirement(id = "I8")
    void contractsApplyAndGovernExactlyWhereTheRulesSay(@ForAll("worlds") World world) {
        Ids ids = insert(world);
        JdbcContracts contracts = new JdbcContracts(JDBC, Clock.fixed(world.now(), ZoneOffset.UTC));
        for (int user = 0; user < USERS; user++) {
            UserId customer = ids.users().get(user);
            Set<Integer> applying = applyingTo(world, user);
            assertThat(contracts.findApplyingTo(customer).stream()
                            .map(Contract::id)
                            .collect(Collectors.toSet()))
                    .as("contracts applying to user %d", user)
                    .isEqualTo(map(applying, ids.contracts()));
            for (int service = 0; service < SERVICES; service++) {
                int chosen = service;
                assertThat(contracts.findApplyingTo(customer, ids.services().get(service)).stream()
                                .map(Contract::id)
                                .collect(Collectors.toSet()))
                        .as("contracts of service %d applying to user %d", service, user)
                        .isEqualTo(map(
                                applying.stream()
                                        .filter(c -> world.contracts().get(c).service() == chosen)
                                        .collect(Collectors.toSet()),
                                ids.contracts()));
                Set<ContractId> expected = map(governing(world, user, service), ids.contracts());
                Optional<ContractId> found =
                        contracts.findGoverning(customer, ids.services().get(service));
                assertThat(found.isPresent())
                        .as("user %d has a governing contract for service %d", user, service)
                        .isEqualTo(!expected.isEmpty());
                assertThat(expected)
                        .as("governing contract of service %d for user %d", service, user)
                        .containsAll(found.stream().toList());
            }
        }
    }

    @Provide
    Arbitrary<World> worlds() {
        Arbitrary<Integer> services = Arbitraries.integers().between(0, SERVICES - 1);
        Arbitrary<Set<Integer>> optionSets =
                Arbitraries.integers().between(0, OPTIONS - 1).set().ofMaxSize(OPTIONS);
        Arbitrary<ContractSpec> contracts = Combinators.combine(
                        services,
                        Arbitraries.of(true, false),
                        Arbitraries.integers().between(0, ORGANIZATIONS - 1),
                        Arbitraries.integers().between(0, PLANS - 1),
                        optionSets,
                        Arbitraries.integers().between(-2, 2),
                        Arbitraries.integers().between(-1, 2))
                .as((service, withCompany, party, plan, options, start, length) -> new ContractSpec(
                        service, withCompany, withCompany ? party % COMPANIES : party, plan, options, start, length));
        Arbitrary<World> shape = Combinators.combine(
                        Arbitraries.of(ZONES),
                        Arbitraries.integers().between(0, 1).list().ofSize(SERVICES),
                        optionSets.list().ofSize(SERVICES * PLANS),
                        Arbitraries.integers().between(-1, OPTIONS - 1).list().ofSize(SERVICES * REQUEST_TYPES),
                        Arbitraries.integers().between(0, COMPANIES - 1).list().ofSize(ORGANIZATIONS),
                        Arbitraries.integers()
                                .between(0, ORGANIZATIONS - 1)
                                .set()
                                .ofMaxSize(ORGANIZATIONS)
                                .list()
                                .ofSize(USERS),
                        Arbitraries.of(true, true, false).list().ofSize(USERS),
                        Arbitraries.of(true, true, false).list().ofSize(USERS))
                .as((zone, departments, planOptions, required, companies, memberships, customer, active) -> new World(
                        zone,
                        departments,
                        planOptions,
                        required,
                        companies,
                        memberships,
                        customer,
                        active,
                        List.of(),
                        Set.of(),
                        Instant.EPOCH));
        return Combinators.combine(
                        shape,
                        contracts.list().ofMaxSize(6),
                        services.set().ofMaxSize(1),
                        Arbitraries.integers().between(0, 71))
                .as((world, chosen, open, hours) -> new World(
                        world.calendarZone(),
                        world.departmentOf(),
                        world.planOptions(),
                        world.requiredOption(),
                        world.companyOf(),
                        world.memberships(),
                        world.customer(),
                        world.active(),
                        chosen,
                        open,
                        ORIGIN.atStartOfDay(ZoneOffset.UTC).toInstant().plus(Duration.ofHours(hours))));
    }

    private static List<RequestTypeId> typesOf(int service, Ids ids) {
        return ids.requestTypes().subList(service * REQUEST_TYPES, (service + 1) * REQUEST_TYPES);
    }

    private static <T> Set<T> map(Set<Integer> indexes, List<T> ids) {
        return indexes.stream().map(ids::get).collect(Collectors.toSet());
    }

    private static Ids insert(World world) {
        List<UUID> departments = List.of(insertNamed("departments"), insertNamed("departments"));
        JDBC.sql("INSERT INTO department_calendars (department_id, time_zone) VALUES (:department, :zone)")
                .param("department", departments.get(0))
                .param("zone", world.calendarZone().getId())
                .update();
        List<ItServiceId> services = new ArrayList<>();
        List<UUID> plans = new ArrayList<>();
        List<UUID> options = new ArrayList<>();
        List<RequestTypeId> requestTypes = new ArrayList<>();
        for (int service = 0; service < SERVICES; service++) {
            UUID id = JDBC.sql("""
                            INSERT INTO services (key, name, department_id) VALUES (:key, :name, :department)
                            RETURNING id
                            """)
                    .param(
                            "key",
                            "P"
                                    + Integer.toString(SERVICE_KEYS.incrementAndGet(), 36)
                                            .toUpperCase(Locale.ROOT))
                    .param("name", UUID.randomUUID().toString())
                    .param("department", departments.get(world.departmentOf().get(service)))
                    .query(UUID.class)
                    .single();
            services.add(new ItServiceId(id));
            for (int option = 0; option < OPTIONS; option++) {
                options.add(JDBC.sql("""
                                INSERT INTO service_options (service_id, name, description) VALUES (:service, :name, '')
                                RETURNING id
                                """)
                        .param("service", id)
                        .param("name", "option " + option)
                        .query(UUID.class)
                        .single());
            }
            for (int plan = 0; plan < PLANS; plan++) {
                UUID planId = JDBC.sql("""
                                INSERT INTO service_plans (service_id, name, description, position)
                                VALUES (:service, :name, '', :position) RETURNING id
                                """)
                        .param("service", id)
                        .param("name", "plan " + plan)
                        .param("position", plan)
                        .query(UUID.class)
                        .single();
                plans.add(planId);
                for (int option : world.planOptions().get(service * PLANS + plan)) {
                    JDBC.sql("INSERT INTO service_plan_options (plan_id, option_id) VALUES (:plan, :option)")
                            .param("plan", planId)
                            .param("option", options.get(service * OPTIONS + option))
                            .update();
                }
            }
            for (int type = 0; type < REQUEST_TYPES; type++) {
                UUID typeId = JDBC.sql("""
                                INSERT INTO request_types (service_id, name, position) VALUES (:service, :name, :position)
                                RETURNING id
                                """)
                        .param("service", id)
                        .param("name", "type " + type)
                        .param("position", type)
                        .query(UUID.class)
                        .single();
                requestTypes.add(new RequestTypeId(typeId));
                int required = world.requiredOption().get(service * REQUEST_TYPES + type);
                if (required >= 0) {
                    JDBC.sql("INSERT INTO request_type_options (request_type_id, option_id) VALUES (:type, :option)")
                            .param("type", typeId)
                            .param("option", options.get(service * OPTIONS + required))
                            .update();
                }
            }
        }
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
        List<UserId> users = new ArrayList<>();
        for (int user = 0; user < USERS; user++) {
            UUID id = JDBC.sql("""
                            INSERT INTO users (email, display_name, role, deactivated_at)
                            VALUES (:email, 'someone', :role, :deactivated) RETURNING id
                            """)
                    .param("email", UUID.randomUUID() + "@example.com")
                    .param("role", world.customer().get(user) ? "CUSTOMER" : "AGENT")
                    .param(
                            "deactivated",
                            world.active().get(user)
                                    ? null
                                    : ORIGIN.atStartOfDay().atOffset(ZoneOffset.UTC))
                    .query(UUID.class)
                    .single();
            users.add(new UserId(id));
            for (int organization : world.memberships().get(user)) {
                JDBC.sql("INSERT INTO organization_members (organization_id, user_id) VALUES (:organization, :user)")
                        .param("organization", organizations.get(organization).value())
                        .param("user", id)
                        .update();
            }
        }
        List<ContractId> contracts = new ArrayList<>();
        for (ContractSpec contract : world.contracts()) {
            UUID id = JDBC.sql("""
                            INSERT INTO contracts (service_id, company_id, organization_id, starts_on, ends_on, plan_id)
                            VALUES (:service, :company, :organization, :starts, :ends, :plan) RETURNING id
                            """)
                    .param("service", services.get(contract.service()).value())
                    .param(
                            "company",
                            contract.withCompany()
                                    ? companies.get(contract.party()).value()
                                    : null)
                    .param(
                            "organization",
                            contract.withCompany()
                                    ? null
                                    : organizations.get(contract.party()).value())
                    .param("starts", ORIGIN.plusDays(contract.start()))
                    .param("ends", contract.length() < 0 ? null : ORIGIN.plusDays(contract.start() + contract.length()))
                    .param("plan", plans.get(contract.service() * PLANS + contract.plan()))
                    .query(UUID.class)
                    .single();
            contracts.add(new ContractId(id));
            for (int option : contract.options()) {
                JDBC.sql("INSERT INTO contract_options (contract_id, option_id) VALUES (:contract, :option)")
                        .param("contract", id)
                        .param("option", options.get(contract.service() * OPTIONS + option))
                        .update();
            }
        }
        return new Ids(services, plans, options, requestTypes, companies, organizations, users, contracts);
    }

    private static UUID insertNamed(String table) {
        return JDBC.sql("INSERT INTO " + table + " (name) VALUES (:name) RETURNING id")
                .param("name", UUID.randomUUID().toString())
                .query(UUID.class)
                .single();
    }
}
