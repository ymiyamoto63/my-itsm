package com.example.backend.platform.department.domain;

import com.example.backend.platform.identity.domain.Participant;

public record DepartmentMember(Participant person, DepartmentRole role) {}
