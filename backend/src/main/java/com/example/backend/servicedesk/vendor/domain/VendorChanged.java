package com.example.backend.servicedesk.vendor.domain;

import com.example.backend.platform.identity.domain.User;
import org.jspecify.annotations.Nullable;

public record VendorChanged(
        User actor, @Nullable Vendor before, @Nullable Vendor after) {}
