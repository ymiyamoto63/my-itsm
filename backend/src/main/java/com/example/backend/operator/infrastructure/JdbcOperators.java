package com.example.backend.operator.infrastructure;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.operator.application.OperatorAccount;
import com.example.backend.operator.application.Operators;
import com.example.backend.operator.domain.Operator;
import com.example.backend.operator.domain.OperatorId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOperators implements Operators {

    private static final String SELECT = "SELECT id, email, display_name, password_hash FROM operators ";

    private final JdbcClient jdbc;

    JdbcOperators(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<OperatorAccount> findByEmail(EmailAddress email) {
        return jdbc.sql(SELECT + "WHERE email = :email")
                .param("email", email.value())
                .query(JdbcOperators::account)
                .optional();
    }

    @Override
    public Optional<OperatorAccount> find(OperatorId id) {
        return jdbc.sql(SELECT + "WHERE id = :id")
                .param("id", id.value())
                .query(JdbcOperators::account)
                .optional();
    }

    @Override
    public void insert(EmailAddress email, String displayName, String passwordHash) {
        jdbc.sql("INSERT INTO operators (email, display_name, password_hash) VALUES (:email, :name, :hash)")
                .param("email", email.value())
                .param("name", displayName)
                .param("hash", passwordHash)
                .update();
    }

    @Override
    public void setPasswordHash(OperatorId id, String passwordHash) {
        jdbc.sql("UPDATE operators SET password_hash = :hash WHERE id = :id")
                .param("id", id.value())
                .param("hash", passwordHash)
                .update();
    }

    private static OperatorAccount account(ResultSet row, int number) throws SQLException {
        return new OperatorAccount(
                new Operator(
                        new OperatorId(row.getObject("id", UUID.class)),
                        new EmailAddress(row.getString("email")),
                        row.getString("display_name")),
                row.getString("password_hash"));
    }
}
