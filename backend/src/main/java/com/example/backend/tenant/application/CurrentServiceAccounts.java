package com.example.backend.tenant.application;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public final class CurrentServiceAccounts {

    private static final ThreadLocal<@Nullable Visibility> VISIBILITY = new ThreadLocal<>();

    private CurrentServiceAccounts() {}

    public static Optional<Visibility> get() {
        return Optional.ofNullable(VISIBILITY.get());
    }

    public static ServiceAccountId requireTarget() {
        return get().flatMap(Visibility::target)
                .orElseThrow(() -> new InvalidInputException("choose one service account for the new record"));
    }

    public static CurrentTenant.Scope enter(Visibility visibility) {
        Visibility previous = VISIBILITY.get();
        VISIBILITY.set(visibility);
        return () -> VISIBILITY.set(previous);
    }

    public static CurrentTenant.Scope leave() {
        Visibility previous = VISIBILITY.get();
        VISIBILITY.remove();
        return () -> VISIBILITY.set(previous);
    }

    public record Visibility(boolean all, Set<ServiceAccountId> serviceAccounts, Optional<ServiceAccountId> target) {

        public Visibility {
            serviceAccounts = Set.copyOf(serviceAccounts);
            if (target.isPresent() && !all && !serviceAccounts.contains(target.get())) {
                throw new IllegalArgumentException("a new row must go to a visible service account");
            }
        }

        public static Visibility everything(Optional<ServiceAccountId> target) {
            return new Visibility(true, Set.of(), target);
        }

        public static Visibility of(Set<ServiceAccountId> serviceAccounts, Optional<ServiceAccountId> target) {
            return new Visibility(false, serviceAccounts, target);
        }

        public boolean shows(ServiceAccountId serviceAccount) {
            return all || serviceAccounts.contains(serviceAccount);
        }

        public String setting() {
            if (all) {
                return "all";
            }
            return String.join(
                    ",",
                    serviceAccounts.stream()
                            .map(id -> id.value().toString())
                            .sorted()
                            .toList());
        }
    }
}
