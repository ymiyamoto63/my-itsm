package com.example.backend.servicedesk.vendor.domain;

import com.example.backend.shared.domain.InvalidInputException;

public record Vendor(VendorId id, String name, String contact) {

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_CONTACT_LENGTH = 500;

    public Vendor {
        name = name.strip();
        contact = contact.strip();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new InvalidInputException("a vendor is named in 1 to " + MAX_NAME_LENGTH + " characters");
        }
        if (contact.length() > MAX_CONTACT_LENGTH) {
            throw new InvalidInputException("a vendor's contact fits in " + MAX_CONTACT_LENGTH + " characters");
        }
    }

    public String describe() {
        return contact.isEmpty() ? name : name + " (" + contact + ")";
    }
}
