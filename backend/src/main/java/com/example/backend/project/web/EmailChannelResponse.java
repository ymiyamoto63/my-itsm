package com.example.backend.project.web;

import com.example.backend.project.domain.EmailChannel;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

record EmailChannelResponse(
        @Nullable EmailChannelBody channel, @Nullable String domain) {

    static EmailChannelResponse of(Optional<EmailChannel> channel, Optional<String> domain) {
        return new EmailChannelResponse(channel.map(EmailChannelBody::of).orElse(null), domain.orElse(null));
    }
}
