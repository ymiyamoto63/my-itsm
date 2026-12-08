package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.OAuthClients;
import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.OAuthClientId;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOAuthClients implements OAuthClients {

    private final JdbcClient jdbc;

    JdbcOAuthClients(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public OAuthClient insert(OAuthClient client) {
        jdbc.sql("INSERT INTO oauth_clients (id, name, redirect_uris, secret_hash) VALUES (:id, :name, :uris, :secret)")
                .param("id", client.id().value())
                .param("name", client.name())
                .param("uris", client.redirectUris().stream().map(URI::toString).toArray(String[]::new))
                .param("secret", client.secretHash())
                .update();
        return client;
    }

    @Override
    public Optional<OAuthClient> find(OAuthClientId id) {
        return jdbc.sql("SELECT id, name, redirect_uris, secret_hash FROM oauth_clients WHERE id = :id")
                .param("id", id.value())
                .query(JdbcOAuthClients::client)
                .optional();
    }

    private static OAuthClient client(ResultSet rs, int rowNum) throws SQLException {
        String[] uris = (String[]) rs.getArray("redirect_uris").getArray();
        return new OAuthClient(
                new OAuthClientId(rs.getString("id")),
                rs.getString("name"),
                Arrays.stream(uris).map(URI::create).toList(),
                rs.getString("secret_hash"));
    }
}
