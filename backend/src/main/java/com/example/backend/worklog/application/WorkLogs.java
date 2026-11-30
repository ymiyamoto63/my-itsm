package com.example.backend.worklog.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.report.domain.ReportPeriod;
import com.example.backend.request.domain.RequestId;
import com.example.backend.worklog.domain.WorkLog;
import com.example.backend.worklog.domain.WorkLogDraft;
import com.example.backend.worklog.domain.WorkLogId;
import com.example.backend.worklog.domain.WorkReport;
import java.util.List;
import java.util.Optional;

public interface WorkLogs {

    List<WorkLog> findFor(RequestId request);

    int countFor(RequestId request);

    Optional<WorkLog> findById(WorkLogId id);

    WorkLog insert(RequestId request, UserId author, WorkLogDraft draft);

    WorkLog update(WorkLogId id, WorkLogDraft draft);

    void delete(WorkLogId id);

    WorkReport report(ProjectId project, ReportPeriod period);
}
