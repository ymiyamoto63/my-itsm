package com.example.backend.identity.application;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Users {

    Optional<UserAccount> findAccountByEmail(EmailAddress email);

    Optional<UserAccount> findAccountById(UserId id);

    Optional<User> findById(UserId id);

    List<User> findByRoles(Collection<Role> roles);

    Map<Role, Long> countActiveByRole();

    List<UserAccount> search(String text, @Nullable Role role, int limit);

    List<User> searchActive(String text, Role role, int limit);

    boolean anyoneSignedUpAs(Role role);

    User insert(EmailAddress email, String displayName, Role role);

    void update(UserId id, String displayName, Role role);

    void setDeactivated(UserId id, boolean deactivated);

    void setPasswordHash(UserId id, String passwordHash);
}
