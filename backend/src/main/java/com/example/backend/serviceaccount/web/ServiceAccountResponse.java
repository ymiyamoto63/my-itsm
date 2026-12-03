package com.example.backend.serviceaccount.web;

import com.example.backend.serviceaccount.domain.ServiceAccount;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ServiceAccountResponse(
        UUID id,
        String name,
        @Nullable PlaceResponse site,
        @Nullable PlaceResponse department,
        boolean isDefault) {

    static ServiceAccountResponse of(ServiceAccount account) {
        return new ServiceAccountResponse(
                account.id().value(),
                account.name(),
                account.site() == null ? null : PlaceResponse.of(account.site()),
                account.department() == null ? null : PlaceResponse.of(account.department()),
                account.isDefault());
    }
}
