package com.example.backend.selfservice.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class ArticleTest {

    private static final User CUSTOMER =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("customer@example.com"), "お客様", Role.CUSTOMER);
    private static final User AGENT =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT);
    private static final CustomerScopeId COMPANY = new CustomerScopeId(CustomerScope.Kind.COMPANY, UUID.randomUUID());
    private static final Predicate<CustomerScopeId> REACHES_COMPANY = COMPANY::equals;
    private static final Predicate<CustomerScopeId> REACHES_NOBODY = Set.<CustomerScopeId>of()::contains;

    @Test
    @Requirement(id = "R69-0-363")
    void publicArticlesAreShownToCustomersWithoutAContract() {
        assertThat(article(Audience.PUBLIC, true).isVisibleTo(CUSTOMER, false, REACHES_NOBODY))
                .isTrue();
    }

    @Test
    @Requirement(id = "R69-0-363")
    void contractedArticlesNeedTheService() {
        Article article = article(Audience.CONTRACTED, true);
        assertThat(article.isVisibleTo(CUSTOMER, true, REACHES_NOBODY)).isTrue();
        assertThat(article.isVisibleTo(CUSTOMER, false, REACHES_NOBODY)).isFalse();
    }

    @Test
    @Requirement(id = "R69-0-363")
    void customerArticlesNeedTheServiceAndANamedCustomer() {
        Article article = article(Audience.CUSTOMERS, true);
        assertThat(article.isVisibleTo(CUSTOMER, true, REACHES_COMPANY)).isTrue();
        assertThat(article.isVisibleTo(CUSTOMER, true, REACHES_NOBODY)).isFalse();
        assertThat(article.isVisibleTo(CUSTOMER, false, REACHES_COMPANY)).isFalse();
    }

    @Test
    @Requirement(id = "R69-0-363")
    void staffArticlesAreHiddenFromCustomers() {
        Article article = article(Audience.STAFF, true);
        assertThat(article.isVisibleTo(CUSTOMER, true, REACHES_COMPANY)).isFalse();
        assertThat(article.isVisibleTo(AGENT, false, REACHES_NOBODY)).isTrue();
    }

    @Test
    @Requirement(id = "R69-0-363")
    void draftsAreHiddenFromCustomersWhateverTheAudience() {
        for (Audience audience : Audience.values()) {
            assertThat(article(audience, false).isVisibleTo(CUSTOMER, true, REACHES_COMPANY))
                    .isFalse();
            assertThat(article(audience, false).isVisibleTo(AGENT, false, REACHES_NOBODY))
                    .isTrue();
        }
    }

    private static Article article(Audience audience, boolean published) {
        return new Article(
                new ArticleId(UUID.randomUUID()),
                "VPN",
                "本文",
                published,
                audience,
                audience == Audience.CUSTOMERS ? List.of(COMPANY) : List.of(),
                Instant.EPOCH,
                new Feedback(0, 0),
                null);
    }
}
