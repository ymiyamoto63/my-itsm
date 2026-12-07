package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.domain.UserId;
import java.util.List;

public interface AssistantAgent {

    boolean isConnected();

    void run(UserId endUser, List<ConversationTurn> conversation, Listener listener);

    interface Listener {

        void text(String delta);

        void searched(List<SearchResult> results);
    }
}
