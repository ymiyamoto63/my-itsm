package com.example.backend.oncall.application;

import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.oncall.domain.OnCallRotation;
import com.example.backend.oncall.domain.OnCallShift;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record OnCallSchedule(
        @Nullable OnCallRotation rotation, ZoneId zone, List<OnCallShift> timeline, Map<UserId, User> people) {}
