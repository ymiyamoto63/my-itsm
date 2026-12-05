package com.example.backend.servicedesk.replytemplate.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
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

    private final ItServices itServices;
    private final ReplyTemplates templates;
    private final RequestChanges requests;

    public ReplyTemplateLibrary(ItServices itServices, ReplyTemplates templates, RequestChanges requests) {
        this.itServices = itServices;
        this.templates = templates;
        this.requests = requests;
    }

    @Transactional(readOnly = true)
    public List<ReplyTemplate> list(ItServiceKey key) {
        return templates.findByItService(itService(key));
    }

    @Transactional
    public ReplyTemplate create(ItServiceKey key, ReplyTemplateDraft draft) {
        ItServiceId itService = itService(key);
        if (templates.countByItService(itService) >= MAX_TEMPLATES) {
            throw new InvalidInputException("a itService has at most " + MAX_TEMPLATES + " reply templates");
        }
        return templates.insert(itService, draft);
    }

    @Transactional
    public ReplyTemplate change(ItServiceKey key, ReplyTemplateId id, ReplyTemplateDraft draft) {
        return templates.update(itService(key), id, draft).orElseThrow(() -> missing(id));
    }

    @Transactional
    public void delete(ItServiceKey key, ReplyTemplateId id) {
        if (!templates.delete(itService(key), id)) {
            throw missing(id);
        }
    }

    @Transactional(readOnly = true)
    public List<RenderedTemplate> forRequest(User agent, RequestKey key) {
        ServiceRequest request = requests.get(key);
        return templates.findByItService(itService(key.itService())).stream()
                .map(template -> new RenderedTemplate(
                        template.id(), template.draft().name(), template.renderFor(request, Participant.of(agent))))
                .toList();
    }

    private ItServiceId itService(ItServiceKey key) {
        return itServices
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no itService " + key.value()))
                .id();
    }

    private static NotFoundException missing(ReplyTemplateId id) {
        return new NotFoundException("no reply template " + id.value());
    }
}
