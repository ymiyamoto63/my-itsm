package com.example.backend.configuration.asset.infrastructure;

import com.example.backend.configuration.asset.application.Assets;
import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetAttribute;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetName;
import com.example.backend.configuration.asset.domain.AssetOwner;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcAssets implements Assets {

    private static final TypeReference<List<AssetAttribute>> ATTRIBUTES = new TypeReference<>() {};

    private static final String SELECT = """
            SELECT a.id, a.type_id, t.name AS type_name, a.name, a.attributes, a.created_at, a.updated_at,
                   a.owner_id, owner.display_name AS owner_name, owner.email AS owner_email,
                   a.company_id, company.name AS company_name,
                   a.organization_id, organization.name AS organization_name
            FROM assets a
            JOIN asset_types t ON t.id = a.type_id
            LEFT JOIN users owner ON owner.id = a.owner_id
            LEFT JOIN customer_companies company ON company.id = a.company_id
            LEFT JOIN organizations organization ON organization.id = a.organization_id
            """;

    static final String SERVED = """
            ((owner.role IS DISTINCT FROM 'CUSTOMER' OR a.owner_id = ANY(:served))
             AND (a.organization_id IS NULL OR a.organization_id = ANY(:organizations))
             AND (a.company_id IS NULL OR EXISTS (
                      SELECT 1 FROM organizations served
                      WHERE served.company_id = a.company_id AND served.id = ANY(:organizations))))
            """;

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    JdbcAssets(JdbcClient jdbc, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public List<Asset> search(String query, @Nullable AssetTypeId type, CustomerReach reach, int limit) {
        return jdbc.sql(SELECT + """
                        WHERE (CAST(:type AS uuid) IS NULL OR a.type_id = :type)
                          AND (:everyone OR
                        """ + SERVED + """
                          )
                          AND (:query = ''
                               OR strpos(lower(a.name), lower(:query)) > 0
                               OR strpos(lower(COALESCE(company.name, organization.name, '')), lower(:query)) > 0
                               OR strpos(lower(COALESCE(owner.display_name, '')), lower(:query)) > 0
                               OR strpos(lower(COALESCE(owner.email, '')), lower(:query)) > 0
                               OR EXISTS (SELECT 1 FROM jsonb_array_elements(a.attributes) attribute
                                          WHERE strpos(lower(attribute ->> 'value'), lower(:query)) > 0))
                        ORDER BY lower(t.name), lower(a.name)
                        LIMIT :limit
                        """)
                .param("type", type == null ? null : type.value())
                .param("everyone", reach.everyone())
                .param("served", served(reach))
                .param("organizations", organizations(reach))
                .param("query", query)
                .param("limit", limit)
                .query(this::asset)
                .list();
    }

    @Override
    public Optional<Asset> findById(AssetId id) {
        return jdbc.sql(SELECT + "WHERE a.id = :id")
                .param("id", id.value())
                .query(this::asset)
                .optional();
    }

    @Override
    public List<Asset> findByIds(Collection<AssetId> ids) {
        return jdbc.sql(SELECT + "WHERE a.id = ANY(:ids) ORDER BY lower(t.name), lower(a.name)")
                .param("ids", ids.stream().map(AssetId::value).toArray(UUID[]::new))
                .query(this::asset)
                .list();
    }

    @Override
    public Set<AssetName> findNamed(Collection<String> names) {
        return Set.copyOf(jdbc.sql("""
                        SELECT type_id, company_id, organization_id, name
                        FROM assets
                        WHERE lower(name) = ANY(:names)
                        """)
                .param(
                        "names",
                        names.stream()
                                .map(name -> name.strip().toLowerCase(Locale.ROOT))
                                .toArray(String[]::new))
                .query((rs, row) -> new AssetName(
                        new AssetTypeId(rs.getObject("type_id", UUID.class)),
                        customerOf(rs.getObject("company_id", UUID.class), rs.getObject("organization_id", UUID.class)),
                        rs.getString("name")))
                .list());
    }

    private static @Nullable CustomerScopeId customerOf(@Nullable UUID company, @Nullable UUID organization) {
        if (company != null) {
            return new CustomerScopeId(CustomerScope.Kind.COMPANY, company);
        }
        return organization == null ? null : new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, organization);
    }

    @Override
    public AssetId insert(
            AssetTypeId type,
            String name,
            @Nullable UserId owner,
            @Nullable CustomerScopeId customer,
            List<AssetAttribute> attributes) {
        try {
            return new AssetId(jdbc.sql("""
                            INSERT INTO assets (type_id, name, owner_id, company_id, organization_id, attributes)
                            VALUES (:type, :name, :owner, :company, :organization, CAST(:attributes AS jsonb))
                            RETURNING id
                            """)
                    .param("type", type.value())
                    .param("name", name)
                    .param("owner", owner == null ? null : owner.value())
                    .param("company", idOf(customer, CustomerScope.Kind.COMPANY))
                    .param("organization", idOf(customer, CustomerScope.Kind.ORGANIZATION))
                    .param("attributes", json.writeValueAsString(attributes))
                    .query(UUID.class)
                    .single());
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public void update(
            AssetId id,
            AssetTypeId type,
            String name,
            @Nullable UserId owner,
            @Nullable CustomerScopeId customer,
            List<AssetAttribute> attributes) {
        try {
            jdbc.sql("""
                            UPDATE assets
                            SET type_id = :type, name = :name, owner_id = :owner,
                                company_id = :company, organization_id = :organization,
                                attributes = CAST(:attributes AS jsonb), updated_at = :now
                            WHERE id = :id
                            """)
                    .param("now", OffsetDateTime.now(clock))
                    .param("id", id.value())
                    .param("type", type.value())
                    .param("name", name)
                    .param("owner", owner == null ? null : owner.value())
                    .param("company", idOf(customer, CustomerScope.Kind.COMPANY))
                    .param("organization", idOf(customer, CustomerScope.Kind.ORGANIZATION))
                    .param("attributes", json.writeValueAsString(attributes))
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public List<Asset> findHeldBy(UserId user, Memberships memberships) {
        return jdbc.sql(SELECT + """
                        WHERE a.owner_id = :user
                           OR a.organization_id = ANY(:organizations)
                           OR a.company_id = ANY(:companies)
                        ORDER BY lower(COALESCE(company.name, organization.name, '')), lower(t.name), lower(a.name)
                        """)
                .param("user", user.value())
                .param(
                        "organizations",
                        memberships.organizations().stream()
                                .map(OrganizationId::value)
                                .toArray(UUID[]::new))
                .param(
                        "companies",
                        memberships.companies().stream()
                                .map(CustomerCompanyId::value)
                                .toArray(UUID[]::new))
                .query(this::asset)
                .list();
    }

    @Override
    public void delete(AssetId id) {
        jdbc.sql("DELETE FROM assets WHERE id = :id").param("id", id.value()).update();
    }

    @Override
    public int deleteHeldByCompany(CustomerCompanyId company) {
        return jdbc.sql("""
                        DELETE FROM assets
                        WHERE company_id = :company
                           OR organization_id IN (SELECT id FROM organizations WHERE company_id = :company)
                        """).param("company", company.value()).update();
    }

    @Override
    public Set<AssetId> hiddenAmong(Collection<AssetId> ids, CustomerReach reach) {
        if (reach.everyone() || ids.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(jdbc.sql("""
                        SELECT a.id FROM assets a
                        LEFT JOIN users owner ON owner.id = a.owner_id
                        WHERE a.id = ANY(:ids) AND NOT
                        """ + SERVED)
                .param("ids", ids.stream().map(AssetId::value).toArray(UUID[]::new))
                .param("served", served(reach))
                .param("organizations", organizations(reach))
                .query((rs, rowNum) -> new AssetId(rs.getObject("id", UUID.class)))
                .list());
    }

    static UUID[] served(CustomerReach reach) {
        return reach.customers().stream().map(UserId::value).toArray(UUID[]::new);
    }

    static UUID[] organizations(CustomerReach reach) {
        return reach.organizations().stream().map(OrganizationId::value).toArray(UUID[]::new);
    }

    private static @Nullable UUID idOf(@Nullable CustomerScopeId customer, CustomerScope.Kind kind) {
        return customer != null && customer.kind() == kind ? customer.id() : null;
    }

    private static @Nullable CustomerScope customerOf(ResultSet rs) throws SQLException {
        UUID company = rs.getObject("company_id", UUID.class);
        if (company != null) {
            return new CustomerScope(CustomerScope.Kind.COMPANY, company, rs.getString("company_name"));
        }
        UUID organization = rs.getObject("organization_id", UUID.class);
        return organization == null
                ? null
                : new CustomerScope(CustomerScope.Kind.ORGANIZATION, organization, rs.getString("organization_name"));
    }

    private Asset asset(ResultSet rs, int rowNum) throws SQLException {
        UUID owner = rs.getObject("owner_id", UUID.class);
        return new Asset(
                new AssetId(rs.getObject("id", UUID.class)),
                new AssetTypeId(rs.getObject("type_id", UUID.class)),
                rs.getString("type_name"),
                rs.getString("name"),
                owner == null
                        ? null
                        : new AssetOwner(new UserId(owner), rs.getString("owner_name"), rs.getString("owner_email")),
                customerOf(rs),
                json.readValue(rs.getString("attributes"), ATTRIBUTES),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }

    private static ConflictException nameTaken(String name) {
        return new ConflictException("an asset of this type is already named " + name);
    }
}
