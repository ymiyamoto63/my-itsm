package com.example.backend.servicedesk.link.application;

import com.example.backend.servicedesk.requestmove.domain.RequestMoved;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class MovedLinks {

    private final RequestLinks links;

    MovedLinks(RequestLinks links) {
        this.links = links;
    }

    @EventListener
    void moved(RequestMoved event) {
        if (event.before().workCategory() != event.after().workCategory()) {
            links.removeUnfitting(event.after().id());
        }
    }
}
