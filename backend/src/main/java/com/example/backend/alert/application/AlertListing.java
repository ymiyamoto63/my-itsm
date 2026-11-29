package com.example.backend.alert.application;

import com.example.backend.alert.domain.Alert;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.util.List;
import java.util.Map;

public record AlertListing(List<Alert> alerts, Map<UserId, User> people) {}
