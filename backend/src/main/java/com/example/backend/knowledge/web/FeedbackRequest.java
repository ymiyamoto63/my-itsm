package com.example.backend.knowledge.web;

import jakarta.validation.constraints.NotNull;

record FeedbackRequest(@NotNull Boolean helpful) {}
