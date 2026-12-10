package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetAttribute;
import com.example.backend.configuration.asset.domain.AssetDraft;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetImportResult;
import com.example.backend.configuration.asset.domain.AssetImportRow;
import com.example.backend.configuration.asset.domain.AssetName;
import com.example.backend.configuration.asset.domain.AssetType;
import com.example.backend.configuration.asset.domain.ImportProblem;
import com.example.backend.configuration.asset.domain.RowProblem;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AssetImport {

    public static final int MAX_ROWS = 1_000;

    private final Assets assets;
    private final AssetTypes types;
    private final Users users;
    private final VisibleAssets visible;
    private final Organizations organizations;

    public AssetImport(
            Assets assets, AssetTypes types, Users users, VisibleAssets visible, Organizations organizations) {
        this.assets = assets;
        this.types = types;
        this.users = users;
        this.visible = visible;
        this.organizations = organizations;
    }

    @Transactional(readOnly = true)
    public AssetImportResult check(User viewer, List<AssetImportRow> rows) {
        Checked checked = checkAll(viewer, rows);
        return new AssetImportResult(rows.size(), 0, checked.problems());
    }

    @Transactional
    public AssetImportResult apply(User viewer, List<AssetImportRow> rows) {
        Checked checked = checkAll(viewer, rows);
        if (!checked.problems().isEmpty()) {
            return new AssetImportResult(rows.size(), 0, checked.problems());
        }
        List<AssetId> inserted = checked.ready().stream()
                .map(asset -> assets.insert(
                        asset.type().id(), asset.name(), asset.owner(), asset.customer(), asset.attributes()))
                .toList();
        return new AssetImportResult(rows.size(), inserted.size(), List.of());
    }

    private Checked checkAll(User viewer, List<AssetImportRow> rows) {
        if (rows.size() > MAX_ROWS) {
            throw new InvalidInputException("an import has at most " + MAX_ROWS + " rows");
        }
        Context context = new Context(
                types.findAll().stream().collect(Collectors.toMap(type -> key(type.name()), Function.identity())),
                visible.customerScopesOf(viewer).stream()
                        .collect(Collectors.toMap(
                                scope -> scope.kind() + ":" + key(scope.name()), CustomerScope::ref, (a, b) -> a)),
                visible.reachOf(viewer),
                assets.findNamed(rows.stream().map(AssetImportRow::name).toList()),
                new HashSet<>(),
                new HashMap<>());
        List<RowProblem> problems = new ArrayList<>();
        List<ReadyAsset> ready = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            int row = index + 1;
            Outcome outcome = check(rows.get(index), context);
            if (outcome.problem() != null) {
                problems.add(new RowProblem(row, outcome.problem()));
            } else if (outcome.asset() != null) {
                ready.add(outcome.asset());
            }
        }
        return new Checked(problems, ready);
    }

    private Outcome check(AssetImportRow row, Context context) {
        AssetType type = context.types().get(key(row.type()));
        if (type == null) {
            return Outcome.of(ImportProblem.UNKNOWN_TYPE);
        }
        String name = row.name().strip();
        if (name.isEmpty()) {
            return Outcome.of(ImportProblem.NAME_MISSING);
        }
        if (name.codePointCount(0, name.length()) > AssetDraft.NAME_LIMIT) {
            return Outcome.of(ImportProblem.NAME_TOO_LONG);
        }
        if (!row.company().isBlank() && !row.organization().isBlank()) {
            return Outcome.of(ImportProblem.TWO_CUSTOMERS);
        }
        Customer customer = customerOf(row, context);
        if (!customer.known()) {
            return Outcome.of(ImportProblem.UNKNOWN_CUSTOMER);
        }
        CustomerScopeId scope = customer.scope();
        for (Map.Entry<String, String> value : row.attributes().entrySet()) {
            if (!type.attributes().contains(value.getKey())) {
                return Outcome.of(ImportProblem.UNKNOWN_ATTRIBUTE);
            }
            String stripped = value.getValue().strip();
            if (stripped.codePointCount(0, stripped.length()) > AssetDraft.VALUE_LIMIT) {
                return Outcome.of(ImportProblem.VALUE_TOO_LONG);
            }
        }
        Optional<Owner> owner = ownerOf(row.owner(), context);
        if (owner.isEmpty()) {
            return Outcome.of(ImportProblem.UNKNOWN_OWNER);
        }
        User user = owner.get().user();
        if (scope != null && !owner.get().belongsTo(scope)) {
            return Outcome.of(ImportProblem.OWNER_OUTSIDE_CUSTOMER);
        }
        AssetName assetName = new AssetName(type.id(), scope, name);
        if (context.taken().contains(assetName)) {
            return Outcome.of(ImportProblem.NAME_TAKEN);
        }
        if (!context.seen().add(assetName)) {
            return Outcome.of(ImportProblem.DUPLICATE_IN_FILE);
        }
        List<AssetAttribute> attributes =
                new AssetDraft(type.id(), name, null, scope, row.attributes()).attributesOf(type);
        return new Outcome(null, new ReadyAsset(type, name, user == null ? null : user.id(), scope, attributes));
    }

    private static Customer customerOf(AssetImportRow row, Context context) {
        if (!row.company().isBlank()) {
            return Customer.of(context.customers().get(CustomerScope.Kind.COMPANY + ":" + key(row.company())));
        }
        if (!row.organization().isBlank()) {
            return Customer.of(
                    context.customers().get(CustomerScope.Kind.ORGANIZATION + ":" + key(row.organization())));
        }
        return new Customer(true, null);
    }

    private Optional<Owner> ownerOf(String typed, Context context) {
        if (typed.isBlank()) {
            return Optional.of(new Owner(null, null));
        }
        return context.owners()
                .computeIfAbsent(
                        key(typed),
                        email -> EmailAddress.parse(email)
                                .flatMap(users::findAccountByEmail)
                                .map(UserAccount::user)
                                .filter(user ->
                                        user.role().isStaff() || context.reach().reaches(user.id()))
                                .map(user -> new Owner(
                                        user, user.role().isStaff() ? null : organizations.membershipsOf(user.id()))));
    }

    private static String key(String text) {
        return text.strip().toLowerCase(Locale.ROOT);
    }

    private record Context(
            Map<String, AssetType> types,
            Map<String, CustomerScopeId> customers,
            CustomerReach reach,
            Set<AssetName> taken,
            Set<AssetName> seen,
            Map<String, Optional<Owner>> owners) {}

    private record Customer(boolean known, @Nullable CustomerScopeId scope) {

        static Customer of(@Nullable CustomerScopeId found) {
            return new Customer(found != null, found);
        }
    }

    private record Owner(@Nullable User user, @Nullable Memberships memberships) {

        boolean belongsTo(CustomerScopeId scope) {
            return memberships == null || memberships.include(scope);
        }
    }

    private record ReadyAsset(
            AssetType type,
            String name,
            @Nullable UserId owner,
            @Nullable CustomerScopeId customer,
            List<AssetAttribute> attributes) {}

    private record Outcome(
            @Nullable ImportProblem problem, @Nullable ReadyAsset asset) {

        static Outcome of(ImportProblem problem) {
            return new Outcome(problem, null);
        }
    }

    private record Checked(List<RowProblem> problems, List<ReadyAsset> ready) {}
}
