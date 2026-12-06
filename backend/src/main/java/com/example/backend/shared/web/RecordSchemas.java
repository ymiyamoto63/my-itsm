package com.example.backend.shared.web;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;
import java.lang.reflect.RecordComponent;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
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
            describe(model(schema, context), raw.getRecordComponents());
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
            if (component.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                properties.put(name, nullable(Objects.requireNonNull(properties.get(name), name)));
            } else if (model.getRequired() == null || !model.getRequired().contains(name)) {
                model.addRequiredItem(name);
            }
        }
    }

    private static Schema<?> nullable(Schema<?> property) {
        if (property.get$ref() != null) {
            Schema<Object> isNull = new Schema<>();
            return new Schema<>().anyOf(List.of(property, isNull.types(Set.of(NULL))));
        }
        Set<String> types = new LinkedHashSet<>(property.getTypes());
        types.add(NULL);
        return property.types(types);
    }
}
