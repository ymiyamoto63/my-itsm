package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public interface Users {

    Optional<UserAccount> findAccountByEmail(EmailAddress email);

    Optional<UserAccount> findAccountById(UserId id);

    Optional<User> findById(UserId id);

    List<User> findByRoles(Collection<Role> roles);

    List<UserAccount> search(String text, @Nullable Role role, int limit);

    List<User> searchActive(String text, Role role, int limit);

    List<User> searchActiveAmong(String text, Role role, Set<UserId> among, int limit);

    User insert(EmailAddress email, String displayName, Role role);

    void update(UserId id, String displayName, Role role);

    void changeRoles(Set<UserId> ids, Role role);

    void setDeactivated(UserId id, boolean deactivated);

    void setPasswordHash(UserId id, String passwordHash);
}
