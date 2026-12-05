package com.example.backend.analytics.worklog.application;

import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.analytics.worklog.domain.WorkLog;
import com.example.backend.analytics.worklog.domain.WorkLogDraft;
import com.example.backend.analytics.worklog.domain.WorkLogId;
import com.example.backend.analytics.worklog.domain.WorkReport;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;
import java.util.Optional;

public interface WorkLogs {

    List<WorkLog> findFor(RequestId request);

    int countFor(RequestId request);

    Optional<WorkLog> findById(WorkLogId id);

    WorkLog insert(RequestId request, UserId author, WorkLogDraft draft);

    WorkLog update(WorkLogId id, WorkLogDraft draft);

    void delete(WorkLogId id);

    WorkReport report(SupportDeskId supportDesk, ReportPeriod period);
}
