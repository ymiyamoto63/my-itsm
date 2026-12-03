package com.example.backend;

import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.client.RestClient;

@TestComponent
public class Mailpit {

    public record ReceivedMail(String from, List<String> replyTo, String subject, String text, String fromName) {}

    private record Address(String Name, String Address) {}

    private record Summary(String ID, String Subject) {}

    private record Search(List<Summary> messages) {}

    private record Message(Address From, List<Address> ReplyTo, String Subject, String Text) {}

    private final RestClient api;

    Mailpit(@Value("${mailpit.url}") String url) {
        this.api = RestClient.create(url);
    }

    public List<ReceivedMail> receivedBy(String email) {
        Search search = Objects.requireNonNull(api.get()
                .uri(builder -> builder.path("/api/v1/search")
                        .queryParam("query", "to:" + email)
                        .build())
                .retrieve()
                .body(Search.class));
        return search.messages().reversed().stream()
                .map(summary -> Objects.requireNonNull(api.get()
                        .uri("/api/v1/message/{id}", summary.ID())
                        .retrieve()
                        .body(Message.class)))
                .map(message -> new ReceivedMail(
                        message.From().Address(),
                        message.ReplyTo().stream().map(Address::Address).toList(),
                        message.Subject(),
                        message.Text(),
                        message.From().Name()))
                .toList();
    }
}
