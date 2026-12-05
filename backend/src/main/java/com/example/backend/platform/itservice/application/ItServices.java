package com.example.backend.platform.itservice.application;

import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceDetails;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ItServices {

    List<ItService> findAll();

    Optional<ItService> findByKey(ItServiceKey key);

    ItService insert(ItServiceKey key, ItServiceDetails details);

    void update(ItService itService);

    Set<ItServiceId> openToEveryone();
}
