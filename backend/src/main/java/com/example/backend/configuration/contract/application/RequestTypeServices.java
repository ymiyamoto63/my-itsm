package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.contract.domain.RequestTypeLink;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface RequestTypeServices {

    Optional<RequestTypeLink> linkOf(RequestTypeId type);

    void assign(RequestTypeId type, @Nullable RequestTypeLink link);
}
