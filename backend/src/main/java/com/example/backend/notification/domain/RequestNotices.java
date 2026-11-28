package com.example.backend.notification.domain;

import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.StatusLabel;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public record RequestNotices(URI baseUrl) {

    public List<Notice> forSubmission(ServiceRequest request) {
        return List.of(new Notice(
                request.reporter().id(),
                subject(request, "依頼を受け付けました: " + request.content().summary()),
                """
                %s さん

                依頼を受け付けました。担当者から連絡しますので、しばらくお待ちください。

                %s %s
                %s
                """.formatted(
                                request.reporter().displayName(),
                                request.key().value(),
                                request.content().summary(),
                                portalLink(request))));
    }

    public List<Notice> forActivity(ServiceRequest request, Activity activity) {
        Participant actor = activity.actor();
        return switch (activity.change()) {
            case ActivityChange.Commented comment when comment.internal() -> List.of();
            case ActivityChange.Commented comment
            when actor.equals(request.reporter()) ->
                toOtherThan(actor, request.assignee(), assigneeReply(request, actor, comment.body()));
            case ActivityChange.Commented comment ->
                toOtherThan(actor, request.reporter(), reporterReply(request, actor, comment.body()));
            case ActivityChange.StatusChanged change ->
                toOtherThan(actor, request.reporter(), statusChanged(request, change.to()));
            case ActivityChange.AssigneeChanged change -> toOtherThan(actor, change.to(), assigned(request));
            case ActivityChange.PriorityChanged ignored -> List.of();
            case ActivityChange.ApprovalDecided ignored -> List.of();
        };
    }

    public List<Notice> forApproval(ServiceRequest request, List<Participant> approvers) {
        return approvers.stream()
                .map(approver -> new Notice(
                        approver.id(),
                        subject(request, "承認をお願いします: " + request.content().summary()),
                        """
                        %s さん

                        %s さんの依頼「%s」の承認をお願いします。
                        依頼のページで内容を確かめて、承認するか却下してください。

                        %s
                        """.formatted(
                                        approver.displayName(),
                                        request.reporter().displayName(),
                                        request.content().summary(),
                                        portalLink(request))))
                .toList();
    }

    private interface Message {
        Notice to(Participant recipient);
    }

    private static List<Notice> toOtherThan(Participant actor, @Nullable Participant recipient, Message message) {
        return recipient == null || Objects.equals(recipient, actor) ? List.of() : List.of(message.to(recipient));
    }

    private Message reporterReply(ServiceRequest request, Participant actor, String body) {
        return recipient ->
                new Notice(recipient.id(), subject(request, actor.displayName() + " さんから返信がありました"), """
                %s さん

                %s さんから返信がありました。

                %s

                依頼のページから返信できます。
                %s
                """.formatted(
                                recipient.displayName(), actor.displayName(), body, portalLink(request)));
    }

    private Message assigneeReply(ServiceRequest request, Participant actor, String body) {
        return recipient ->
                new Notice(recipient.id(), subject(request, actor.displayName() + " さんから返信がありました"), """
                %s さん

                担当している依頼に %s さんから返信がありました。

                %s

                %s
                """.formatted(
                                recipient.displayName(), actor.displayName(), body, queueLink(request)));
    }

    private Message statusChanged(ServiceRequest request, StatusLabel to) {
        return recipient ->
                new Notice(recipient.id(), subject(request, "ステータスが「" + to.name() + "」になりました"), """
                %s さん

                依頼「%s」のステータスが「%s」になりました。

                %s
                """.formatted(
                                recipient.displayName(), request.content().summary(), to.name(), portalLink(request)));
    }

    private Message assigned(ServiceRequest request) {
        return recipient -> new Notice(
                recipient.id(),
                subject(request, "担当者になりました: " + request.content().summary()),
                """
                %s さん

                依頼「%s」の担当者になりました。

                %s
                """.formatted(recipient.displayName(), request.content().summary(), queueLink(request)));
    }

    private static String subject(ServiceRequest request, String text) {
        return "[" + request.key().value() + "] " + text;
    }

    private String portalLink(ServiceRequest request) {
        return baseUrl.resolve("/requests/" + request.key().value()).toString();
    }

    private String queueLink(ServiceRequest request) {
        return baseUrl.resolve("/queue/" + request.key().value()).toString();
    }
}
