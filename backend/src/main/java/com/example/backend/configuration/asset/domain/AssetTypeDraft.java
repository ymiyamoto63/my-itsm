package com.example.backend.configuration.asset.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public record AssetTypeDraft(String name, List<String> attributes) {

    public static final int MAX_ATTRIBUTES = 20;

    public AssetTypeDraft {
        name = Text.required(name, "name", 60);
        attributes = attributes.stream()
                .map(attribute -> Text.required(attribute, "attribute", 40))
                .toList();
        if (attributes.size() > MAX_ATTRIBUTES) {
            throw new InvalidInputException("a type has at most " + MAX_ATTRIBUTES + " attributes");
        }
        Set<String> seen = new HashSet<>();
        for (String attribute : attributes) {
            if (!seen.add(attribute.toLowerCase(Locale.ROOT))) {
                throw new InvalidInputException("attribute " + attribute + " is listed twice");
            }
        }
    }
}
