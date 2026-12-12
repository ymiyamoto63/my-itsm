package com.example.backend.itsm.change.application;

import com.example.backend.itsm.change.domain.ChangeRecord;
import com.example.backend.servicedesk.request.application.ChangeRisks;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.servicedesk.request.domain.RequestId;
import org.springframework.stereotype.Component;

@Component
class HighRiskChanges implements ChangeRisks {

    private final ChangeRecords records;

    HighRiskChanges(ChangeRecords records) {
        this.records = records;
    }

    @Override
    public boolean isHighRisk(RequestId change) {
        return records.find(change)
                .map(ChangeRecord::plan)
                .map(plan -> plan.risk() == ChangeRisk.HIGH)
                .orElse(false);
    }
}
