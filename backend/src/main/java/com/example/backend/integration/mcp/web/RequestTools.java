package com.example.backend.integration.mcp.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.FormField;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
class RequestTools {

    record Field(String id, String label, String kind, boolean required, List<String> options) {}

    record Form(String id, String name, String description, List<Field> fields) {}

    record Service(String key, String name, String description, List<Form> forms) {}

    record Services(List<Service> services) {}

    record Created(String key, String summary, String status, String path) {}

    record Replied(String key, String path) {}

    private final ItServiceAdministration itServices;
    private final RequestPortal portal;

    RequestTools(ItServiceAdministration itServices, RequestPortal portal) {
        this.itServices = itServices;
        this.portal = portal;
    }

    @McpTool(
            name = "list_request_forms",
            description = "Lists the services the signed-in user may raise requests to, with the forms (request types)"
                    + " and their fields. Call it before create_request.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    Services listRequestForms(
            @McpToolParam(
                            description = "A service key such as NET, to list the forms of that service only",
                            required = false)
                    @Nullable
                    String service) {
        User viewer = ItsmTools.signedIn();
        List<ItService> services = service == null || service.isBlank()
                ? itServices.listItServicesFor(viewer)
                : List.of(itServices.getItServiceFor(viewer, new ItServiceKey(service.strip())));
        return new Services(services.stream()
                .map(itService -> new Service(
                        itService.key().value(),
                        itService.details().name(),
                        itService.details().description(),
                        itServices.listRequestTypesFor(viewer, itService.key()).stream()
                                .map(RequestTools::formOf)
                                .toList()))
                .toList());
    }

    @McpTool(
            name = "create_request",
            description = "Raises a request as the signed-in user, on a form that list_request_forms returned."
                    + " Confirm the content with the user before calling it.",
            annotations =
                    @McpTool.McpAnnotations(
                            readOnlyHint = false,
                            destructiveHint = false,
                            idempotentHint = false,
                            openWorldHint = false))
    Created createRequest(
            @McpToolParam(description = "The service key, such as NET") String service,
            @McpToolParam(description = "The form id from list_request_forms") String form,
            @McpToolParam(description = "A one-line summary of the request") String summary,
            @McpToolParam(description = "The details of the request", required = false) @Nullable String details,
            @McpToolParam(description = "Answers to the form's fields, keyed by field id", required = false) @Nullable
                    Map<String, String> fields) {
        User reporter = ItsmTools.signedIn();
        ServiceRequest created = portal.submit(
                reporter,
                new ItServiceKey(service.strip()),
                new RequestTypeId(uuidOf(form)),
                summary,
                details == null ? "" : details,
                answersOf(fields),
                null,
                List.of(),
                Set.of());
        return new Created(
                created.key().value(),
                created.content().summary(),
                created.status().name(),
                "/requests/" + created.key().value());
    }

    @McpTool(
            name = "reply_to_request",
            description = "Adds a reply as the signed-in user to a request they reported or take part in."
                    + " Confirm the text with the user before calling it.",
            annotations =
                    @McpTool.McpAnnotations(
                            readOnlyHint = false,
                            destructiveHint = false,
                            idempotentHint = false,
                            openWorldHint = false))
    Replied replyToRequest(
            @McpToolParam(description = "The request key, such as NET-12") String key,
            @McpToolParam(description = "The text of the reply") String body) {
        RequestKey requestKey = RequestKey.parse(key);
        var _ = portal.reply(ItsmTools.signedIn(), requestKey, body, List.of());
        return new Replied(requestKey.value(), "/requests/" + requestKey.value());
    }

    private static Form formOf(RequestType type) {
        return new Form(
                type.id().value().toString(),
                type.name(),
                type.description(),
                type.fields().stream().map(RequestTools::fieldOf).toList());
    }

    private static Field fieldOf(FormField field) {
        return new Field(
                field.id().value().toString(),
                field.definition().label(),
                field.definition().kind().name(),
                field.definition().required(),
                field.definition().options());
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
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException("not an id: " + id);
        }
    }
}
