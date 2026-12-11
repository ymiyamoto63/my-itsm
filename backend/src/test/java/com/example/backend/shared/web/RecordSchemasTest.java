package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContextImpl;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.jackson.TypeNameResolver;
import io.swagger.v3.core.util.Json31;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class RecordSchemasTest {

    record Child(String name) {}

    enum Size {
        SMALL,
        LARGE
    }

    record Parent(
            String name,
            int count,
            @NotNull String checked,
            @Nullable String note,
            @Nullable Size size,
            @Nullable Child child,
            Child kid) {}

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({@JsonSubTypes.Type(value = Circle.class, name = "CIRCLE")})
    sealed interface Shape permits Circle {}

    record Circle(int radius) implements Shape {}

    record Drawing(Shape shape) {}

    record Labelled(String label, @JsonUnwrapped Child child) {}

    static final class NotARecord {
        public String name = "";
    }

    private static Schema<?> schemaOf(Class<?> type, String name) {
        return schemaOf(type, name, 1);
    }

    private static Schema<?> schemaOf(Class<?> type, String name, int times) {
        var resolver = new ModelResolver(Json31.mapper(), new TypeNameResolver() {}).openapi31(true);
        var schemas = new RecordSchemas();
        var context = new ModelConverterContextImpl(List.of(schemas, resolver));
        context.resolve(new AnnotatedType(type));
        for (int time = 1; time < times; time++) {
            schemas.resolve(
                    new AnnotatedType(type),
                    context,
                    List.<ModelConverter>of(resolver).iterator());
        }
        return Objects.requireNonNull(context.getDefinedModels().get(name), name);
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
        Schema<?> size = property(parent, "size");
        assertThat(List.<Object>copyOf(anyOf(size, 0).getEnum())).containsExactly("SMALL", "LARGE");
        assertThat(anyOf(size, 1).getTypes()).containsExactly("null");
        assertThat(property(parent, "kid").get$ref()).isEqualTo("#/components/schemas/Child");
    }

    @Test
    void aRecordDescribedTwiceMayBeNullOnlyOnce() {
        Schema<?> parent = schemaOf(Parent.class, "Parent", 2);

        assertThat(property(parent, "note").getTypes()).containsExactlyInAnyOrder("string", "null");
        Schema<?> child = property(parent, "child");
        assertThat(child.getAnyOf()).hasSize(2);
        assertThat(anyOf(child, 0).get$ref()).isEqualTo("#/components/schemas/Child");
        assertThat(anyOf(child, 1).getTypes()).containsExactly("null");
    }

    @Test
    void aRecordReachedThroughAnotherIsDescribedToo() {
        assertThat(schemaOf(Parent.class, "Child").getRequired()).containsExactly("name");
    }

    @Test
    void aSubtypeSaysWhichNameItIsSentUnder() {
        Schema<?> circle = schemaOf(Drawing.class, "Circle");

        assertThat(circle.getRequired()).contains("kind");
        Schema<?> own = circle.getAllOf().get(1);
        assertThat(List.<Object>copyOf(property(own, "kind").getEnum())).containsExactly("CIRCLE");
    }

    @Test
    void anUnwrappedComponentIsNotRequiredUnderItsOwnName() {
        Schema<?> labelled = schemaOf(Labelled.class, "Labelled");

        assertThat(labelled.getRequired()).containsExactlyInAnyOrder("label", "name");
    }

    @Test
    void aClassThatIsNotARecordIsLeftAsItIs() {
        assertThat(schemaOf(NotARecord.class, "NotARecord").getRequired()).isNull();
    }
}
