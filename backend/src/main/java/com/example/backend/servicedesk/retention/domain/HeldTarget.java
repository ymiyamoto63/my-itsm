package com.example.backend.servicedesk.retention.domain;

import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;

public sealed interface HeldTarget {

    String label();

    record Company(CustomerCompanyId id, String name) implements HeldTarget {

        @Override
        public String label() {
            return name;
        }
    }

    record Request(RequestKey key, String summary) implements HeldTarget {

        @Override
        public String label() {
            return key.value() + " " + summary;
        }
    }
}
