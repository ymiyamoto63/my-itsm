package com.example.backend.dataexport.infrastructure;

import com.example.backend.dataexport.application.TableWriter;
import com.example.backend.dataexport.application.TenantData;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTenantData implements TenantData {

    private static final int FETCH_SIZE = 500;

    private final JdbcClient jdbc;
    private final JdbcTemplate rows;

    JdbcTenantData(JdbcClient jdbc, JdbcTemplate template) {
        this.jdbc = jdbc;
        this.rows = new JdbcTemplate(Objects.requireNonNull(template.getDataSource()));
        this.rows.setFetchSize(FETCH_SIZE);
    }

    @Override
    public void copyTo(TableWriter writer) {
        for (String table : tenantTables()) {
            writer.table(table);
            rows.query(
                    "SELECT (to_jsonb(t) - ?::text[])::text FROM " + quoted(table) + " t",
                    (RowCallbackHandler) row -> writer.row(row.getString(1)),
                    new Object[] {hashedColumns(table)});
        }
    }

    private List<String> tenantTables() {
        return jdbc.sql("""
                        SELECT c.table_name
                        FROM information_schema.columns c
                        JOIN information_schema.tables t
                            ON t.table_schema = c.table_schema AND t.table_name = c.table_name
                        WHERE c.table_schema = 'public' AND c.column_name = 'tenant_id' AND t.table_type = 'BASE TABLE'
                        ORDER BY c.table_name
                        """).query((row, number) -> row.getString(1)).list();
    }

    private String[] hashedColumns(String table) {
        return jdbc.sql("""
                        SELECT column_name
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = :table
                            AND column_name LIKE '%\\_hash'
                        """)
                .param("table", table)
                .query((row, number) -> row.getString(1))
                .list()
                .toArray(String[]::new);
    }

    private String quoted(String table) {
        return jdbc.sql("SELECT format('%I', :table)")
                .param("table", table)
                .query(String.class)
                .single();
    }
}
