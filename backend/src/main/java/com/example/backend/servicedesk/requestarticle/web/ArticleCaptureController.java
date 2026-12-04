package com.example.backend.servicedesk.requestarticle.web;

import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.requestarticle.application.ArticleCapture;
import com.example.backend.servicedesk.requestarticle.domain.CapturedArticle;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ArticleCaptureController {

    record ArticleResponse(UUID id, String title, boolean published) {

        static ArticleResponse of(CapturedArticle article) {
            return new ArticleResponse(article.id().value(), article.title(), article.published());
        }
    }

    private final ArticleCapture capture;

    ArticleCaptureController(ArticleCapture capture) {
        this.capture = capture;
    }

    @GetMapping("/api/requests/{key}/articles")
    List<ArticleResponse> madeFrom(@PathVariable String key) {
        return capture.madeFrom(RequestKey.parse(key)).stream()
                .map(ArticleResponse::of)
                .toList();
    }

    @PostMapping("/api/requests/{key}/articles")
    @ResponseStatus(HttpStatus.CREATED)
    ArticleResponse capture(@PathVariable String key) {
        return ArticleResponse.of(capture.capture(RequestKey.parse(key)));
    }
}
