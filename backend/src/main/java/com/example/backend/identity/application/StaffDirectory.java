package com.example.backend.identity.application;

import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StaffDirectory {

    private static final Set<Role> STAFF = EnumSet.of(Role.AGENT, Role.ADMIN);

    private final UserDirectory users;

    public StaffDirectory(UserDirectory users) {
        this.users = users;
    }

    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    @Transactional(readOnly = true)
    public List<User> listStaff() {
        return users.findByRoles(STAFF);
    }

    @Transactional(readOnly = true)
    public Optional<User> findStaff(UserId id) {
        return users.findById(id).filter(user -> STAFF.contains(user.role()));
    }
}
