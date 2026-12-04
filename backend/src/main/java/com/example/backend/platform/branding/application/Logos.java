package com.example.backend.platform.branding.application;

import com.example.backend.platform.branding.domain.Logo;
import java.time.Instant;
import java.util.Optional;

public interface Logos {

    Optional<Logo> find();

    Optional<Instant> updatedAt();

    void save(Logo logo);

    boolean delete();
}
