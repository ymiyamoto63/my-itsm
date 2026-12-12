package com.example.backend.servicedesk.vendor.domain;

import com.example.backend.shared.domain.InvalidInputException;

public record VendorTicket(Vendor vendor, String reference) {

    public static final int MAX_REFERENCE_LENGTH = 100;

    public VendorTicket {
        reference = reference.strip();
        if (reference.length() > MAX_REFERENCE_LENGTH) {
            throw new InvalidInputException("a vendor's ticket number fits in " + MAX_REFERENCE_LENGTH + " characters");
        }
    }
}
