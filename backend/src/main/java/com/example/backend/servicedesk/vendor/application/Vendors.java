package com.example.backend.servicedesk.vendor.application;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.vendor.domain.Vendor;
import com.example.backend.servicedesk.vendor.domain.VendorId;
import com.example.backend.servicedesk.vendor.domain.VendorTicket;
import java.util.List;
import java.util.Optional;

public interface Vendors {

    List<Vendor> list();

    Optional<Vendor> find(VendorId id);

    boolean nameTaken(String name, VendorId except);

    void save(Vendor vendor);

    boolean inUse(VendorId id);

    void remove(VendorId id);

    Optional<VendorTicket> ticketOf(RequestId request);

    void record(RequestId request, VendorId vendor, String reference);

    void clear(RequestId request);
}
