package com.example.backend.platform.itservice.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class RequestTypeDraftTest {

    @Test
    @Requirement(id = "R69-0-183")
    void holdsUpToThirtyFields() {
        assertThat(new RequestTypeDraft(
                                "x", "", "", WorkCategory.SERVICE_REQUEST, false, fields(RequestTypeDraft.MAX_FIELDS))
                        .fields())
                .hasSize(RequestTypeDraft.MAX_FIELDS);
        assertThatThrownBy(() -> new RequestTypeDraft(
                        "x", "", "", WorkCategory.SERVICE_REQUEST, false, fields(RequestTypeDraft.MAX_FIELDS + 1)))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void sameExistingFieldCannotAppearTwice() {
        FieldId id = new FieldId(UUID.randomUUID());
        FieldDefinition definition = new FieldDefinition("項目", FieldKind.SHORT_TEXT, false, List.of(), null);

        assertThatThrownBy(() -> new RequestTypeDraft(
                        "x",
                        "",
                        "",
                        WorkCategory.SERVICE_REQUEST,
                        false,
                        List.of(new FieldDraft(id, definition), new FieldDraft(id, definition))))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new RequestTypeDraft(
                                "x",
                                "",
                                "",
                                WorkCategory.SERVICE_REQUEST,
                                false,
                                List.of(new FieldDraft(null, definition), new FieldDraft(null, definition)))
                        .fields())
                .hasSize(2);
    }

    @Test
    @Requirement(id = "R69-0-185")
    void aConditionPointsToAnOptionOfAnEarlierSelectField() {
        FieldDraft os = select("OS", "Windows", "Mac");
        FieldDraft note = text("メモ", null);

        assertThat(draft(os, text("バージョン", new ShownWhen(0, "Mac"))).fields()).hasSize(2);
        assertThatThrownBy(() -> draft(os, text("バージョン", new ShownWhen(1, "Mac"))))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("a condition refers to an earlier field");
        assertThatThrownBy(() -> draft(os, text("バージョン", new ShownWhen(2, "Mac"))))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("a condition refers to an earlier field");
        assertThatThrownBy(() -> draft(os, text("バージョン", new ShownWhen(0, "Linux"))))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("a condition uses an option of an earlier select field");
        assertThatThrownBy(() -> draft(note, text("バージョン", new ShownWhen(0, "Mac"))))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("a condition uses an option of an earlier select field");
        assertThatThrownBy(() -> new ShownWhen(-1, "Mac")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new ShownWhen(0, " ")).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-188", value = "人を選ぶ項目は、スタッフ用の項目にだけ置ける")
    void onlyStaffFieldsHoldAUser() {
        FieldDraft owner = new FieldDraft(null, new FieldDefinition("担当", FieldKind.USER, false, List.of(), null));

        assertThatThrownBy(() -> draft(text("メモ", null), owner))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("only staff fields can hold a user");
    }

    private static RequestTypeDraft draft(FieldDraft... fields) {
        return new RequestTypeDraft("x", "", "", WorkCategory.SERVICE_REQUEST, false, List.of(fields));
    }

    private static FieldDraft select(String label, String... options) {
        return new FieldDraft(null, new FieldDefinition(label, FieldKind.SELECT, true, List.of(options), null));
    }

    private static FieldDraft text(String label, @Nullable ShownWhen shownWhen) {
        return new FieldDraft(null, new FieldDefinition(label, FieldKind.SHORT_TEXT, true, List.of(), shownWhen));
    }

    private static List<FieldDraft> fields(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new FieldDraft(
                        null, new FieldDefinition("項目 " + i, FieldKind.SHORT_TEXT, false, List.of(), null)))
                .toList();
    }
}
