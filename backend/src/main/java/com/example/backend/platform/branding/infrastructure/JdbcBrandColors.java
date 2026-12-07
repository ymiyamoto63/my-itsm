package com.example.backend.platform.branding.infrastructure;

import com.example.backend.platform.branding.application.BrandColors;
import com.example.backend.platform.branding.domain.BrandColor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcBrandColors implements BrandColors {

    private final JdbcClient jdbc;

    JdbcBrandColors(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public BrandColor current() {
        return BrandColor.valueOf(
                jdbc.sql("SELECT color FROM branding").query(String.class).single());
    }

    @Override
    public void change(BrandColor color) {
        jdbc.sql("UPDATE branding SET color = :color")
                .param("color", color.name())
                .update();
    }
}
