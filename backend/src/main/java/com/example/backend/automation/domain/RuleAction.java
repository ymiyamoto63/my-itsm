package com.example.backend.automation.domain;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.StatusId;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.net.URI;
import org.jspecify.annotations.Nullable;

public sealed interface RuleAction {

    record Assign(@Nullable UserId assignee) implements RuleAction {}

    record SetPriority(Priority priority) implements RuleAction {}

    record MoveTo(StatusId status) implements RuleAction {}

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

        private static final int LONGEST_URL = 2000;

        public CallWebhook {
            String scheme = url.getScheme();
            if (!url.isAbsolute()
                    || url.getHost() == null
                    || !("https".equals(scheme) || "http".equals(scheme))
                    || url.toString().length() > LONGEST_URL) {
                throw new InvalidInputException("a webhook needs an http or https URL");
            }
        }
    }
}
