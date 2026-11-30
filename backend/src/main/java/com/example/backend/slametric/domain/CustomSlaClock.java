package com.example.backend.slametric.domain;

import com.example.backend.request.domain.SlaClock;
import java.time.Duration;

public record CustomSlaClock(String metric, SlaClock.Phase phase, Duration goal, Duration elapsed) {}
