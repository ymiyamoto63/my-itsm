package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.Proposal;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.FormField;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.workflow.domain.ReporterAction;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.selfservice.helpcenter.application.HelpCenter;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults.FoundArticle;
import com.example.backend.servicedesk.request.application.RequestDesk;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.QueueFilter;
import com.example.backend.servicedesk.request.domain.QueueQuery;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.servicefile.application.ServiceFileLibrary;
import com.example.backend.servicedesk.servicefile.domain.FoundServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFile;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SearchTerms;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class AssistantTools {

    public static final int RESULT_LIMIT = 5;
    public static final int TEXT_LIMIT = 3_000;
    static final int EXCERPT_LEAD = 300;
    static final String TOO_MANY_PROPOSALS = "1 回の答えで見せられる案は " + Proposal.MAX_PER_ANSWER + " 件までです。";

    private final HelpCenter helpCenter;
    private final RequestPortal requests;
    private final RequestDesk desk;
    private final ItServiceAdministration itServices;
    private final ServiceFileLibrary serviceFiles;

    AssistantTools(
            HelpCenter helpCenter,
            RequestPortal requests,
            RequestDesk desk,
            ItServiceAdministration itServices,
            ServiceFileLibrary serviceFiles) {
        this.helpCenter = helpCenter;
        this.requests = requests;
        this.desk = desk;
        this.itServices = itServices;
        this.serviceFiles = serviceFiles;
    }

    public Toolbox forAsker(User asker) {
        return new Toolbox(asker);
    }

    public final class Toolbox {

        private final User asker;
        private final List<SearchResult> found = new ArrayList<>();
        private final List<Proposal> proposals = new ArrayList<>();

        private Toolbox(User asker) {
            this.asker = asker;
        }

        public boolean forStaff() {
            return asker.role().isStaff();
        }

        public synchronized String searchArticles(String query) {
            return answering(() -> {
                List<FoundArticle> articles =
                        helpCenter.search(asker, new SearchTerms(query)).articles();
                if (articles.isEmpty()) {
                    return "該当する記事はありません。";
                }
                StringBuilder text = new StringBuilder();
                for (FoundArticle article : articles.subList(0, Math.min(articles.size(), RESULT_LIMIT))) {
                    String path = "/portal/" + article.itService().key().value() + "/articles/"
                            + article.article().id().value();
                    int n = cite(
                            "ARTICLE:" + article.article().id().value(),
                            article.article().title(),
                            path);
                    text.append('[')
                            .append(n)
                            .append("] ")
                            .append(article.article().title())
                            .append(" (サービス ")
                            .append(article.itService().details().name())
                            .append(")\n")
                            .append(clipped(article.article().body()))
                            .append("\n\n");
                }
                return text.toString().strip();
            });
        }

        public synchronized String getRequest(String key) {
            return answering(() -> {
                RequestKey requestKey = RequestKey.parse(key.strip());
                ServiceRequest request = requests.get(asker, requestKey);
                int n = cite(
                        "REQUEST:" + request.id().value(),
                        request.key().value() + " " + request.content().summary(),
                        "/requests/" + request.key().value());
                StringBuilder text = new StringBuilder()
                        .append('[')
                        .append(n)
                        .append("] 依頼 ")
                        .append(request.key().value())
                        .append(": ")
                        .append(request.content().summary())
                        .append("\n種類: ")
                        .append(request.requestTypeName())
                        .append("\n状態: ")
                        .append(request.status().name())
                        .append("\n本文:\n")
                        .append(clipped(request.content().details()))
                        .append("\n\nやり取り:");
                for (Activity activity : requests.activity(asker, requestKey)) {
                    if (activity.change() instanceof ActivityChange.Commented comment && !comment.deleted()) {
                        text.append("\n- ")
                                .append(activity.actor().isStaff() ? "担当者" : "お客様")
                                .append(comment.internal() ? " (社内メモ)" : "")
                                .append(": ")
                                .append(clipped(comment.body()));
                    }
                }
                return text.toString();
            });
        }

        public synchronized String listMyRequests() {
            return answering(() -> {
                List<ServiceRequest> mine = requests.listMine(asker);
                if (mine.isEmpty()) {
                    return "あなたの依頼はありません。";
                }
                StringBuilder text = new StringBuilder();
                for (ServiceRequest request : mine) {
                    text.append(request.key().value())
                            .append(' ')
                            .append(request.content().summary())
                            .append(" (状態 ")
                            .append(request.status().name())
                            .append(")\n");
                }
                return text.toString().strip();
            });
        }

        public synchronized String searchResolvedRequests(String query) {
            if (!forStaff()) {
                return "担当者だけが使えます。";
            }
            return answering(() -> {
                List<ServiceRequest> resolved = desk.queue(asker, resolvedMatching(query));
                if (resolved.isEmpty()) {
                    return "該当する解決済みの依頼はありません。";
                }
                StringBuilder text = new StringBuilder();
                for (ServiceRequest request : resolved.subList(0, Math.min(resolved.size(), RESULT_LIMIT))) {
                    int n = cite(
                            "REQUEST:" + request.id().value(),
                            request.key().value() + " " + request.content().summary(),
                            "/requests/" + request.key().value());
                    text.append('[')
                            .append(n)
                            .append("] ")
                            .append(request.key().value())
                            .append(' ')
                            .append(request.content().summary())
                            .append('\n');
                }
                return text.append("やり取りは get_request で読めます。").toString();
            });
        }

        public synchronized String searchServiceFiles(String query) {
            if (!forStaff()) {
                return "担当者だけが使えます。";
            }
            return answering(() -> {
                SearchTerms terms = new SearchTerms(query);
                List<FoundServiceFile> found = serviceFiles.search(asker, terms, RESULT_LIMIT);
                if (found.isEmpty()) {
                    return "該当する配布ファイルはありません。";
                }
                StringBuilder text = new StringBuilder();
                for (FoundServiceFile each : found) {
                    ServiceFile file = each.file();
                    int n = cite(
                            "SERVICE_FILE:" + file.id().value(),
                            file.title(),
                            "/service-files/" + each.service().value());
                    text.append('[')
                            .append(n)
                            .append("] ")
                            .append(file.title())
                            .append(" (サービス ")
                            .append(each.service().value())
                            .append(' ')
                            .append(each.serviceName())
                            .append("、ファイル ")
                            .append(file.fileName())
                            .append(")\n")
                            .append(each.text().isEmpty() ? "(中身を読めないファイルです)" : excerpt(each.text(), terms))
                            .append("\n\n");
                }
                return text.toString().strip();
            });
        }

        public synchronized String listRequestForms(@Nullable String service) {
            return answering(() -> {
                List<ItService> offered = service == null || service.isBlank()
                        ? itServices.listItServicesFor(asker)
                        : List.of(itServices.getItServiceFor(asker, new ItServiceKey(service.strip())));
                StringBuilder text = new StringBuilder();
                for (ItService itService : offered) {
                    text.append("サービス ")
                            .append(itService.key().value())
                            .append(' ')
                            .append(itService.details().name())
                            .append('\n');
                    for (RequestType type : itServices.listRequestTypesFor(asker, itService.key()).stream()
                            .filter(type -> type.acceptsReporter(asker))
                            .toList()) {
                        text.append("- フォーム ")
                                .append(type.id().value())
                                .append(' ')
                                .append(type.name())
                                .append(": ")
                                .append(type.description())
                                .append('\n');
                        for (FormField field : type.fields()) {
                            text.append("  - 項目 ")
                                    .append(field.id().value())
                                    .append(' ')
                                    .append(field.definition().label())
                                    .append(" (")
                                    .append(field.definition().kind().name())
                                    .append(field.definition().required() ? "、必須" : "")
                                    .append(
                                            field.definition().options().isEmpty()
                                                    ? ""
                                                    : "、選択肢 "
                                                            + String.join(
                                                                    " / ",
                                                                    field.definition()
                                                                            .options()))
                                    .append(")\n");
                        }
                    }
                }
                return text.isEmpty() ? "依頼を出せるサービスはありません。" : text.toString().strip();
            });
        }

        public synchronized String proposeRequest(
                String service,
                String form,
                String summary,
                @Nullable String details,
                @Nullable Map<String, String> fields) {
            if (proposals.size() >= Proposal.MAX_PER_ANSWER) {
                return TOO_MANY_PROPOSALS;
            }
            return answering(() -> {
                ItServiceKey key = new ItServiceKey(service.strip());
                RequestType type = itServices.getRequestTypeFor(asker, key, new RequestTypeId(uuidOf(form)));
                if (!type.acceptsReporter(asker)) {
                    return "スタッフが自分で出せるのは問題と変更の依頼だけです。お客様の問い合わせは、お客様に代わって出してください。";
                }
                RequestContent content =
                        RequestContent.fill(type, summary, details == null ? "" : details, answersOf(fields));
                proposals.add(new Proposal.NewRequest(
                        key, itServices.getItServiceFor(asker, key).details().name(), type.id(), type.name(), content));
                return "依頼の案を利用者に見せました。利用者が確かめて送るまで、依頼は作られません。";
            });
        }

        public synchronized String proposeReply(String key, String body, boolean internal) {
            if (proposals.size() >= Proposal.MAX_PER_ANSWER) {
                return TOO_MANY_PROPOSALS;
            }
            if (internal && !forStaff()) {
                return "社内メモは担当者だけが書けます。";
            }
            return answering(() -> {
                ServiceRequest request = requests.get(asker, RequestKey.parse(key.strip()));
                if (!forStaff() && !reporterMayReply(request)) {
                    return "この依頼には、いまは返信できません。";
                }
                proposals.add(new Proposal.Reply(
                        request.key(),
                        request.content().summary(),
                        new ActivityChange.Commented(body, internal).body(),
                        internal,
                        forStaff()));
                return "返信の案を利用者に見せました。利用者が確かめて送るまで、返信は送られません。";
            });
        }

        private boolean reporterMayReply(ServiceRequest request) {
            return request.mayTake(asker, ReporterAction.REPLY)
                    && request.status().category().reporterActions().contains(ReporterAction.REPLY);
        }

        public synchronized List<SearchResult> found() {
            return List.copyOf(found);
        }

        public synchronized List<Proposal> proposals() {
            return List.copyOf(proposals);
        }

        private int cite(String documentId, String title, String path) {
            for (SearchResult result : found) {
                if (result.documentId().equals(documentId)) {
                    return result.n();
                }
            }
            int n = found.size() + 1;
            found.add(new SearchResult(n, documentId, title, path));
            return n;
        }
    }

    private static QueueFilter resolvedMatching(String query) {
        return new QueueQuery(
                        null,
                        null,
                        null,
                        List.of(StatusCategory.RESOLVED, StatusCategory.CLOSED),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        query,
                        null,
                        null,
                        null,
                        null)
                .toFilter();
    }

    static String excerpt(String original, SearchTerms terms) {
        String text = Normalizer.normalize(original, Normalizer.Form.NFKC);
        String lower = text.toLowerCase(Locale.ROOT);
        int at = terms.terms().stream()
                .mapToInt(lower::indexOf)
                .filter(index -> index >= 0)
                .min()
                .orElse(0);
        int start = Math.max(0, at - EXCERPT_LEAD);
        int end = Math.min(text.length(), start + TEXT_LIMIT);
        return (start > 0 ? "…" : "") + text.substring(start, end) + (end < text.length() ? "…" : "");
    }

    private static Map<FieldId, String> answersOf(@Nullable Map<String, String> fields) {
        Map<FieldId, String> answers = new LinkedHashMap<>();
        if (fields != null) {
            fields.forEach((id, value) -> answers.put(new FieldId(uuidOf(id)), value));
        }
        return answers;
    }

    private static UUID uuidOf(String id) {
        try {
            return UUID.fromString(id.strip());
        } catch (IllegalArgumentException notAnId) {
            throw new InvalidInputException("not an id: " + id);
        }
    }

    private static String answering(Supplier<String> tool) {
        try {
            return tool.get();
        } catch (NotFoundException missing) {
            return "見つかりません。この利用者には見えないか、存在しません。";
        } catch (InvalidInputException invalid) {
            return "入力が正しくありません: " + invalid.getMessage();
        }
    }

    private static String clipped(String text) {
        return text.length() <= TEXT_LIMIT ? text : text.substring(0, TEXT_LIMIT) + "…";
    }
}
