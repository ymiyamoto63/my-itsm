package com.example.backend.shared.web;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.lang.reflect.RecordComponent;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
class RecordSchemas implements ModelConverter {

    private static final String COMPONENTS = "#/components/schemas/";
    private static final String NULL = "null";

    @Override
    public @Nullable Schema<?> resolve(
            AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        var schema = chain.next().resolve(type, context, chain);
        Class<?> raw = Json.mapper().constructType(type.getType()).getRawClass();
        if (schema != null && raw.isRecord()) {
            Schema<?> model = model(schema, context);
            describe(model, raw.getRecordComponents());
            discriminate(model, raw);
        }
        return schema;
    }

    private static Schema<?> model(Schema<?> schema, ModelConverterContext context) {
        String ref = schema.get$ref();
        return ref == null
                ? schema
                : Objects.requireNonNull(context.getDefinedModels().get(ref.substring(COMPONENTS.length())), ref);
    }

    private static void describe(Schema<?> model, RecordComponent[] components) {
        var properties = model.getProperties();
        for (RecordComponent component : components) {
            String name = component.getName();
            if (!properties.containsKey(name)) {
                continue;
            }
            if (component.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                properties.put(name, nullable(Objects.requireNonNull(properties.get(name), name)));
            } else if (model.getRequired() == null || !model.getRequired().contains(name)) {
                model.addRequiredItem(name);
            }
        }
    }

    private static void discriminate(Schema<?> model, Class<?> raw) {
        for (Class<?> parent : raw.getInterfaces()) {
            JsonTypeInfo info = parent.getAnnotation(JsonTypeInfo.class);
            JsonSubTypes subtypes = parent.getAnnotation(JsonSubTypes.class);
            if (info == null || subtypes == null) {
                continue;
            }
            for (JsonSubTypes.Type subtype : subtypes.value()) {
                if (subtype.value().equals(raw)) {
                    model.addProperty(info.property(), new StringSchema()._enum(List.of(subtype.name())));
                    model.addRequiredItem(info.property());
                }
            }
        }
    }

    private static Schema<?> nullable(Schema<?> property) {
        if (admitsNull(property)) {
            return property;
        }
        if (property.get$ref() != null || property.getEnum() != null || property.getTypes() == null) {
            Schema<Object> isNull = new Schema<>();
            return new Schema<>().anyOf(List.of(property, isNull.types(Set.of(NULL))));
        }
        Set<String> types = new LinkedHashSet<>(property.getTypes());
        types.add(NULL);
        return property.types(types);
    }

    private static boolean admitsNull(Schema<?> property) {
        List<?> alternatives = Objects.requireNonNullElse(property.getAnyOf(), List.of());
        return Stream.<Object>concat(Stream.of(property), alternatives.stream())
                .map(schema -> ((Schema<?>) schema).getTypes())
                .anyMatch(types -> types != null && types.contains(NULL));
    }
}
