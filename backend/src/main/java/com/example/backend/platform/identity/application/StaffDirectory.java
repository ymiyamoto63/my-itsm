package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class StaffDirectory {

    private final Users users;

    public StaffDirectory(Users users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<User> listStaff() {
        return users.findByRoles(Role.staff());
    }

    @Transactional(readOnly = true)
    public Optional<User> findStaff(UserId id) {
        return users.findById(id).filter(user -> user.role().isStaff());
    }
}
