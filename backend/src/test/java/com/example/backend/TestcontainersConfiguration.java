package com.example.backend;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final int SMTP_PORT = 1025;
    static final int MAILPIT_API_PORT = 8025;

    static final String APP_DATABASE_USER = "app_user";
    static final String APP_DATABASE_PASSWORD = "app_user";

    @Bean
    @Primary
    TestClock testClock() {
        return new TestClock();
    }

    @Bean
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18.7-alpine"));
    }

    @Bean
    DynamicPropertyRegistrar postgresProperties(PostgreSQLContainer postgresContainer) {
        return registry -> {
            registry.add("spring.datasource.url", postgresContainer::getJdbcUrl);
            registry.add("spring.datasource.username", () -> APP_DATABASE_USER);
            registry.add("spring.datasource.password", () -> APP_DATABASE_PASSWORD);
            registry.add("spring.flyway.user", postgresContainer::getUsername);
            registry.add("spring.flyway.password", postgresContainer::getPassword);
        };
    }

    @Bean
    GenericContainer<?> mailpitContainer() {
        return new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.29.7"))
                .withExposedPorts(SMTP_PORT, MAILPIT_API_PORT)
                .withEnv("MP_SMTP_DISABLE_RDNS", "true")
                .waitingFor(Wait.forHttp("/livez").forPort(MAILPIT_API_PORT));
    }

    @Bean
    DynamicPropertyRegistrar mailpitProperties(GenericContainer<?> mailpitContainer) {
        return registry -> {
            registry.add("spring.mail.host", mailpitContainer::getHost);
            registry.add("spring.mail.port", () -> mailpitContainer.getMappedPort(SMTP_PORT));
            registry.add(
                    "mailpit.url",
                    () -> "http://" + mailpitContainer.getHost() + ":"
                            + mailpitContainer.getMappedPort(MAILPIT_API_PORT));
        };
    }
}
