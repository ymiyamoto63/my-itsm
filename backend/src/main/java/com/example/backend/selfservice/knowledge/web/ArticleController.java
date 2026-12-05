package com.example.backend.selfservice.knowledge.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.selfservice.knowledge.application.KnowledgeBase;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.Thumbnail;
import com.example.backend.shared.domain.SearchTerms;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support-desks/{key}/articles")
class ArticleController {

    private final KnowledgeBase knowledgeBase;

    ArticleController(KnowledgeBase knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    @GetMapping
    List<ArticleResponse> search(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @RequestParam(defaultValue = "") String q) {
        return knowledgeBase.search(signedIn.user(), new SupportDeskKey(key), new SearchTerms(q)).stream()
                .map(ArticleResponse::of)
                .toList();
    }

    @GetMapping("/suggestions")
    List<ArticleResponse> suggest(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @RequestParam String text) {
        return knowledgeBase.suggest(signedIn.user(), new SupportDeskKey(key), text).stream()
                .map(ArticleResponse::of)
                .toList();
    }

    @PutMapping("/{id}/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rate(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody FeedbackRequest request) {
        knowledgeBase.rate(signedIn.user(), new SupportDeskKey(key), new ArticleId(id), request.helpful());
    }

    @GetMapping("/{id}/thumbnail")
    ResponseEntity<byte[]> thumbnail(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        Thumbnail thumbnail = knowledgeBase.thumbnail(signedIn.user(), new SupportDeskKey(key), new ArticleId(id));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(thumbnail.format().mediaType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePrivate())
                .body(thumbnail.image());
    }

    @PutMapping("/{id}/thumbnail")
    ArticleResponse setThumbnail(@PathVariable String key, @PathVariable UUID id, InputStream image)
            throws IOException {
        Thumbnail thumbnail = Thumbnail.of(image.readNBytes(Thumbnail.MAX_BYTES + 1));
        return ArticleResponse.of(knowledgeBase.setThumbnail(new SupportDeskKey(key), new ArticleId(id), thumbnail));
    }

    @DeleteMapping("/{id}/thumbnail")
    ArticleResponse removeThumbnail(@PathVariable String key, @PathVariable UUID id) {
        return ArticleResponse.of(knowledgeBase.removeThumbnail(new SupportDeskKey(key), new ArticleId(id)));
    }

    @GetMapping("/{id}")
    ArticleResponse read(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        return ArticleResponse.of(knowledgeBase.read(signedIn.user(), new SupportDeskKey(key), new ArticleId(id)));
    }

    @PostMapping
    ResponseEntity<ArticleResponse> write(@PathVariable String key, @Valid @RequestBody ArticleRequest request) {
        ArticleResponse written = ArticleResponse.of(knowledgeBase.write(new SupportDeskKey(key), request.toDraft()));
        return ResponseEntity.created(URI.create("/api/support-desks/" + key + "/articles/" + written.id()))
                .body(written);
    }

    @PutMapping("/{id}")
    ArticleResponse rewrite(
            @PathVariable String key, @PathVariable UUID id, @Valid @RequestBody ArticleRequest request) {
        return ArticleResponse.of(knowledgeBase.rewrite(new SupportDeskKey(key), new ArticleId(id), request.toDraft()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String key, @PathVariable UUID id) {
        knowledgeBase.delete(new SupportDeskKey(key), new ArticleId(id));
    }
}
