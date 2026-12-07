package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.SourceFileId;
import com.example.backend.platform.identity.domain.UserId;
import java.net.URI;
import java.util.Optional;

public interface AssistantFiles {

    boolean isConnected();

    Optional<URI> linkFor(UserId endUser, SourceFileId file);
}
