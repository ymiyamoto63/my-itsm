package com.example.backend.alerting.oncall.application;

import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.alerting.oncall.domain.OnCallShift;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record OnCallSchedule(
        @Nullable OnCallRotation rotation, ZoneId zone, List<OnCallShift> timeline, Map<UserId, User> people) {}
