package com.example.backend.alert.application;

import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class Recipients {

    private final Users users;
    private final ServiceAccountSelection serviceAccounts;

    Recipients(Users users, ServiceAccountSelection serviceAccounts) {
        this.users = users;
        this.serviceAccounts = serviceAccounts;
    }

    boolean canSee(UserId id, ServiceAccountId serviceAccount) {
        return users.findById(id)
                .filter(user -> serviceAccounts.canSee(user, serviceAccount))
                .isPresent();
    }

    Optional<UserId> active(Optional<UserId> candidate) {
        return candidate.filter(id -> users.findAccountById(id)
                .filter(account -> !account.deactivated())
                .isPresent());
    }

    List<UserId> admins() {
        return users.findByRoles(List.of(Role.ADMIN)).stream().map(User::id).toList();
    }
}
