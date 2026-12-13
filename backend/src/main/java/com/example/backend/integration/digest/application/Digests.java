package com.example.backend.integration.digest.application;

import com.example.backend.integration.digest.domain.DigestSetting;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.team.domain.TeamId;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface Digests {

    Optional<DigestSetting> find(UserId staff);

    void save(UserId staff, DigestSetting setting);

    void delete(UserId staff);

    List<Subscription> subscriptions();

    boolean claim(UserId staff, LocalDate day);

    boolean claim(TeamId team, LocalDate day);

    record Subscription(UserId staff, DigestSetting setting) {}
}
