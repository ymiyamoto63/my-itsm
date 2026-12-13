package com.example.backend;

import com.example.backend.integration.notification.application.MailDispatch;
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

    private final MailDispatch dispatch;

    Mailpit(@Value("${mailpit.url}") String url, MailDispatch dispatch) {
        this.api = RestClient.create(url);
        this.dispatch = dispatch;
    }

    public void awaitTheDispatch() {
        try {
            for (int i = 0; i < 500 && !dispatch.isIdle(); i++) {
                Thread.sleep(10);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!dispatch.isIdle()) {
            throw new IllegalStateException("mails are still being sent after 5 seconds");
        }
    }

    public List<ReceivedMail> receivedBy(String email) {
        awaitTheDispatch();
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
