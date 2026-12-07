package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.AssistantQuestion;
import com.example.backend.integration.assistant.domain.Citation;
import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.NotFoundException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
@SignedIn
public class AssistantReplies {

    private final AssistantSettingsStore settings;
    private final AssistantAgent agent;
    private final ScreenReader screens;

    AssistantReplies(AssistantSettingsStore settings, AssistantAgent agent, ScreenReader screens) {
        this.settings = settings;
        this.agent = agent;
        this.screens = screens;
    }

    public Conversation prepare(User asker, AssistantQuestion question) {
        if (!settings.enabled()) {
            throw new NotFoundException("the assistant is turned off");
        }
        var context = question.context();
        String screen = context == null ? null : screens.describe(asker, context);
        return new Conversation(asker.id(), question.prompt(screen));
    }

    public void answer(Conversation conversation, ReplyListener listener) {
        if (!agent.isConnected()) {
            listener.notConnected();
            return;
        }
        StringBuilder answer = new StringBuilder();
        List<SearchResult> results = new ArrayList<>();
        agent.run(conversation.endUser(), conversation.turns(), new AssistantAgent.Listener() {
            @Override
            public void text(String delta) {
                answer.append(delta);
                listener.text(delta);
            }

            @Override
            public void searched(List<SearchResult> found) {
                results.addAll(found);
            }
        });
        listener.cited(Citation.of(answer.toString(), results));
    }

    public record Conversation(UserId endUser, List<ConversationTurn> turns) {

        public Conversation {
            turns = List.copyOf(turns);
        }
    }

    public interface ReplyListener {

        void text(String delta);

        void cited(List<Citation> citations);

        void notConnected();
    }
}
