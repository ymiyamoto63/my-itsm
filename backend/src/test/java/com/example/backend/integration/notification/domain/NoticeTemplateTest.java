package com.example.backend.integration.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NoticeTemplateTest {

    @Test
    @Requirement(id = "R69-0-263")
    void placeholdersAreFilledOnceAndUnknownValuesAreLeftEmpty() {
        NoticeTemplate template = new NoticeTemplate(true, "  {{ key }} {{summary}}  ", "{{comment}}|{{rating}}|$1\n");

        assertThat(template.subject()).isEqualTo("{{ key }} {{summary}}");
        assertThat(template.renderSubject(Map.of("key", "IT-1", "summary", "{{key}}")))
                .isEqualTo("IT-1 {{key}}");
        assertThat(template.renderBody(Map.of("comment", "$2 \\ 円"))).isEqualTo("$2 \\ 円||$1\n");
    }

    @Test
    @Requirement(id = "R69-0-265", value = "お客様への通知文は件名と本文 (5,000 文字まで) が要り、その場面で使えない差し込みを書くと保存できない")
    void onlyTheEventsPlaceholdersAreAllowed() {
        NoticeTemplate template = new NoticeTemplate(true, "{{status}} {{sender}}", "{{comment}} {{Name}}");

        assertThatThrownBy(() -> template.checkedFor(CustomerEvent.SUBMITTED))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("unknown placeholders: comment, sender, status");
        NoticeTemplate reply = new NoticeTemplate(true, "{{sender}} {{key}}", "{{comment}} {{Name}}");
        assertThat(reply.checkedFor(CustomerEvent.REPLIED)).isEqualTo(reply);
        assertThatThrownBy(() -> reply.checkedFor(CustomerEvent.STATUS_CHANGED))
                .hasMessage("unknown placeholders: comment, sender");
    }

    @Test
    @Requirement(id = "R69-0-265")
    void everyStandardTemplateUsesOnlyItsOwnPlaceholders() {
        for (CustomerEvent event : CustomerEvent.values()) {
            assertThat(event.standard().checkedFor(event)).isEqualTo(event.standard());
            assertThat(event.standard().enabled()).isTrue();
        }
    }

    @Test
    @Requirement(id = "R69-0-265")
    void aSubjectAndABodyAreRequiredAndLimited() {
        assertThatThrownBy(() -> new NoticeTemplate(true, " ", "本文")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new NoticeTemplate(true, "件名", " \n")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new NoticeTemplate(true, "件名", "あ".repeat(NoticeTemplate.BODY_LIMIT + 1)))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new NoticeTemplate(true, "件名", "あ".repeat(NoticeTemplate.BODY_LIMIT)).body())
                .hasSize(NoticeTemplate.BODY_LIMIT);
    }
}
