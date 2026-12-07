package com.example.backend.selfservice.knowledge.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.PortalAudiences;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleAudience;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.ArticleSuggestions;
import com.example.backend.selfservice.knowledge.domain.Thumbnail;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class KnowledgeBase {

    private final ItServiceAdministration itServices;
    private final Articles articles;
    private final PortalAudiences audiences;
    private final Organizations organizations;
    private final CustomerCompanies companies;

    public KnowledgeBase(
            ItServiceAdministration itServices,
            Articles articles,
            PortalAudiences audiences,
            Organizations organizations,
            CustomerCompanies companies) {
        this.itServices = itServices;
        this.articles = articles;
        this.audiences = audiences;
        this.organizations = organizations;
        this.companies = companies;
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> search(User viewer, ItServiceKey key, SearchTerms search) {
        ItService itService = itServices.getItServiceFor(viewer, key);
        return articles.search(itService.id(), search).stream()
                .filter(visibleTo(viewer, itService))
                .toList();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> searchPublic(ItServiceKey key, SearchTerms search) {
        return articles.search(itServices.getItService(key).id(), search).stream()
                .filter(article -> article.published() && article.audience() == ArticleAudience.PUBLIC)
                .toList();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Article read(User viewer, ItServiceKey key, ArticleId id) {
        ItService itService = itServices.getItService(key);
        return articles.find(itService.id(), id)
                .filter(visibleTo(viewer, itService))
                .orElseThrow(() -> notFound(id));
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> suggest(User viewer, ItServiceKey key, String text) {
        ItService itService = itServices.getItServiceFor(viewer, key);
        return ArticleSuggestions.forText(
                text,
                articles.search(itService.id(), SearchTerms.none()).stream()
                        .filter(visibleTo(viewer, itService))
                        .toList());
    }

    @SignedIn
    @Transactional
    public void rate(User rater, ItServiceKey key, ArticleId id, boolean helpful) {
        articles.rate(read(rater, key, id).id(), rater.id(), helpful);
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Thumbnail thumbnail(User viewer, ItServiceKey key, ArticleId id) {
        return articles.thumbnail(read(viewer, key, id).id()).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Article setThumbnail(ItServiceKey key, ArticleId id, Thumbnail thumbnail) {
        articles.setThumbnail(found(key, id).id(), thumbnail);
        return found(key, id);
    }

    @Transactional
    public Article removeThumbnail(ItServiceKey key, ArticleId id) {
        articles.removeThumbnail(found(key, id).id());
        return found(key, id);
    }

    @Transactional
    public Article write(ItServiceKey key, ArticleDraft draft) {
        return articles.insert(admitted(key, draft), draft);
    }

    @Transactional
    public Article rewrite(ItServiceKey key, ArticleId id, ArticleDraft draft) {
        return articles.update(admitted(key, draft), id, draft).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public void delete(ItServiceKey key, ArticleId id) {
        if (!articles.delete(itServiceId(key), id)) {
            throw notFound(id);
        }
    }

    private Predicate<Article> visibleTo(User viewer, ItService itService) {
        if (viewer.role().isStaff()) {
            return article -> true;
        }
        boolean usesService = audiences.admitting(viewer.id()).contains(itService.id());
        Memberships memberships = organizations.membershipsOf(viewer.id());
        Predicate<CustomerScopeId> reaches =
                customer -> memberships.include(customer) && admits(itService.id(), customer);
        return article -> article.isVisibleTo(viewer, usesService, reaches);
    }

    private ItServiceId admitted(ItServiceKey key, ArticleDraft draft) {
        ItServiceId itService = itServiceId(key);
        for (CustomerScopeId customer : draft.customers()) {
            if (!exists(customer) || !admits(itService, customer)) {
                throw new InvalidInputException("customer " + customer.id() + " has no contract for the service");
            }
        }
        return itService;
    }

    private boolean exists(CustomerScopeId customer) {
        return switch (customer.kind()) {
            case ORGANIZATION ->
                organizations.findById(new OrganizationId(customer.id())).isPresent();
            case COMPANY ->
                companies.findById(new CustomerCompanyId(customer.id())).isPresent();
        };
    }

    private boolean admits(ItServiceId itService, CustomerScopeId customer) {
        return switch (customer.kind()) {
            case ORGANIZATION -> audiences.admitsOrganization(itService, new OrganizationId(customer.id()));
            case COMPANY -> audiences.admitsCompany(itService, new CustomerCompanyId(customer.id()));
        };
    }

    private Article found(ItServiceKey key, ArticleId id) {
        return articles.find(itServiceId(key), id).orElseThrow(() -> notFound(id));
    }

    private ItServiceId itServiceId(ItServiceKey key) {
        return itServices.getItService(key).id();
    }

    private static NotFoundException notFound(ArticleId id) {
        return new NotFoundException("no article " + id.value());
    }
}
