package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.ScreenContext;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.selfservice.knowledge.application.KnowledgeBase;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.servicedesk.request.application.RequestAttachments;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.InvalidInputException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ScreenReader {

    public static final int SCREEN_LIMIT = 20_000;
    public static final int ATTACHMENT_LIMIT = 4_000;
    private static final Set<String> READABLE_TYPES =
            Set.of("application/json", "application/xml", "application/csv", "application/x-yaml");

    private final RequestPortal requests;
    private final RequestAttachments attachments;
    private final KnowledgeBase knowledge;

    ScreenReader(RequestPortal requests, RequestAttachments attachments, KnowledgeBase knowledge) {
        this.requests = requests;
        this.attachments = attachments;
        this.knowledge = knowledge;
    }

    public String describe(User viewer, ScreenContext context) {
        String described = switch (context.kind()) {
            case REQUEST -> request(viewer, RequestKey.parse(context.key()));
            case ARTICLE -> article(viewer, context);
            case ASSET -> "資産 " + context.key();
            case ALERT -> "アラート " + context.key();
        };
        return described.length() > SCREEN_LIMIT ? described.substring(0, SCREEN_LIMIT) : described;
    }

    private String request(User viewer, RequestKey key) {
        ServiceRequest request = requests.get(viewer, key);
        StringBuilder text = new StringBuilder()
                .append("依頼 ")
                .append(request.key().value())
                .append(": ")
                .append(request.content().summary())
                .append("\n種類: ")
                .append(request.requestTypeName())
                .append("\n状態: ")
                .append(request.status().name())
                .append("\n本文:\n")
                .append(request.content().details())
                .append("\n\nやり取り:");
        Map<AttachmentId, Attachment> attached = new LinkedHashMap<>();
        boolean staff = viewer.role().isStaff();
        if (staff) {
            attachments.ofRequest(viewer, key).forEach(attachment -> attached.put(attachment.id(), attachment));
        }
        for (Activity activity : requests.activity(viewer, key)) {
            if (activity.change() instanceof ActivityChange.Commented comment && !comment.deleted()) {
                text.append("\n- ")
                        .append(activity.actor().isStaff() ? "担当者" : "お客様")
                        .append(comment.internal() ? " (社内メモ)" : "")
                        .append(": ")
                        .append(comment.body());
                if (staff) {
                    comment.attachments().forEach(attachment -> attached.put(attachment.id(), attachment));
                }
            }
        }
        for (Attachment attachment : attached.values()) {
            text.append("\n\n添付 ").append(attachment.fileName());
            if (isReadable(attachment)) {
                String content =
                        new String(attachments.download(viewer, attachment.id()).content(), StandardCharsets.UTF_8);
                text.append(":\n")
                        .append(content.length() > ATTACHMENT_LIMIT ? content.substring(0, ATTACHMENT_LIMIT) : content);
            }
        }
        return text.toString();
    }

    private String article(User viewer, ScreenContext context) {
        String itService = context.itService();
        if (itService == null) {
            throw new InvalidInputException("an article context needs its service");
        }
        Article article = knowledge.read(viewer, new ItServiceKey(itService), new ArticleId(uuid(context.key())));
        return "ナレッジの記事: " + article.title() + "\n" + article.body();
    }

    private static boolean isReadable(Attachment attachment) {
        String type = attachment.contentType();
        return type.startsWith("text/") || READABLE_TYPES.contains(type);
    }

    private static UUID uuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException invalid) {
            throw new InvalidInputException("the article id is not an id");
        }
    }
}
