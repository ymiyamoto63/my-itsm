package com.example.backend.platform.team.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.Map;
import java.util.Set;

@FunctionalInterface
public interface Workload {

    Map<UserId, Integer> openRequests(Set<UserId> people);
}
