package com.example.backend.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.InvalidInputException;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NoticeTemplateTest {

    @Test
    void placeholdersAreFilledOnceAndUnknownValuesAreLeftEmpty() {
        NoticeTemplate template = new NoticeTemplate(true, "  {{ key }} {{summary}}  ", "{{comment}}|{{rating}}|$1\n");

        assertThat(template.subject()).isEqualTo("{{ key }} {{summary}}");
        assertThat(template.renderSubject(Map.of("key", "IT-1", "summary", "{{key}}")))
                .isEqualTo("IT-1 {{key}}");
        assertThat(template.renderBody(Map.of("comment", "$2 \\ 円"))).isEqualTo("$2 \\ 円||$1\n");
    }

    @Test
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
    void everyStandardTemplateUsesOnlyItsOwnPlaceholders() {
        for (CustomerEvent event : CustomerEvent.values()) {
            assertThat(event.standard().checkedFor(event)).isEqualTo(event.standard());
            assertThat(event.standard().enabled()).isTrue();
        }
    }

    @Test
    void aSubjectAndABodyAreRequiredAndLimited() {
        assertThatThrownBy(() -> new NoticeTemplate(true, " ", "本文")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new NoticeTemplate(true, "件名", " \n")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new NoticeTemplate(true, "件名", "あ".repeat(NoticeTemplate.BODY_LIMIT + 1)))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new NoticeTemplate(true, "件名", "あ".repeat(NoticeTemplate.BODY_LIMIT)).body())
                .hasSize(NoticeTemplate.BODY_LIMIT);
        assertThat(new NoticeTemplate(false, "件名", "本文").withEnabled(true).enabled())
                .isTrue();
    }
}
