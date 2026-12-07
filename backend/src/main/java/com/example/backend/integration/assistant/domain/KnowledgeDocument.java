package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.selfservice.knowledge.domain.Article;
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

    public static KnowledgeDocument of(
            ItServiceId itService, ItServiceKey key, boolean openToEveryone, Article article) {
        return new KnowledgeDocument(
                idOf(article),
                article.title(),
                "/portal/" + key.value() + "/articles/" + article.id().value(),
                audienceOf(itService, openToEveryone, article),
                article.published(),
                chunksOf(article.title(), article.body()));
    }

    static Set<AudienceKey> audienceOf(ItServiceId itService, boolean openToEveryone, Article article) {
        Set<AudienceKey> audience = new HashSet<>();
        audience.add(AudienceKey.STAFF);
        switch (article.audience()) {
            case PUBLIC -> audience.add(AudienceKey.PUBLIC);
            case CONTRACTED -> audience.add(openToEveryone ? AudienceKey.PUBLIC : AudienceKey.service(itService));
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
