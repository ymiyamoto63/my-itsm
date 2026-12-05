package com.example.backend.selfservice.helpcenter.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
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

    record SupportDeskSummary(String key, String name) {}

    record RequestTypeResponse(
            SupportDeskSummary supportDesk, UUID id, String name, String description, String group) {}

    record ArticleResponse(SupportDeskSummary supportDesk, UUID id, String title, String body) {}

    record SearchResponse(List<RequestTypeResponse> requestTypes, List<ArticleResponse> articles) {

        static SearchResponse of(HelpCenterResults results) {
            return new SearchResponse(
                    results.requestTypes().stream()
                            .map(found -> new RequestTypeResponse(
                                    supportDesk(found.supportDesk()),
                                    found.type().id().value(),
                                    found.type().name(),
                                    found.type().description(),
                                    found.type().group()))
                            .toList(),
                    results.articles().stream()
                            .map(found -> new ArticleResponse(
                                    supportDesk(found.supportDesk()),
                                    found.article().id().value(),
                                    found.article().title(),
                                    found.article().body()))
                            .toList());
        }

        private static SupportDeskSummary supportDesk(SupportDesk supportDesk) {
            return new SupportDeskSummary(
                    supportDesk.key().value(), supportDesk.details().name());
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
