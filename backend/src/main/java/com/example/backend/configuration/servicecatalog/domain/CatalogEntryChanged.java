package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record CatalogEntryChanged(User actor, String service, List<SettingChange> changes) {}
