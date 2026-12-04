package com.example.backend.selfservice.knowledge.web;

import jakarta.validation.constraints.NotNull;

record FeedbackRequest(@NotNull Boolean helpful) {}
