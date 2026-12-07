package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public record KnowledgeDocument(
        String id, String title, String path, Set<AudienceKey> audience, boolean published, List<String> chunks) {

    public static final int CHUNK_LENGTH = 1000;
    private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");

    public KnowledgeDocument {
        audience = Set.copyOf(audience);
        chunks = List.copyOf(chunks);
    }

    public static String idOf(Article article) {
        return "ARTICLE:" + article.id().value();
    }

    public static KnowledgeDocument ofResolved(ServiceRequest request, List<Activity> activities, DepartmentId owner) {
        StringBuilder body = new StringBuilder()
                .append("種類: ")
                .append(request.requestTypeName())
                .append("\n状態: ")
                .append(request.status().name())
                .append("\n\n")
                .append(request.content().details());
        for (Activity activity : activities) {
            if (activity.change() instanceof ActivityChange.Commented comment && !comment.deleted()) {
                body.append("\n\n")
                        .append(speakerOf(activity.actor()))
                        .append(comment.internal() ? " (社内メモ)" : "")
                        .append(": ")
                        .append(comment.body());
            }
        }
        String title = request.key().value() + " " + request.content().summary();
        return new KnowledgeDocument(
                "REQUEST:" + request.id().value(),
                title,
                "/requests/" + request.key().value(),
                Set.of(AudienceKey.department(owner)),
                true,
                chunksOf(title, body.toString()));
    }

    private static String speakerOf(Actor actor) {
        return switch (actor) {
            case Actor.Person person -> person.staff() ? "担当者" : "お客様";
            case Actor.Rule rule -> "自動化ルール " + rule.name();
        };
    }

    public static KnowledgeDocument of(
            ItServiceId itService, ItServiceKey key, boolean openToEveryone, DepartmentId owner, Article article) {
        return new KnowledgeDocument(
                idOf(article),
                article.title(),
                "/portal/" + key.value() + "/articles/" + article.id().value(),
                audienceOf(itService, openToEveryone, owner, article),
                article.published(),
                chunksOf(article.title(), article.body()));
    }

    static Set<AudienceKey> audienceOf(
            ItServiceId itService, boolean openToEveryone, DepartmentId owner, Article article) {
        Set<AudienceKey> audience = new HashSet<>();
        audience.add(AudienceKey.department(owner));
        switch (article.audience()) {
            case PUBLIC -> audience.add(AudienceKey.PUBLIC);
            case CONTRACTED -> audience.add(openToEveryone ? AudienceKey.CUSTOMERS : AudienceKey.service(itService));
            case CUSTOMERS -> NamedAudience.of(itService, article).forEach(named -> audience.add(named.key()));
            case STAFF -> {}
        }
        return audience;
    }

    static List<String> chunksOf(String title, String body) {
        List<String> pieces = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String paragraph : PARAGRAPH_BREAK.splitAsStream(body.strip()).toList()) {
            int parts = Math.ceilDiv(paragraph.length(), CHUNK_LENGTH);
            for (int index = 0; index < parts; index++) {
                int start = index * CHUNK_LENGTH;
                String part = paragraph.substring(start, Math.min(paragraph.length(), start + CHUNK_LENGTH));
                if (!current.isEmpty() && current.length() + part.length() + 2 > CHUNK_LENGTH) {
                    pieces.add(current.toString());
                    current.setLength(0);
                }
                if (!current.isEmpty()) {
                    current.append("\n\n");
                }
                current.append(part);
            }
        }
        if (!current.isEmpty() || pieces.isEmpty()) {
            pieces.add(current.toString());
        }
        return pieces.stream().map(piece -> title + "\n\n" + piece).toList();
    }

    public String digest() {
        String canonical = String.join(
                "\n",
                field(id),
                field(title),
                field(path),
                field(audience.stream().map(AudienceKey::value).sorted().collect(Collectors.joining(","))),
                field(String.valueOf(published)),
                field(chunks.stream().map(KnowledgeDocument::field).collect(Collectors.joining())));
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 is always available", missing);
        }
    }

    private static String field(String value) {
        return value.length() + ":" + value;
    }
}
