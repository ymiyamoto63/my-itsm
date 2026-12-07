package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.KnowledgeDocument;
import com.example.backend.integration.assistant.domain.NamedAudience;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.application.PortalAudiences;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.selfservice.knowledge.application.Articles;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AssistantSources {

    private final ItServices itServices;
    private final Articles articles;
    private final Users users;
    private final PortalAudiences audiences;
    private final Organizations organizations;

    AssistantSources(
            ItServices itServices,
            Articles articles,
            Users users,
            PortalAudiences audiences,
            Organizations organizations) {
        this.itServices = itServices;
        this.articles = articles;
        this.users = users;
        this.audiences = audiences;
        this.organizations = organizations;
    }

    public List<KnowledgeDocument> documents() {
        Set<ItServiceId> openToEveryone = itServices.openToEveryone();
        return itServices.findAll().stream()
                .flatMap(itService -> articles.search(itService.id(), SearchTerms.none()).stream()
                        .map(article -> KnowledgeDocument.of(
                                itService.id(), itService.key(), openToEveryone.contains(itService.id()), article)))
                .toList();
    }

    public List<Entitlement> entitlements() {
        Set<ItServiceId> openToEveryone = itServices.openToEveryone();
        List<NamedAudience> named = namedAudiences();
        return users.findByRoles(List.of(Role.values())).stream()
                .flatMap(user -> entitlementsOf(user, openToEveryone, named).stream())
                .toList();
    }

    private List<Entitlement> entitlementsOf(User user, Set<ItServiceId> openToEveryone, List<NamedAudience> named) {
        if (user.role().isStaff()) {
            return Entitlement.ofStaff(user.id());
        }
        return Entitlement.ofCustomer(
                user.id(),
                audiences.contractedUntil(user.id()),
                openToEveryone,
                organizations.membershipsOf(user.id()),
                named,
                this::admits);
    }

    private List<NamedAudience> namedAudiences() {
        return itServices.findAll().stream()
                .flatMap(itService -> articles.search(itService.id(), SearchTerms.none()).stream()
                        .flatMap(article -> NamedAudience.of(itService.id(), article).stream()))
                .distinct()
                .toList();
    }

    private boolean admits(ItServiceId itService, CustomerScopeId customer) {
        return switch (customer.kind()) {
            case ORGANIZATION -> audiences.admitsOrganization(itService, new OrganizationId(customer.id()));
            case COMPANY -> audiences.admitsCompany(itService, new CustomerCompanyId(customer.id()));
        };
    }
}
