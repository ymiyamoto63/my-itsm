package com.example.backend.servicedesk.retention.domain;

import com.example.backend.shared.domain.InvalidInputException;

final class RetentionPolicyProof {

    private RetentionPolicyProof() {}

    static void keptYearsStayInRange(int requestYears, int attachmentYears, int serviceFileDays, int endedCompanyDays) {
        RetentionPolicy policy;
        try {
            policy = new RetentionPolicy(requestYears, attachmentYears, serviceFileDays, endedCompanyDays);
        } catch (InvalidInputException refused) {
            return;
        }
        assert policy.requestYears() >= 1 && policy.requestYears() <= 30;
        assert policy.attachmentYears() >= 1 && policy.attachmentYears() <= policy.requestYears();
    }

    static void keptDaysStayInRange(int requestYears, int attachmentYears, int serviceFileDays, int endedCompanyDays) {
        RetentionPolicy policy;
        try {
            policy = new RetentionPolicy(requestYears, attachmentYears, serviceFileDays, endedCompanyDays);
        } catch (InvalidInputException refused) {
            return;
        }
        assert policy.serviceFileDays() >= 0 && policy.serviceFileDays() <= 3650;
        assert policy.endedCompanyDays() >= 0 && policy.endedCompanyDays() <= 3650;
    }

    static void somePolicyIsAccepted(int requestYears, int attachmentYears, int serviceFileDays, int endedCompanyDays) {
        try {
            new RetentionPolicy(requestYears, attachmentYears, serviceFileDays, endedCompanyDays);
        } catch (InvalidInputException refused) {
            return;
        }
        assert false;
    }
}
