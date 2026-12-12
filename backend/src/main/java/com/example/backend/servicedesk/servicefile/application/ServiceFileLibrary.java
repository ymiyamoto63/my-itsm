package com.example.backend.servicedesk.servicefile.application;

import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.application.Readers;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.Reader;
import com.example.backend.servicedesk.request.application.Attachments;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentFile;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.servicefile.domain.FileState;
import com.example.backend.servicedesk.servicefile.domain.FoundServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileContent;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileDraft;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileId;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SearchTerms;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ServiceFileLibrary {

    private final ItServiceAdministration itServices;
    private final ServiceFiles files;
    private final Readers readers;
    private final AgentScope scope;
    private final ItServiceStewards stewards;
    private final Departments departments;
    private final Users users;
    private final Attachments attachments;
    private final FileApprovals approvals;
    private final DocumentReader reader;
    private final Clock clock;

    public ServiceFileLibrary(
            ItServiceAdministration itServices,
            ServiceFiles files,
            Readers readers,
            AgentScope scope,
            ItServiceStewards stewards,
            Departments departments,
            Users users,
            Attachments attachments,
            FileApprovals approvals,
            DocumentReader reader,
            Clock clock) {
        this.itServices = itServices;
        this.files = files;
        this.readers = readers;
        this.scope = scope;
        this.stewards = stewards;
        this.departments = departments;
        this.users = users;
        this.attachments = attachments;
        this.approvals = approvals;
        this.reader = reader;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ServiceFile> list(User viewer, ItServiceKey key) {
        ItService itService = itServices.getItService(key);
        Reader reader = readers.of(viewer, itService.id());
        Instant now = clock.instant();
        return files.list(itService.id()).stream()
                .filter(file -> file.isShownTo(reader, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public ServiceFileContent download(User viewer, ItServiceKey key, ServiceFileId id) {
        ItService itService = itServices.getItService(key);
        ServiceFile file = files.find(itService.id(), id)
                .filter(found -> found.isShownTo(readers.of(viewer, itService.id()), clock.instant()))
                .orElseThrow(() -> notFound(id));
        return new ServiceFileContent(file, files.content(file.id()));
    }

    @Transactional(readOnly = true)
    public ServiceFileContent preview(User viewer, ItServiceKey key, ServiceFileId id) {
        ServiceFileContent content = download(viewer, key, id);
        if (content.file().preview().isEmpty()) {
            throw new NotFoundException("no preview of " + id.value());
        }
        return content;
    }

    @StaffOnly
    @Transactional
    public ServiceFile upload(User uploader, ItServiceKey key, AttachmentId upload, ServiceFileDraft draft) {
        if (!scope.handles(uploader, key)) {
            throw new ForbiddenException("only staff handling " + key.value() + " upload its files");
        }
        ItService itService = itServices.getItService(key);
        draft.checkExpiresAfter(clock.instant());
        readers.checkContracted(itService.id(), draft.readership().customers());
        Attachment pending = attachments.findPending(uploader.id(), List.of(upload)).stream()
                .findFirst()
                .orElseThrow(() -> new InvalidInputException("no uploaded file " + upload.value()));
        AttachmentFile content = new AttachmentFile(
                pending, attachments.find(upload).orElseThrow().file().content());
        String text = reader.textOf(pending.fileName(), pending.contentType(), content.content());
        Department department =
                departments.findById(itService.details().department()).orElseThrow();
        if (!draft.needsApproval(department.isLedBy(uploader.id()))) {
            attachments.deletePending(uploader.id(), upload);
            return files.insert(itService.id(), draft, content, uploader.id(), text, FileState.PUBLISHED, null);
        }
        List<User> approvers = department.members().stream()
                .filter(member -> member.role() == DepartmentRole.LEAD)
                .map(member -> member.person().id())
                .filter(member -> !member.equals(uploader.id()))
                .map(users::findById)
                .flatMap(Optional::stream)
                .toList();
        if (approvers.isEmpty()) {
            throw new ConflictException("no other lead of " + department.name() + " can approve the file");
        }
        RequestId request = approvals.request(uploader, key, draft, pending, approvers);
        return files.insert(itService.id(), draft, content, uploader.id(), text, FileState.AWAITING_APPROVAL, request);
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public List<FoundServiceFile> search(User viewer, SearchTerms terms, int limit) {
        return files.searchPublished(terms, clock.instant(), limit);
    }

    @StaffOnly
    @Transactional
    public void delete(User actor, ItServiceKey key, ServiceFileId id) {
        ItService itService = itServices.getItService(key);
        ServiceFile file = files.find(itService.id(), id).orElseThrow(() -> notFound(id));
        if (!file.isUploadedBy(actor.id()) && !stewards.manages(actor, key)) {
            throw new ForbiddenException("only its uploader and the leads of the department delete " + id.value());
        }
        files.delete(itService.id(), id);
    }

    private static NotFoundException notFound(ServiceFileId id) {
        return new NotFoundException("no file " + id.value());
    }
}
