package com.example.backend.identity.application;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface Users {

    Optional<UserAccount> findAccountByEmail(EmailAddress email);

    Optional<User> findById(UserId id);

    List<User> findByRoles(Collection<Role> roles);
}
