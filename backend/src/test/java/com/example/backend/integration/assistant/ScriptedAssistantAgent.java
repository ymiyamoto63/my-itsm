package com.example.backend.integration.assistant;

import com.example.backend.integration.assistant.application.AssistantAgent;
import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.Proposal;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Primary;

@TestComponent
@Primary
public class ScriptedAssistantAgent implements AssistantAgent {

    private @Nullable Script script;
    private final List<Run> runs = new ArrayList<>();

    public record Run(UserId asker, List<ConversationTurn> conversation) {}

    public record Script(List<String> deltas, List<SearchResult> results, List<Proposal> proposals, boolean fails) {

        public Script(List<String> deltas, List<SearchResult> results, boolean fails) {
            this(deltas, results, List.of(), fails);
        }
    }

    public void answerWith(Script answer) {
        script = answer;
    }

    public void disconnect() {
        script = null;
        runs.clear();
    }

    public List<Run> runs() {
        return List.copyOf(runs);
    }

    @Override
    public boolean isConnected() {
        return script != null;
    }

    @Override
    public void run(User asker, List<ConversationTurn> conversation, Listener listener) {
        Script answer = script;
        if (answer == null) {
            throw new IllegalStateException("the scripted agent is not connected");
        }
        runs.add(new Run(asker.id(), conversation));
        listener.searched(answer.results());
        answer.deltas().forEach(listener::text);
        if (answer.fails()) {
            throw new IllegalStateException("the scripted agent failed");
        }
        listener.proposed(answer.proposals());
    }
}
