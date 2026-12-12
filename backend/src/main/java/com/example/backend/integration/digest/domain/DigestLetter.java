package com.example.backend.integration.digest.domain;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public record DigestLetter(String subject, String body) {

    public static Optional<DigestLetter> of(String addressee, LocalDate day, List<DigestSection> sections, URI site) {
        List<DigestSection> filled =
                sections.stream().filter(section -> !section.lines().isEmpty()).toList();
        if (filled.isEmpty()) {
            return Optional.empty();
        }
        StringBuilder body = new StringBuilder()
                .append(addressee)
                .append("\n\n")
                .append(day.getMonthValue())
                .append(" 月 ")
                .append(day.getDayOfMonth())
                .append(" 日の朝の時点で、未完了の依頼は次のとおりです。\n");
        for (DigestSection section : filled) {
            body.append("\n■ ")
                    .append(section.title())
                    .append(" (")
                    .append(section.lines().size())
                    .append(" 件)\n");
            section.lines().stream()
                    .limit(DigestSection.SHOWN_LINES)
                    .forEach(line -> body.append("  ")
                            .append(line.mark().label())
                            .append(line.key().value())
                            .append(" ")
                            .append(line.summary())
                            .append("\n    ")
                            .append(site.resolve("queue/" + line.key().value()))
                            .append("\n"));
            int hidden = section.lines().size() - DigestSection.SHOWN_LINES;
            if (hidden > 0) {
                body.append("  ほか ").append(hidden).append(" 件\n");
            }
        }
        body.append("\nすべての依頼はキューで確かめられます。\n").append(site.resolve("queue"));
        return Optional.of(new DigestLetter(
                "[未完了の依頼のまとめ] " + day.getMonthValue() + " 月 " + day.getDayOfMonth() + " 日", body.toString()));
    }
}
