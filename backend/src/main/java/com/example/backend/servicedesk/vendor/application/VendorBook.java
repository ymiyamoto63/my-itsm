package com.example.backend.servicedesk.vendor.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.vendor.domain.Vendor;
import com.example.backend.servicedesk.vendor.domain.VendorChanged;
import com.example.backend.servicedesk.vendor.domain.VendorId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class VendorBook {

    private final Vendors vendors;
    private final ApplicationEventPublisher events;

    public VendorBook(Vendors vendors, ApplicationEventPublisher events) {
        this.vendors = vendors;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Vendor> list() {
        return vendors.list();
    }

    @AdminOnly
    @Transactional
    public Vendor add(String name, String contact, User actor) {
        Vendor vendor = new Vendor(new VendorId(UUID.randomUUID()), name, contact);
        save(vendor);
        events.publishEvent(new VendorChanged(actor, null, vendor));
        return vendor;
    }

    @AdminOnly
    @Transactional
    public Vendor change(VendorId id, String name, String contact, User actor) {
        Vendor before = existing(id);
        Vendor after = new Vendor(id, name, contact);
        save(after);
        if (!after.equals(before)) {
            events.publishEvent(new VendorChanged(actor, before, after));
        }
        return after;
    }

    @AdminOnly
    @Transactional
    public void remove(VendorId id, User actor) {
        Vendor vendor = existing(id);
        if (vendors.inUse(id)) {
            throw new ConflictException(vendor.name() + " is recorded on a request");
        }
        vendors.remove(id);
        events.publishEvent(new VendorChanged(actor, vendor, null));
    }

    private void save(Vendor vendor) {
        if (vendors.nameTaken(vendor.name(), vendor.id())) {
            throw new ConflictException("a vendor is already named " + vendor.name());
        }
        vendors.save(vendor);
    }

    private Vendor existing(VendorId id) {
        return vendors.find(id).orElseThrow(() -> new NotFoundException("no vendor " + id.value()));
    }
}
