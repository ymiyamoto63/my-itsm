package com.example.backend.alerting.alert.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class Recipients {

    private final Users users;

    Recipients(Users users) {
        this.users = users;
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
