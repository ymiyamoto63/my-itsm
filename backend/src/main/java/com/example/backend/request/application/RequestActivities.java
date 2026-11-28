package com.example.backend.request.application;

import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.RequestId;
import java.util.List;
import java.util.Map;

public interface RequestActivities {

    Activity record(RequestId request, Participant actor, ActivityChange change);

    List<Activity> findByRequest(RequestId request);

    Map<RequestId, List<Activity>> findByRequests(List<RequestId> requests);
}
