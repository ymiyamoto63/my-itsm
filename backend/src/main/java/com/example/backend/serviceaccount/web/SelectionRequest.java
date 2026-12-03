package com.example.backend.serviceaccount.web;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

record SelectionRequest(@Nullable UUID serviceAccountId) {}
