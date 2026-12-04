package com.example.backend.platform.branding.infrastructure;

import com.example.backend.platform.branding.application.DeskNames;
import com.example.backend.platform.branding.domain.DeskName;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDeskNames implements DeskNames {

    private final JdbcClient jdbc;

    JdbcDeskNames(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public DeskName current() {
        return new DeskName(
                jdbc.sql("SELECT name FROM branding").query(String.class).single());
    }

    @Override
    public void rename(DeskName name) {
        jdbc.sql("UPDATE branding SET name = :name").param("name", name.value()).update();
    }
}
