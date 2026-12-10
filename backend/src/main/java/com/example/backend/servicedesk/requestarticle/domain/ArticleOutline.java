package com.example.backend.servicedesk.requestarticle.domain;

import com.example.backend.selfservice.knowledge.domain.ArticleAudience;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public final class ArticleOutline {

    public static final int TITLE_LIMIT = 120;
    static final int SECTION_LIMIT = 9_000;

    private ArticleOutline() {}

    public static ArticleDraft of(ServiceRequest request, List<Activity> history) {
        String symptom = request.content().details().isEmpty()
                ? request.content().summary()
                : request.content().details();
        String answer = lastReply(request, history).orElse("ここに対応の手順を書いてください。");
        return new ArticleDraft(
                shortened(request.content().summary(), TITLE_LIMIT),
                """
                依頼 %s から作った下書きです。公開する前に、お客様に見せてよい内容か確かめてください。

                ## 症状
                %s

                ## 対応
                %s
                """.formatted(
                        request.key().value(), shortened(symptom, SECTION_LIMIT), shortened(answer, SECTION_LIMIT)),
                false,
                ArticleAudience.CONTRACTED,
                List.of());
    }

    static Optional<String> lastReply(ServiceRequest request, List<Activity> history) {
        return history.reversed().stream()
                .filter(activity -> activity.actor()
                        .person()
                        .filter(person -> !person.id().equals(request.reporter().id()))
                        .isPresent())
                .map(Activity::change)
                .flatMap(change -> change instanceof ActivityChange.Commented comment
                                && comment.visibleToCustomer()
                                && !comment.deleted()
                        ? Stream.of(comment.body())
                        : Stream.empty())
                .findFirst();
    }

    static String shortened(String text, int limit) {
        return text.length() <= limit ? text : text.substring(0, limit - 1) + "…";
    }
}
