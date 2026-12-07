package com.example.backend.integration.assistant.domain;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record SyncPlan(
        List<Entitlement> revoked,
        List<String> removedDocuments,
        List<KnowledgeDocument> changedDocuments,
        List<Entitlement> granted) {

    public SyncPlan {
        revoked = List.copyOf(revoked);
        removedDocuments = List.copyOf(removedDocuments);
        changedDocuments = List.copyOf(changedDocuments);
        granted = List.copyOf(granted);
    }

    public static SyncPlan between(
            Collection<KnowledgeDocument> documents,
            Collection<Entitlement> entitlements,
            Map<String, String> syncedDigests,
            Collection<Entitlement> syncedEntitlements) {
        Set<String> wanted = new HashSet<>();
        documents.forEach(document -> wanted.add(document.id()));
        Set<Entitlement> synced = Set.copyOf(syncedEntitlements);
        return new SyncPlan(
                syncedEntitlements.stream()
                        .filter(old -> entitlements.stream().noneMatch(old::sameGrantAs))
                        .toList(),
                syncedDigests.keySet().stream()
                        .filter(id -> !wanted.contains(id))
                        .sorted()
                        .toList(),
                documents.stream()
                        .filter(document -> !document.digest().equals(syncedDigests.get(document.id())))
                        .toList(),
                entitlements.stream()
                        .filter(entitlement -> !synced.contains(entitlement))
                        .toList());
    }

    public boolean isEmpty() {
        return revoked.isEmpty() && removedDocuments.isEmpty() && changedDocuments.isEmpty() && granted.isEmpty();
    }
}
