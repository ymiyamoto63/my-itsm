package com.example.backend.servicedesk.retention.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.retention.application.AppliedPolicy;
import com.example.backend.servicedesk.retention.application.RetentionPolicies;
import com.example.backend.servicedesk.retention.domain.RetentionPolicy;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRetentionPolicies implements RetentionPolicies {

    private final JdbcClient jdbc;

    JdbcRetentionPolicies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<AppliedPolicy> find() {
        return jdbc.sql(
                        "SELECT request_years, attachment_years, service_file_days, ended_company_days, set_by FROM retention_policies")
                .query((rs, row) -> new AppliedPolicy(
                        new RetentionPolicy(
                                rs.getInt("request_years"),
                                rs.getInt("attachment_years"),
                                rs.getInt("service_file_days"),
                                rs.getInt("ended_company_days")),
                        new UserId(rs.getObject("set_by", UUID.class))))
                .optional();
    }

    @Override
    public void save(RetentionPolicy policy, UserId setBy) {
        jdbc.sql("""
                        INSERT INTO retention_policies
                            (request_years, attachment_years, service_file_days, ended_company_days, set_by)
                        VALUES (:requestYears, :attachmentYears, :serviceFileDays, :endedCompanyDays, :setBy)
                        ON CONFLICT (id) DO UPDATE SET request_years = EXCLUDED.request_years,
                            attachment_years = EXCLUDED.attachment_years,
                            service_file_days = EXCLUDED.service_file_days,
                            ended_company_days = EXCLUDED.ended_company_days,
                            set_by = EXCLUDED.set_by
                        """)
                .param("requestYears", policy.requestYears())
                .param("attachmentYears", policy.attachmentYears())
                .param("serviceFileDays", policy.serviceFileDays())
                .param("endedCompanyDays", policy.endedCompanyDays())
                .param("setBy", setBy.value())
                .update();
    }

    @Override
    public void clear() {
        jdbc.sql("DELETE FROM retention_policies").update();
    }
}
