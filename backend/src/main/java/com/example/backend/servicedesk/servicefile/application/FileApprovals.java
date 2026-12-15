package com.example.backend.servicedesk.servicefile.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.platform.workflow.domain.ApprovalScope;
import com.example.backend.platform.workflow.domain.ApprovalStep;
import com.example.backend.platform.workflow.domain.Approver;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.approval.application.RequestApprovals;
import com.example.backend.servicedesk.request.application.Attachments;
import com.example.backend.servicedesk.request.application.RequestRaising;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityRecorded;
import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import com.example.backend.servicedesk.request.domain.ApprovalRequested;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.servicefile.domain.FileState;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileDraft;
import com.example.backend.shared.domain.ConflictException;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class FileApprovals {

    private final ItServiceAdministration itServices;
    private final ItServiceWorkflows workflows;
    private final RequestRaising raising;
    private final RequestApprovals approvals;
    private final Attachments attachments;
    private final ServiceFiles files;
    private final ApplicationEventPublisher events;

    FileApprovals(
            ItServiceAdministration itServices,
            ItServiceWorkflows workflows,
            RequestRaising raising,
            RequestApprovals approvals,
            Attachments attachments,
            ServiceFiles files,
            ApplicationEventPublisher events) {
        this.itServices = itServices;
        this.workflows = workflows;
        this.raising = raising;
        this.approvals = approvals;
        this.attachments = attachments;
        this.files = files;
        this.events = events;
    }

    RequestId request(User uploader, ItServiceKey key, ServiceFileDraft draft, Attachment file, List<User> approvers) {
        RequestType type = itServices.listRequestTypes(key).stream()
                .filter(candidate -> candidate.workCategory() == WorkCategory.CHANGE && !candidate.standardChange())
                .findFirst()
                .orElseThrow(() -> new ConflictException(key.value() + " has no change request type to approve files"));
        ServiceRequest raised = raising.raise(
                uploader,
                key,
                type.id(),
                "配布ファイルの公開: " + draft.title(),
                "ファイル: " + file.fileName() + "\n公開範囲: "
                        + label(draft.readership().audience()),
                Priority.MEDIUM);
        StatusId resolution = workflows.find(key).resolution().id();
        approvals.close(raised.id());
        approvals.open(
                raised.id(),
                raised.status().id(),
                new ApprovalStep(
                        approvers.stream()
                                .map(approver -> new Approver(Participant.of(approver), approver.email()))
                                .toList(),
                        1,
                        resolution,
                        resolution,
                        ApprovalScope.EVERY_REQUEST));
        attachments.attachToRequest(raised.id(), List.of(file));
        events.publishEvent(new ApprovalRequested(
                raised, approvers.stream().map(Participant::of).toList()));
        return raised.id();
    }

    private static String label(Audience audience) {
        return switch (audience) {
            case PUBLIC -> "一般公開";
            case CONTRACTED -> "サービスを契約している顧客";
            case CUSTOMERS -> "指定した顧客";
            case STAFF -> "スタッフだけ";
        };
    }

    @EventListener
    void recorded(ActivityRecorded event) {
        if (event.activity().change() instanceof ActivityChange.ApprovalDecided decided) {
            files.findAwaiting(event.request().id())
                    .ifPresent(file -> files.conclude(
                            file,
                            decided.decision() == ApprovalDecision.APPROVED
                                    ? FileState.PUBLISHED
                                    : FileState.DECLINED));
        }
    }
}
