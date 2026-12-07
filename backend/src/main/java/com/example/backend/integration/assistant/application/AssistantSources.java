package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.KnowledgeDocument;
import com.example.backend.integration.assistant.domain.NamedAudience;
import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.application.PortalAudiences;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.selfservice.knowledge.application.Articles;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.SearchTerms;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class AssistantSources {

    private final ItServices itServices;
    private final Articles articles;
    private final Users users;
    private final PortalAudiences audiences;
    private final Organizations organizations;
    private final Departments departments;
    private final ServiceRequests requests;
    private final RequestActivities activities;

    AssistantSources(
            ItServices itServices,
            Articles articles,
            Users users,
            PortalAudiences audiences,
            Organizations organizations,
            Departments departments,
            ServiceRequests requests,
            RequestActivities activities) {
        this.itServices = itServices;
        this.articles = articles;
        this.users = users;
        this.audiences = audiences;
        this.organizations = organizations;
        this.departments = departments;
        this.requests = requests;
        this.activities = activities;
    }

    public List<KnowledgeDocument> documents() {
        Set<ItServiceId> openToEveryone = itServices.openToEveryone();
        List<ItService> all = itServices.findAll();
        List<KnowledgeDocument> documents = new ArrayList<>(all.stream()
                .flatMap(itService -> articles.search(itService.id(), SearchTerms.none()).stream()
                        .map(article -> KnowledgeDocument.of(
                                itService.id(),
                                itService.key(),
                                openToEveryone.contains(itService.id()),
                                itService.details().department(),
                                article)))
                .toList());
        List<ServiceRequest> resolved = requests.findResolved();
        Map<RequestId, List<Activity>> history = activities.findByRequests(
                resolved.stream().map(ServiceRequest::id).toList());
        Map<ItServiceKey, List<ServiceRequest>> byService = resolved.stream()
                .collect(Collectors.groupingBy(request -> request.key().itService()));
        for (ItService itService : all) {
            for (ServiceRequest request : byService.getOrDefault(itService.key(), List.of())) {
                documents.add(KnowledgeDocument.ofResolved(
                        request,
                        history.getOrDefault(request.id(), List.of()),
                        itService.details().department()));
            }
        }
        return List.copyOf(documents);
    }

    public List<Entitlement> entitlements() {
        Set<ItServiceId> openToEveryone = itServices.openToEveryone();
        List<NamedAudience> named = namedAudiences();
        List<Department> all = departments.findAll();
        return users.findByRoles(List.of(Role.values())).stream()
                .flatMap(user -> entitlementsOf(user, openToEveryone, named, all).stream())
                .toList();
    }

    private List<Entitlement> entitlementsOf(
            User user, Set<ItServiceId> openToEveryone, List<NamedAudience> named, List<Department> all) {
        if (user.role() == Role.ADMIN) {
            return Entitlement.ofStaff(
                    user.id(), all.stream().map(Department::id).toList());
        }
        if (user.role().isStaff()) {
            return Entitlement.ofStaff(
                    user.id(),
                    all.stream()
                            .filter(department -> department.members().stream()
                                    .anyMatch(member -> member.person().id().equals(user.id())))
                            .map(Department::id)
                            .toList());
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
