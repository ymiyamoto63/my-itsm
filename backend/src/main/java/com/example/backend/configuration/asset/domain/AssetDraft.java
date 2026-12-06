package com.example.backend.configuration.asset.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record AssetDraft(
        AssetTypeId typeId,
        String name,
        @Nullable EmailAddress owner,
        @Nullable CustomerScopeId customer,
        Map<String, String> values) {

    public AssetDraft {
        name = Text.required(name, "name", 100);
        values = Map.copyOf(values);
    }

    public List<AssetAttribute> attributesOf(AssetType type) {
        for (String given : values.keySet()) {
            if (!type.attributes().contains(given)) {
                throw new InvalidInputException(type.name() + " has no attribute " + given);
            }
        }
        return type.attributes().stream()
                .map(attribute -> new AssetAttribute(
                        attribute, Text.optional(values.getOrDefault(attribute, ""), attribute, 200)))
                .filter(attribute -> !attribute.value().isEmpty())
                .toList();
    }
}
