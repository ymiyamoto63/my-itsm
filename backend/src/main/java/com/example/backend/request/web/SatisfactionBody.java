package com.example.backend.request.web;

import com.example.backend.request.domain.Satisfaction;
import java.time.Instant;

record SatisfactionBody(int rating, String comment, Instant ratedAt) {

    static SatisfactionBody of(Satisfaction satisfaction) {
        return new SatisfactionBody(satisfaction.rating(), satisfaction.comment(), satisfaction.ratedAt());
    }
}
