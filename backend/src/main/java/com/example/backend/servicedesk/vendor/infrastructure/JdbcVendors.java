package com.example.backend.servicedesk.vendor.infrastructure;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.vendor.application.Vendors;
import com.example.backend.servicedesk.vendor.domain.Vendor;
import com.example.backend.servicedesk.vendor.domain.VendorId;
import com.example.backend.servicedesk.vendor.domain.VendorTicket;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcVendors implements Vendors {

    private final JdbcClient jdbc;

    JdbcVendors(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Vendor> list() {
        return jdbc.sql("SELECT id, name, contact FROM vendors ORDER BY name, id")
                .query(JdbcVendors::vendor)
                .list();
    }

    @Override
    public Optional<Vendor> find(VendorId id) {
        return jdbc.sql("SELECT id, name, contact FROM vendors WHERE id = :id")
                .param("id", id.value())
                .query(JdbcVendors::vendor)
                .optional();
    }

    @Override
    public boolean nameTaken(String name, VendorId except) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM vendors WHERE name = :name AND id <> :id)")
                .param("name", name)
                .param("id", except.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public void save(Vendor vendor) {
        jdbc.sql("""
                        INSERT INTO vendors (id, name, contact) VALUES (:id, :name, :contact)
                        ON CONFLICT (id) DO UPDATE SET name = excluded.name, contact = excluded.contact
                        """)
                .param("id", vendor.id().value())
                .param("name", vendor.name())
                .param("contact", vendor.contact())
                .update();
    }

    @Override
    public boolean inUse(VendorId id) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM request_vendors WHERE vendor_id = :id)")
                .param("id", id.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public void remove(VendorId id) {
        jdbc.sql("DELETE FROM vendors WHERE id = :id").param("id", id.value()).update();
    }

    @Override
    public Optional<VendorTicket> ticketOf(RequestId request) {
        return jdbc.sql("""
                        SELECT v.id, v.name, v.contact, t.reference
                        FROM request_vendors t JOIN vendors v ON v.id = t.vendor_id
                        WHERE t.request_id = :request
                        """)
                .param("request", request.value())
                .query((rs, row) -> new VendorTicket(vendor(rs, row), rs.getString("reference")))
                .optional();
    }

    @Override
    public void record(RequestId request, VendorId vendor, String reference) {
        jdbc.sql("""
                        INSERT INTO request_vendors (request_id, vendor_id, reference)
                        VALUES (:request, :vendor, :reference)
                        ON CONFLICT (request_id) DO UPDATE SET vendor_id = excluded.vendor_id,
                            reference = excluded.reference
                        """)
                .param("request", request.value())
                .param("vendor", vendor.value())
                .param("reference", reference)
                .update();
    }

    @Override
    public void clear(RequestId request) {
        jdbc.sql("DELETE FROM request_vendors WHERE request_id = :request")
                .param("request", request.value())
                .update();
    }

    private static Vendor vendor(ResultSet rs, int row) throws SQLException {
        return new Vendor(new VendorId(rs.getObject("id", UUID.class)), rs.getString("name"), rs.getString("contact"));
    }
}
