package com.example.backend.configuration.contract.domain;

import java.util.UUID;

public record ContractParty(Kind kind, UUID id, String name) {

    public enum Kind {
        COMPANY,
        ORGANIZATION
    }
}
