package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.itservice.domain.FieldDefinition;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.FieldKind;
import com.example.backend.platform.itservice.domain.FormField;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.ShownWhen;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RequestContentTest {

    private static final FieldId NOTE = new FieldId(UUID.randomUUID());
    private static final FieldId REASON = new FieldId(UUID.randomUUID());
    private static final FieldId SYSTEM = new FieldId(UUID.randomUUID());

    private static final RequestType TYPE = new RequestType(
            new RequestTypeId(UUID.randomUUID()),
            "アカウント申請",
            "",
            "",
            WorkCategory.SERVICE_REQUEST,
            false,
            List.of(
                    new FormField(NOTE, new FieldDefinition("メモ", FieldKind.SHORT_TEXT, false, List.of(), null)),
                    new FormField(REASON, new FieldDefinition("理由", FieldKind.LONG_TEXT, true, List.of(), null)),
                    new FormField(
                            SYSTEM,
                            new FieldDefinition("システム", FieldKind.SELECT, false, List.of("メール", "Wiki"), null))));

    @Test
    @Requirement(id = "R69-0-2")
    void answersFollowTheFormOrderAndSkipBlankOptionalFields() {
        RequestContent content =
                RequestContent.fill(TYPE, " 申請 ", " 詳細 ", Map.of(SYSTEM, "Wiki", REASON, " 入社 ", NOTE, " "));

        assertThat(content.summary()).isEqualTo("申請");
        assertThat(content.details()).isEqualTo("詳細");
        assertThat(content.answers())
                .containsExactly(
                        new Answer(REASON, "理由", FieldKind.LONG_TEXT, "入社"),
                        new Answer(SYSTEM, "システム", FieldKind.SELECT, "Wiki"));
    }

    @Test
    @Requirement(id = "R69-0-2")
    void requiredFieldMustBeAnswered() {
        assertThatThrownBy(() -> RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "  ")))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("理由 is required");
    }

    @Test
    @Requirement(id = "R69-0-2")
    void selectAnswerMustBeAnOption() {
        assertThatThrownBy(() -> RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "x", SYSTEM, "Slack")))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("システム must be one of its options");
    }

    @Test
    @Requirement(id = "R69-0-2")
    void answerForAFieldNotOnTheFormIsRejected() {
        FieldId stranger = new FieldId(UUID.randomUUID());

        assertThatThrownBy(() -> RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "x", stranger, "y")))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void textAnswersHaveLengthLimits() {
        assertThat(RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "x", NOTE, "あ".repeat(255)))
                        .answers())
                .hasSize(2);
        assertThatThrownBy(() -> RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "x", NOTE, "あ".repeat(256))))
                .isInstanceOf(InvalidInputException.class);
        assertThat(RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "あ".repeat(10_000)))
                        .answers())
                .hasSize(1);
        assertThatThrownBy(() -> RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "あ".repeat(10_001))))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-2")
    void summaryIsRequiredAndDetailsAreOptional() {
        assertThatThrownBy(() -> RequestContent.fill(TYPE, " ", "", Map.of(REASON, "x")))
                .isInstanceOf(InvalidInputException.class);
        assertThat(RequestContent.fill(TYPE, "申請", "", Map.of(REASON, "x")).details())
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-2")
    void aFieldShowsWhenItsOptionIsAmongTheChoicesOfAMultiSelect() {
        FieldId sites = new FieldId(UUID.randomUUID());
        FieldId room = new FieldId(UUID.randomUUID());
        RequestType type = new RequestType(
                new RequestTypeId(UUID.randomUUID()),
                "障害",
                "",
                "",
                WorkCategory.INCIDENT,
                false,
                List.of(
                        new FormField(
                                sites,
                                new FieldDefinition("拠点", FieldKind.MULTI_SELECT, true, List.of("東京", "大阪"), null)),
                        new FormField(
                                room,
                                new FieldDefinition(
                                        "大阪の部屋", FieldKind.SHORT_TEXT, true, List.of(), new ShownWhen(0, "大阪")))));

        assertThat(RequestContent.fill(type, "停電", "", Map.of(sites, "東京", room, "3F"))
                        .answers())
                .containsExactly(new Answer(sites, "拠点", FieldKind.MULTI_SELECT, "東京"));
        assertThatThrownBy(() -> RequestContent.fill(type, "停電", "", Map.of(sites, "大阪\n東京")))
                .hasMessage("大阪の部屋 is required");
        assertThat(RequestContent.fill(type, "停電", "", Map.of(sites, "大阪\n東京", room, "3F"))
                        .answers())
                .extracting(Answer::value)
                .containsExactly("東京\n大阪", "3F");
    }

    @Test
    @Requirement(id = "R69-0-2")
    void fieldsHiddenByTheirConditionAreNeitherRequiredNorKept() {
        FieldId os = new FieldId(UUID.randomUUID());
        FieldId version = new FieldId(UUID.randomUUID());
        FieldId chip = new FieldId(UUID.randomUUID());
        RequestType type = new RequestType(
                new RequestTypeId(UUID.randomUUID()),
                "PC の相談",
                "",
                "",
                WorkCategory.SERVICE_REQUEST,
                false,
                List.of(
                        new FormField(
                                os, new FieldDefinition("OS", FieldKind.SELECT, true, List.of("Windows", "Mac"), null)),
                        new FormField(
                                version,
                                new FieldDefinition(
                                        "macOS のバージョン",
                                        FieldKind.SELECT,
                                        true,
                                        List.of("14", "15"),
                                        new ShownWhen(0, "Mac"))),
                        new FormField(
                                chip,
                                new FieldDefinition(
                                        "チップ", FieldKind.SHORT_TEXT, true, List.of(), new ShownWhen(1, "15")))));

        assertThat(RequestContent.fill(type, "相談", "", Map.of(os, "Windows", version, "15", chip, "M4"))
                        .answers())
                .containsExactly(new Answer(os, "OS", FieldKind.SELECT, "Windows"));
        assertThatThrownBy(() -> RequestContent.fill(type, "相談", "", Map.of(os, " Mac ")))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("macOS のバージョン is required");
        assertThat(RequestContent.fill(type, "相談", "", Map.of(os, "Mac", version, "14", chip, "M4"))
                        .answers())
                .extracting(Answer::label)
                .containsExactly("OS", "macOS のバージョン");
        assertThatThrownBy(() -> RequestContent.fill(type, "相談", "", Map.of(os, "Mac", version, "15")))
                .hasMessage("チップ is required");
    }
}
