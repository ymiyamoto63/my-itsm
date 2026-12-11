package com.example.backend.itsm.change.application;

import com.example.backend.itsm.change.domain.ChangeFreeze;
import com.example.backend.itsm.change.domain.ChangeFreezeId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ChangeFreezes {

    List<ChangeFreeze> findBetween(Instant from, Instant to);

    Optional<ChangeFreeze> find(ChangeFreezeId id);

    void add(ChangeFreeze freeze);

    void remove(ChangeFreezeId id);
}
