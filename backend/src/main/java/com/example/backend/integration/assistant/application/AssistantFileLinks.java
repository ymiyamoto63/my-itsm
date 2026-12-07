package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.SourceFileId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.net.URI;
import org.springframework.stereotype.Service;

@Service
@StaffOnly
public class AssistantFileLinks {

    private final AssistantSettingsStore settings;
    private final AssistantFiles files;

    AssistantFileLinks(AssistantSettingsStore settings, AssistantFiles files) {
        this.settings = settings;
        this.files = files;
    }

    public URI open(User reader, SourceFileId file) {
        if (!settings.enabled() || !files.isConnected()) {
            throw new NotFoundException("no such file");
        }
        return files.linkFor(reader.id(), file).orElseThrow(() -> new NotFoundException("no such file"));
    }
}
