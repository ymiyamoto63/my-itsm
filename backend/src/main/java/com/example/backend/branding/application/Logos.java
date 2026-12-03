package com.example.backend.branding.application;

import com.example.backend.branding.domain.Logo;
import java.time.Instant;
import java.util.Optional;

public interface Logos {

    Optional<Logo> find();

    Optional<Instant> updatedAt();

    void save(Logo logo);

    boolean delete();
}
