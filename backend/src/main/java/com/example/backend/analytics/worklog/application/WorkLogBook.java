package com.example.backend.analytics.worklog.application;

import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.analytics.worklog.domain.WorkLog;
import com.example.backend.analytics.worklog.domain.WorkLogDraft;
import com.example.backend.analytics.worklog.domain.WorkLogId;
import com.example.backend.analytics.worklog.domain.WorkReport;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class WorkLogBook {

    public static final int MAX_PER_REQUEST = 1_000;

    private final SupportDesks supportDesks;
    private final RequestChanges requests;
    private final WorkLogs logs;

    public WorkLogBook(SupportDesks supportDesks, RequestChanges requests, WorkLogs logs) {
        this.supportDesks = supportDesks;
        this.requests = requests;
        this.logs = logs;
    }

    @Transactional(readOnly = true)
    public List<WorkLog> forRequest(RequestKey key) {
        return logs.findFor(requests.get(key).id());
    }

    @Transactional
    public WorkLog log(User agent, RequestKey key, WorkLogDraft draft) {
        RequestId request = requests.get(key).id();
        if (logs.countFor(request) >= MAX_PER_REQUEST) {
            throw new InvalidInputException("a request has at most " + MAX_PER_REQUEST + " work logs");
        }
        return logs.insert(request, agent.id(), draft);
    }

    @Transactional
    public WorkLog change(User user, WorkLogId id, WorkLogDraft draft) {
        changeable(user, id);
        return logs.update(id, draft);
    }

    @Transactional
    public void delete(User user, WorkLogId id) {
        changeable(user, id);
        logs.delete(id);
    }

    @Transactional(readOnly = true)
    public WorkReport report(SupportDeskKey key, ReportPeriod period) {
        SupportDeskId supportDesk = supportDesks
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()))
                .id();
        return logs.report(supportDesk, period);
    }

    private void changeable(User user, WorkLogId id) {
        WorkLog log = logs.findById(id).orElseThrow(() -> new NotFoundException("no work log " + id.value()));
        if (!log.canBeChangedBy(user)) {
            throw new ForbiddenException("only the author or an admin can change a work log");
        }
    }
}
