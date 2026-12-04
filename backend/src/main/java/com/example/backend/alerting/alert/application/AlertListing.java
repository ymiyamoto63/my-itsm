package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.Alert;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import java.util.List;
import java.util.Map;

public record AlertListing(List<Alert> alerts, Map<UserId, User> people) {}
