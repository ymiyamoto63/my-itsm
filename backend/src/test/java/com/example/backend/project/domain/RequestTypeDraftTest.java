package com.example.backend.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RequestTypeDraftTest {

    @Test
    void holdsUpToThirtyFields() {
        assertThat(new RequestTypeDraft("x", "", WorkCategory.SERVICE_REQUEST, fields(RequestTypeDraft.MAX_FIELDS))
                        .fields())
                .hasSize(RequestTypeDraft.MAX_FIELDS);
        assertThatThrownBy(() -> new RequestTypeDraft(
                        "x", "", WorkCategory.SERVICE_REQUEST, fields(RequestTypeDraft.MAX_FIELDS + 1)))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void sameExistingFieldCannotAppearTwice() {
        FieldId id = new FieldId(UUID.randomUUID());
        FieldDefinition definition = new FieldDefinition("項目", FieldKind.SHORT_TEXT, false, List.of());

        assertThatThrownBy(() -> new RequestTypeDraft(
                        "x",
                        "",
                        WorkCategory.SERVICE_REQUEST,
                        List.of(new FieldDraft(id, definition), new FieldDraft(id, definition))))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new RequestTypeDraft(
                                "x",
                                "",
                                WorkCategory.SERVICE_REQUEST,
                                List.of(new FieldDraft(null, definition), new FieldDraft(null, definition)))
                        .fields())
                .hasSize(2);
    }

    private static List<FieldDraft> fields(int count) {
        return IntStream.range(0, count)
                .mapToObj(i ->
                        new FieldDraft(null, new FieldDefinition("項目 " + i, FieldKind.SHORT_TEXT, false, List.of())))
                .toList();
    }
}
