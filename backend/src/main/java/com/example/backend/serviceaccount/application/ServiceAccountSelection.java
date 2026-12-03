package com.example.backend.serviceaccount.application;

import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.serviceaccount.domain.ServiceAccount;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceAccountSelection {

    private final ServiceAccounts accounts;

    public ServiceAccountSelection(ServiceAccounts accounts) {
        this.accounts = accounts;
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<ServiceAccount> choicesFor(User user) {
        return user.role() == Role.ADMIN ? accounts.findAll() : accounts.findByMember(user.id());
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Optional<ServiceAccount> choose(User user, Optional<ServiceAccountId> chosen) {
        return chosen.map(id -> choiceOf(choicesFor(user), id)
                .orElseThrow(() -> new NotFoundException("no service account " + id.value())));
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Visibility visibilityFor(User user, Optional<ServiceAccountId> chosen, Optional<ServiceAccountId> target) {
        List<ServiceAccount> choices = choicesFor(user);
        Optional<ServiceAccount> single = chosen.flatMap(id -> choiceOf(choices, id));
        if (single.isPresent()) {
            ServiceAccountId only = single.get().id();
            return Visibility.of(Set.of(only), Optional.of(only));
        }
        Set<ServiceAccountId> visible = choices.stream().map(ServiceAccount::id).collect(Collectors.toSet());
        Optional<ServiceAccountId> newRowsGoTo =
                target.filter(visible::contains).or(() -> soleMembership(user));
        return user.role() == Role.ADMIN ? Visibility.everything(newRowsGoTo) : Visibility.of(visible, newRowsGoTo);
    }

    @Anyone
    @Transactional(readOnly = true)
    public ServiceAccountId homeOf(UserId user) {
        return accounts.findByMember(user).stream()
                .findFirst()
                .orElseGet(accounts::defaultAccount)
                .id();
    }

    @Anyone
    @Transactional(readOnly = true)
    public List<ServiceAccountId> membershipsOf(UserId user) {
        return accounts.findByMember(user).stream().map(ServiceAccount::id).toList();
    }

    @Anyone
    @Transactional(readOnly = true)
    public boolean canSee(User user, ServiceAccountId account) {
        return user.role() == Role.ADMIN || membershipsOf(user.id()).contains(account);
    }

    @Anyone
    @Transactional(readOnly = true)
    public Visibility forRequestsWithoutAUser() {
        return Visibility.everything(Optional.of(accounts.defaultAccount().id()));
    }

    private Optional<ServiceAccountId> soleMembership(User user) {
        List<ServiceAccount> memberships = accounts.findByMember(user.id());
        return memberships.size() == 1 ? Optional.of(memberships.getFirst().id()) : Optional.empty();
    }

    private static Optional<ServiceAccount> choiceOf(List<ServiceAccount> choices, ServiceAccountId id) {
        return choices.stream().filter(account -> account.id().equals(id)).findFirst();
    }
}
