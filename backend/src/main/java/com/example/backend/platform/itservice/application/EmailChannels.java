package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.itservice.domain.EmailChannel;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.Collection;
import java.util.Optional;

public interface EmailChannels {

    Optional<EmailChannel> find(ItServiceKey itService);

    Optional<ItServiceKey> findItServiceReceiving(Collection<EmailAddress> addresses);

    void save(ItServiceId itService, EmailChannel channel);

    void delete(ItServiceId itService);
}
