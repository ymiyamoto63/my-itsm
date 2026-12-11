package com.example.backend.servicedesk.retention.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

public record RetentionPolicy(int requestYears, int attachmentYears, int serviceFileDays, int endedCompanyDays) {

    public static final int MAX_YEARS = 30;
    public static final int MAX_DAYS = 3650;

    public RetentionPolicy {
        if (requestYears < 1 || requestYears > MAX_YEARS) {
            throw new InvalidInputException("requests are kept 1 to " + MAX_YEARS + " years");
        }
        if (attachmentYears < 1 || attachmentYears > requestYears) {
            throw new InvalidInputException("attachments are kept at least 1 year and not longer than requests");
        }
        if (serviceFileDays < 0 || serviceFileDays > MAX_DAYS) {
            throw new InvalidInputException("service files are kept 0 to " + MAX_DAYS + " days after they expire");
        }
        if (endedCompanyDays < 0 || endedCompanyDays > MAX_DAYS) {
            throw new InvalidInputException(
                    "data of a company is kept 0 to " + MAX_DAYS + " days after its last contract ends");
        }
    }

    public PurgeCutoffs cutoffs(Instant now, ZoneId zone) {
        return new PurgeCutoffs(
                now.atZone(zone).minusYears(requestYears).toInstant(),
                now.atZone(zone).minusYears(attachmentYears).toInstant(),
                now.minus(serviceFileDays, ChronoUnit.DAYS),
                now.atZone(zone).toLocalDate().minusDays(endedCompanyDays));
    }
}
