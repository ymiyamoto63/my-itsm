package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.supportdesk.domain.EmailChannel;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record EmailChannelBody(@NotNull String address, @NotNull UUID requestTypeId) {

    static EmailChannelBody of(EmailChannel channel) {
        return new EmailChannelBody(
                channel.address().value(), channel.requestTypeId().value());
    }

    EmailChannel toChannel() {
        EmailAddress parsed = EmailAddress.parse(address)
                .orElseThrow(() -> new InvalidInputException("the address for email is not an email address"));
        return new EmailChannel(parsed, new RequestTypeId(requestTypeId));
    }
}
