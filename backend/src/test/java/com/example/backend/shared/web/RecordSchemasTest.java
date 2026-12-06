package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class RecordSchemasTest {

    record Child(String name) {}

    record Parent(
            String name,
            int count,
            @NotNull String checked,
            @Nullable String note,
            @Nullable Child child,
            Child kid) {}

    static final class NotARecord {
        public String name = "";
    }

    private static Schema<?> schemaOf(Class<?> type, String name) {
        ModelConverters converters = new ModelConverters(true);
        converters.addConverter(new RecordSchemas());
        var schemas = converters.readAll(new AnnotatedType(type));
        return Objects.requireNonNull(schemas.get(name), name);
    }

    private static Schema<?> property(Schema<?> parent, String name) {
        return Objects.requireNonNull(parent.getProperties().get(name), name);
    }

    private static Schema<?> anyOf(Schema<?> schema, int index) {
        Schema<?> choice = schema.getAnyOf().get(index);
        return choice;
    }

    @Test
    void everyComponentThatIsNotNullableIsRequired() {
        Schema<?> parent = schemaOf(Parent.class, "Parent");

        assertThat(parent.getRequired()).containsExactlyInAnyOrder("name", "count", "checked", "kid");
    }

    @Test
    void aNullableComponentMayBeNull() {
        Schema<?> parent = schemaOf(Parent.class, "Parent");

        assertThat(property(parent, "note").getTypes()).containsExactlyInAnyOrder("string", "null");
        Schema<?> child = property(parent, "child");
        assertThat(child.getAnyOf()).hasSize(2);
        assertThat(anyOf(child, 0).get$ref()).isEqualTo("#/components/schemas/Child");
        assertThat(anyOf(child, 1).getTypes()).containsExactly("null");
        assertThat(property(parent, "kid").get$ref()).isEqualTo("#/components/schemas/Child");
    }

    @Test
    void aRecordReachedThroughAnotherIsDescribedToo() {
        assertThat(schemaOf(Parent.class, "Child").getRequired()).containsExactly("name");
    }

    @Test
    void aClassThatIsNotARecordIsLeftAsItIs() {
        assertThat(schemaOf(NotARecord.class, "NotARecord").getRequired()).isNull();
    }
}
