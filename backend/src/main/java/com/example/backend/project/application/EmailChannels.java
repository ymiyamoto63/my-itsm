package com.example.backend.project.application;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.project.domain.EmailChannel;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import java.util.Collection;
import java.util.Optional;

public interface EmailChannels {

    Optional<EmailChannel> find(ProjectKey project);

    Optional<ProjectKey> findProjectReceiving(Collection<EmailAddress> addresses);

    void save(ProjectId project, EmailChannel channel);

    void delete(ProjectId project);
}
