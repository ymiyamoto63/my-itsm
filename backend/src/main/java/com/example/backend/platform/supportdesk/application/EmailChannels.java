package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.supportdesk.domain.EmailChannel;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.Collection;
import java.util.Optional;

public interface EmailChannels {

    Optional<EmailChannel> find(SupportDeskKey supportDesk);

    Optional<SupportDeskKey> findSupportDeskReceiving(Collection<EmailAddress> addresses);

    void save(SupportDeskId supportDesk, EmailChannel channel);

    void delete(SupportDeskId supportDesk);
}
