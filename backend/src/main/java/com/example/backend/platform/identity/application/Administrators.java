package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.UserId;
import java.util.Set;

public interface Administrators {

    Set<UserId> all();
}
