package com.example.backend.integration.digest.application;

import com.example.backend.integration.digest.domain.DigestSetting;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.StaffOnly;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class DigestDesk {

    private final Digests digests;

    DigestDesk(Digests digests) {
        this.digests = digests;
    }

    @Transactional(readOnly = true)
    public Optional<DigestSetting> setting(User staff) {
        return digests.find(staff.id());
    }

    @Transactional
    public DigestSetting save(User staff, DigestSetting setting) {
        digests.save(staff.id(), setting);
        return setting;
    }

    @Transactional
    public void stop(User staff) {
        digests.delete(staff.id());
    }
}
