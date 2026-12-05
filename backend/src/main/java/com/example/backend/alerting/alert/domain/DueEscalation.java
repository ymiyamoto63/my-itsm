package com.example.backend.alerting.alert.domain;

import com.example.backend.platform.supportdesk.domain.SupportDeskKey;

public record DueEscalation(AlertId alert, SupportDeskKey supportDesk, int position, EscalationStep step) {}
