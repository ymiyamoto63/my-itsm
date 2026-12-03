package com.example.backend.serviceaccount.web;

import com.example.backend.serviceaccount.domain.ServiceAccount;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record SelectionResponse(
        List<ServiceAccountResponse> choices, @Nullable UUID selected) {

    static SelectionResponse of(List<ServiceAccount> choices, Optional<ServiceAccountId> selected) {
        return new SelectionResponse(
                choices.stream().map(ServiceAccountResponse::of).toList(),
                selected.map(ServiceAccountId::value).orElse(null));
    }
}
