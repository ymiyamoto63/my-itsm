package com.example.backend.servicedesk.servicefile.domain;

import com.example.backend.platform.itservice.domain.Readership;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ServiceFileDraft(
        String title,
        FileKind kind,
        Readership readership,
        @Nullable Instant expiresAt) {

    public ServiceFileDraft {
        title = Text.required(title, "title", 200);
    }

    public boolean needsApproval(boolean uploaderLeads) {
        return !uploaderLeads || readership.audience().reachesEveryCustomer();
    }

    public void checkExpiresAfter(Instant now) {
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            throw new InvalidInputException("a file must expire in the future");
        }
    }
}
