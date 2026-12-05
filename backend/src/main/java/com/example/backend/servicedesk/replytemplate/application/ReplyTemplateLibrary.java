package com.example.backend.servicedesk.replytemplate.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplate;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateDraft;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateId;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ReplyTemplateLibrary {

    public static final int MAX_TEMPLATES = 200;

    private final SupportDesks supportDesks;
    private final ReplyTemplates templates;
    private final RequestChanges requests;

    public ReplyTemplateLibrary(SupportDesks supportDesks, ReplyTemplates templates, RequestChanges requests) {
        this.supportDesks = supportDesks;
        this.templates = templates;
        this.requests = requests;
    }

    @Transactional(readOnly = true)
    public List<ReplyTemplate> list(SupportDeskKey key) {
        return templates.findBySupportDesk(supportDesk(key));
    }

    @Transactional
    public ReplyTemplate create(SupportDeskKey key, ReplyTemplateDraft draft) {
        SupportDeskId supportDesk = supportDesk(key);
        if (templates.countBySupportDesk(supportDesk) >= MAX_TEMPLATES) {
            throw new InvalidInputException("a supportDesk has at most " + MAX_TEMPLATES + " reply templates");
        }
        return templates.insert(supportDesk, draft);
    }

    @Transactional
    public ReplyTemplate change(SupportDeskKey key, ReplyTemplateId id, ReplyTemplateDraft draft) {
        return templates.update(supportDesk(key), id, draft).orElseThrow(() -> missing(id));
    }

    @Transactional
    public void delete(SupportDeskKey key, ReplyTemplateId id) {
        if (!templates.delete(supportDesk(key), id)) {
            throw missing(id);
        }
    }

    @Transactional(readOnly = true)
    public List<RenderedTemplate> forRequest(User agent, RequestKey key) {
        ServiceRequest request = requests.get(key);
        return templates.findBySupportDesk(supportDesk(key.supportDesk())).stream()
                .map(template -> new RenderedTemplate(
                        template.id(), template.draft().name(), template.renderFor(request, Participant.of(agent))))
                .toList();
    }

    private SupportDeskId supportDesk(SupportDeskKey key) {
        return supportDesks
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()))
                .id();
    }

    private static NotFoundException missing(ReplyTemplateId id) {
        return new NotFoundException("no reply template " + id.value());
    }
}
