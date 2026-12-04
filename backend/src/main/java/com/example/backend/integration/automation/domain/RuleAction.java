package com.example.backend.integration.automation.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.net.URI;
import org.jspecify.annotations.Nullable;

public sealed interface RuleAction {

    record Assign(@Nullable UserId assignee) implements RuleAction {}

    record SetPriority(Priority priority) implements RuleAction {}

    record MoveTo(StatusId status) implements RuleAction {}

    record AddLabel(Label label) implements RuleAction {}

    record RemoveLabel(Label label) implements RuleAction {}

    record HandOver(TeamId team) implements RuleAction {}

    record Comment(String body, boolean internal) implements RuleAction {

        public Comment {
            body = Text.required(body, "comment", 10_000);
        }
    }

    enum Recipient {
        REPORTER,
        ASSIGNEE,
        ADDRESS
    }

    record Notify(Recipient recipient, @Nullable EmailAddress address, String subject, String body)
            implements RuleAction {

        public Notify {
            if ((recipient == Recipient.ADDRESS) != (address != null)) {
                throw new InvalidInputException("a mail names an address exactly when it goes to one");
            }
            subject = Text.required(subject, "subject", 200);
            body = Text.required(body, "body", 10_000);
        }
    }

    record CallWebhook(URI url) implements RuleAction {

        public CallWebhook {
            requireWebUrl(url, "a webhook");
        }
    }

    record PostToChat(ChatService service, URI url, String message) implements RuleAction {

        public PostToChat {
            requireWebUrl(url, "a chat message");
            message = Text.required(message, "message", 2_000);
        }
    }

    private static void requireWebUrl(URI url, String what) {
        String scheme = url.getScheme();
        if (!url.isAbsolute()
                || url.getHost() == null
                || !("https".equals(scheme) || "http".equals(scheme))
                || url.toString().length() > 2000) {
            throw new InvalidInputException(what + " needs an http or https URL");
        }
    }
}
