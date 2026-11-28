package com.example.backend.identity.infrastructure;

import com.example.backend.identity.application.UserDirectory;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUserDirectory implements UserDirectory {

    private static final String SELECT = "SELECT id, email, display_name, role FROM users ";

    private final JdbcClient jdbc;

    JdbcUserDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<User> findByRoles(Set<Role> roles) {
        return jdbc.sql(SELECT + "WHERE role IN (:roles) ORDER BY display_name, email")
                .param("roles", roles.stream().map(Role::name).toList())
                .query(JdbcUserDirectory::map)
                .list();
    }

    @Override
    public Optional<User> findById(UserId id) {
        return jdbc.sql(SELECT + "WHERE id = :id")
                .param("id", id.value())
                .query(JdbcUserDirectory::map)
                .optional();
    }

    private static User map(ResultSet rs, int rowNum) throws SQLException {
        return new User(
                new UserId(rs.getObject("id", UUID.class)),
                new EmailAddress(rs.getString("email")),
                rs.getString("display_name"),
                Role.valueOf(rs.getString("role")));
    }
}
