package com.example.backend.integration.intake.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.FileUpload;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record InboundMail(
        String messageId,
        EmailAddress from,
        String senderName,
        List<EmailAddress> recipients,
        String subject,
        String text,
        boolean automated,
        boolean senderVerified,
        List<FileUpload> files) {

    private static final Pattern REQUEST_KEY = Pattern.compile("\\[([A-Z][A-Z0-9]{1,9}-[1-9][0-9]{0,8})]");
    private static final int SUMMARY_LIMIT = 255;
    private static final int TEXT_LIMIT = 10_000;

    public InboundMail {
        recipients = List.copyOf(recipients);
        files = List.copyOf(files);
    }

    public Optional<RequestKey> referencedRequestIn(ItServiceKey itService) {
        Matcher matcher = REQUEST_KEY.matcher(subject);
        while (matcher.find()) {
            RequestKey key = RequestKey.parse(matcher.group(1));
            if (key.itService().equals(itService)) {
                return Optional.of(key);
            }
        }
        return Optional.empty();
    }

    public String senderDisplayName() {
        String name = senderName.strip();
        return name.isEmpty() ? from.value().substring(0, from.value().indexOf('@')) : limited(name, 100);
    }

    public String summary() {
        String stripped = subject.strip();
        return limited(stripped.isEmpty() ? "(件名なし)" : stripped, SUMMARY_LIMIT);
    }

    public String details() {
        return limited(text.strip(), TEXT_LIMIT);
    }

    public String reply() {
        List<String> lines = text.lines().toList();
        int quoteStart = 0;
        while (quoteStart < lines.size() && !lines.get(quoteStart).startsWith(">")) {
            quoteStart++;
        }
        List<String> kept = new ArrayList<>(lines.subList(0, quoteStart));
        while (!kept.isEmpty() && kept.getLast().isBlank()) {
            kept.removeLast();
        }
        boolean quoted = quoteStart < lines.size();
        if (quoted && !kept.isEmpty() && introducesQuote(kept.getLast())) {
            kept.removeLast();
        }
        return limited(String.join("\n", kept).strip(), TEXT_LIMIT);
    }

    private static boolean introducesQuote(String line) {
        String stripped = line.strip();
        return stripped.endsWith(":") || stripped.endsWith("：");
    }

    private static String limited(String value, int limit) {
        int kept = Math.min(limit, value.codePointCount(0, value.length()));
        return value.substring(0, value.offsetByCodePoints(0, kept));
    }
}
