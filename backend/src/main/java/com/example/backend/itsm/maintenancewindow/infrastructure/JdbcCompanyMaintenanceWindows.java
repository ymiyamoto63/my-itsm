package com.example.backend.itsm.maintenancewindow.infrastructure;

import com.example.backend.itsm.maintenancewindow.application.CompanyMaintenanceWindows;
import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindow;
import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindows;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCompanyMaintenanceWindows implements CompanyMaintenanceWindows {

    private record Row(CustomerCompanyId company, MaintenanceWindow window) {}

    private final JdbcClient jdbc;

    JdbcCompanyMaintenanceWindows(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public MaintenanceWindows find(CustomerCompanyId company) {
        return findAll(List.of(company)).getOrDefault(company, new MaintenanceWindows(List.of()));
    }

    @Override
    public Map<CustomerCompanyId, MaintenanceWindows> findAll(Collection<CustomerCompanyId> companies) {
        if (companies.isEmpty()) {
            return Map.of();
        }
        return jdbc
                .sql("""
                        SELECT company_id, day_of_week, starts_at, ends_at FROM maintenance_windows
                        WHERE company_id = ANY(:companies)
                        """)
                .param(
                        "companies",
                        companies.stream().map(CustomerCompanyId::value).toArray(UUID[]::new))
                .query((rs, row) -> new Row(
                        new CustomerCompanyId(rs.getObject("company_id", UUID.class)),
                        new MaintenanceWindow(
                                DayOfWeek.valueOf(rs.getString("day_of_week")),
                                rs.getObject("starts_at", LocalTime.class),
                                rs.getObject("ends_at", LocalTime.class))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Row::company,
                        Collectors.collectingAndThen(
                                Collectors.mapping(Row::window, Collectors.toList()), MaintenanceWindows::new)));
    }

    @Override
    public void replace(CustomerCompanyId company, MaintenanceWindows windows) {
        jdbc.sql("DELETE FROM maintenance_windows WHERE company_id = :company")
                .param("company", company.value())
                .update();
        for (MaintenanceWindow window : windows.windows()) {
            jdbc.sql("""
                            INSERT INTO maintenance_windows (company_id, day_of_week, starts_at, ends_at)
                            VALUES (:company, :day, :start, :end)
                            """)
                    .param("company", company.value())
                    .param("day", window.day().name())
                    .param("start", window.start())
                    .param("end", window.end())
                    .update();
        }
    }
}
