package com.example.backend.integration.assistant;

import com.example.backend.integration.assistant.application.AssistantFiles;
import com.example.backend.integration.assistant.domain.SourceFileId;
import com.example.backend.platform.identity.domain.UserId;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Primary;

@TestComponent
@Primary
public class ScriptedAssistantFiles implements AssistantFiles {

    private final Map<String, URI> links = new HashMap<>();
    private boolean connected;

    public void share(UserId reader, SourceFileId file, URI link) {
        connected = true;
        links.put(reader.value() + "/" + file.value(), link);
    }

    public void disconnect() {
        connected = false;
        links.clear();
    }

    @Override
    public boolean isConnected() {
        return connected;
    }

    @Override
    public Optional<URI> linkFor(UserId endUser, SourceFileId file) {
        return Optional.ofNullable(links.get(endUser.value() + "/" + file.value()));
    }
}
