package com.example.backend.identity.application;

import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface UserDirectory {

    List<User> findByRoles(Set<Role> roles);

    Optional<User> findById(UserId id);
}
