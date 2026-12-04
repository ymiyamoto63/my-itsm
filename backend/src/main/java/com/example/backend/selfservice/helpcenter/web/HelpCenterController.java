package com.example.backend.selfservice.helpcenter.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.selfservice.helpcenter.application.HelpCenter;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HelpCenterController {

    record Project(String key, String name) {}

    record RequestTypeResponse(Project project, UUID id, String name, String description, String group) {}

    record ArticleResponse(Project project, UUID id, String title, String body) {}

    record SearchResponse(List<RequestTypeResponse> requestTypes, List<ArticleResponse> articles) {

        static SearchResponse of(HelpCenterResults results) {
            return new SearchResponse(
                    results.requestTypes().stream()
                            .map(found -> new RequestTypeResponse(
                                    project(found.project()),
                                    found.type().id().value(),
                                    found.type().name(),
                                    found.type().description(),
                                    found.type().group()))
                            .toList(),
                    results.articles().stream()
                            .map(found -> new ArticleResponse(
                                    project(found.project()),
                                    found.article().id().value(),
                                    found.article().title(),
                                    found.article().body()))
                            .toList());
        }

        private static Project project(ServiceProject project) {
            return new Project(project.key().value(), project.details().name());
        }
    }

    private final HelpCenter helpCenter;

    HelpCenterController(HelpCenter helpCenter) {
        this.helpCenter = helpCenter;
    }

    @GetMapping("/api/help-center/search")
    SearchResponse search(@AuthenticationPrincipal SignedInUser signedIn, @RequestParam(defaultValue = "") String q) {
        return SearchResponse.of(helpCenter.search(signedIn.user(), new SearchTerms(q)));
    }
}
