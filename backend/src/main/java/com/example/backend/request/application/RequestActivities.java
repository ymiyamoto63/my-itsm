package com.example.backend.request.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.RequestId;
import java.util.List;

public interface RequestActivities {

    void record(RequestId request, UserId actor, ActivityChange change);

    List<Activity> findByRequest(RequestId request);
}
