package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskDetails;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.List;
import java.util.Optional;

public interface SupportDesks {

    List<SupportDesk> findAll();

    Optional<SupportDesk> findByKey(SupportDeskKey key);

    SupportDesk insert(SupportDeskKey key, SupportDeskDetails details);

    void update(SupportDesk supportDesk);
}
