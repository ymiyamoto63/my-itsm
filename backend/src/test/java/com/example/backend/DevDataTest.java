package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

class DevDataTest extends ApiTest {

    private static final String DATABASE = "dev_data_check";

    @Autowired
    private Environment environment;

    @Test
    void theDevelopmentDataLoadsOnTheLatestSchema() throws SQLException {
        String url = environment.getRequiredProperty("spring.datasource.url");
        String owner = environment.getRequiredProperty("spring.flyway.user");
        String password = environment.getRequiredProperty("spring.flyway.password");
        try (Connection connection = DriverManager.getConnection(url, owner, password);
                Statement statement = connection.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS " + DATABASE);
            statement.execute("CREATE DATABASE " + DATABASE);
        }
        Flyway flyway = Flyway.configure()
                .dataSource(url.replaceFirst("/[^/?]+(\\?|$)", "/" + DATABASE + "$1"), owner, password)
                .locations("classpath:db/migration", "classpath:db/dev")
                .placeholders(Map.of(
                        "appDatabaseUser", environment.getRequiredProperty("spring.datasource.username"),
                        "appDatabasePassword", environment.getRequiredProperty("spring.datasource.password")))
                .load();

        assertThat(flyway.migrate().success).isTrue();
    }
}
