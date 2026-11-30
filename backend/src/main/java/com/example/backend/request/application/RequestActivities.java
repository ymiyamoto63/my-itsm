package com.example.backend.request.application;

import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.ActivityId;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.RequestId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface RequestActivities {

    Activity record(RequestId request, Actor actor, ActivityChange change);

    List<Activity> findByRequest(RequestId request);

    Map<RequestId, List<Activity>> findByRequests(List<RequestId> requests);

    Optional<Activity> find(RequestId request, ActivityId id);

    void replaceComment(ActivityId id, ActivityChange.Commented comment);
}
