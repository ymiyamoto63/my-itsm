package com.example.backend.servicedesk.vendor.application;

import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.vendor.domain.Vendor;
import com.example.backend.servicedesk.vendor.domain.VendorId;
import com.example.backend.servicedesk.vendor.domain.VendorTicket;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestVendors {

    private final RequestChanges requests;
    private final Vendors vendors;

    public RequestVendors(RequestChanges requests, Vendors vendors) {
        this.requests = requests;
        this.vendors = vendors;
    }

    @Transactional(readOnly = true)
    public Optional<VendorTicket> ticketOf(RequestKey key) {
        return vendors.ticketOf(requests.get(key).id());
    }

    @Transactional
    public VendorTicket record(RequestKey key, VendorId vendorId, String reference) {
        ServiceRequest request = requests.editable(key);
        Vendor vendor =
                vendors.find(vendorId).orElseThrow(() -> new InvalidInputException("no vendor " + vendorId.value()));
        VendorTicket ticket = new VendorTicket(vendor, reference);
        vendors.record(request.id(), vendor.id(), ticket.reference());
        return ticket;
    }

    @Transactional
    public void clear(RequestKey key) {
        vendors.clear(requests.editable(key).id());
    }
}
