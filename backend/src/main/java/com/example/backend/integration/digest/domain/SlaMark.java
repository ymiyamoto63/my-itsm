package com.example.backend.integration.digest.domain;

import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaCondition;
import java.util.List;

public enum SlaMark {
    BREACHED("[期限切れ] "),
    AT_RISK("[期限間近] "),
    NONE("");

    private final String label;

    SlaMark(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean needsAttention() {
        return this != NONE;
    }

    public static SlaMark of(List<SlaClock> clocks) {
        if (SlaCondition.BREACHED.matches(clocks)) {
            return BREACHED;
        }
        return SlaCondition.AT_RISK.matches(clocks) ? AT_RISK : NONE;
    }
}
