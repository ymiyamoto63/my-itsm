package com.example.backend.tenant.infrastructure;

import com.example.backend.tenant.domain.TenantId;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TenantDataSourceConfiguration {

    @Bean
    DataSource dataSource(DataSourceProperties properties) {
        return new TenantDataSource(
                properties
                        .initializeDataSourceBuilder()
                        .type(HikariDataSource.class)
                        .build(),
                () -> TenantId.DEFAULT);
    }
}
