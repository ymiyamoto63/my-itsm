package com.example.backend.platform.organization;

import com.example.backend.platform.organization.EndpointSweep.Endpoint;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

final class ReferenceSweep {

    private static final int DEPTH = 4;
    private static final int FORBIDDEN = 403;
    private static final int NOT_FOUND = 404;
    private static final AtomicInteger NAMES = new AtomicInteger();

    private ReferenceSweep() {}

    enum Reference {
        REQUEST,
        REQUEST_TYPE,
        SERVICE,
        ORGANIZATION,
        COMPANY,
        CUSTOMER,
        CUSTOMER_EMAIL,
        ATTACHMENT,
        ASSET,
        ASSET_TYPE,
        TEAM;

        static Optional<Reference> named(String field, Class<?> type) {
            boolean text = type.equals(String.class);
            return Optional.ofNullable(
                    switch (field) {
                        case "requestKey", "keys" -> REQUEST;
                        case "target", "key" -> text ? REQUEST : null;
                        case "requestTypeId", "requestTypes" -> REQUEST_TYPE;
                        case "itServiceKey", "itServices" -> SERVICE;
                        case "sharedWith", "organizationId", "organizations" -> ORGANIZATION;
                        case "companyId" -> COMPANY;
                        case "customerId", "reporterId", "recipientIds" -> CUSTOMER;
                        case "email", "owner" -> CUSTOMER_EMAIL;
                        case "attachmentId", "attachmentIds" -> ATTACHMENT;
                        case "assetIds", "targetId" -> ASSET;
                        case "typeId" -> ASSET_TYPE;
                        case "teamId", "teams" -> TEAM;
                        default -> null;
                    });
        }
    }

    record Call(Endpoint endpoint, String foreign, String own) {

        @Override
        public String toString() {
            return endpoint.toString();
        }
    }

    record Outcome(List<String> leaks, Set<String> accepted, Set<String> unexercised) {}

    static Outcome exercise(
            MockMvcTester mvc,
            List<Call> calls,
            RequestPostProcessor as,
            Predicate<MvcTestResult> shows,
            UnaryOperator<String> renewed) {
        List<String> leaks = new ArrayList<>();
        Set<String> accepted = new TreeSet<>();
        Set<String> unexercised = new TreeSet<>();
        for (Call call : calls) {
            MvcTestResult result = EndpointSweep.call(mvc, call.endpoint(), as, call.foreign());
            if (result.getUnresolvedException() == null && shows.test(result)) {
                leaks.add(call + " with references to the other side showed " + EndpointSweep.body(result));
            }
            if (result.getResponse().getStatus() / 100 == 2) {
                accepted.add(call.endpoint().verb() + " " + call.endpoint().pattern());
            }
            int status = EndpointSweep.call(mvc, call.endpoint(), as, renewed.apply(call.own()))
                    .getResponse()
                    .getStatus();
            if (status / 100 != 2 && status != FORBIDDEN && status != NOT_FOUND) {
                unexercised.add(call.endpoint().verb() + " " + call.endpoint().pattern());
            }
        }
        return new Outcome(leaks, accepted, unexercised);
    }

    static List<Call> calls(
            RequestMappingHandlerMapping mappings,
            BiFunction<String, String, String> pathValue,
            Map<Reference, String> own,
            Map<Reference, String> foreign,
            Function<@Nullable Object, String> written) {
        List<Call> calls = new ArrayList<>();
        mappings.getHandlerMethods().forEach((info, method) -> {
            for (var parameter : method.getMethodParameters()) {
                if (!parameter.hasParameterAnnotation(RequestBody.class)) {
                    continue;
                }
                Type type = parameter.getGenericParameterType();
                Body foreignBody = new Body(foreign, own);
                Object foreignValue = foreignBody.valueOf(type, "", DEPTH);
                if (!foreignBody.differs) {
                    continue;
                }
                Object ownValue = new Body(own, own).valueOf(type, "", DEPTH);
                for (RequestMethod verb : verbsOf(info)) {
                    for (String pattern : info.getPatternValues()) {
                        Endpoint endpoint = new Endpoint(verb, pattern, EndpointSweep.fill(pattern, pathValue));
                        calls.add(new Call(endpoint, written.apply(foreignValue), written.apply(ownValue)));
                    }
                }
            }
        });
        calls.sort(Comparator.comparing(Call::toString));
        return calls;
    }

    private static Collection<RequestMethod> verbsOf(RequestMappingInfo info) {
        var verbs = info.getMethodsCondition().getMethods();
        return verbs.isEmpty() ? List.of(RequestMethod.POST) : verbs;
    }

    private static final class Body {

        private final Map<Reference, String> values;
        private final Map<Reference, String> own;
        private boolean differs;

        Body(Map<Reference, String> values, Map<Reference, String> own) {
            this.values = values;
            this.own = own;
        }

        @Nullable
        Object valueOf(Type type, String field, int depth) {
            return valueOf(type, field, depth, true);
        }

        private @Nullable Object valueOf(Type type, String field, int depth, boolean referring) {
            Class<?> raw = rawOf(type);
            Optional<Reference> reference = Reference.named(field, elementOf(type));
            if (referring && reference.isPresent() && values.containsKey(reference.get())) {
                String value = values.getOrDefault(reference.get(), "");
                differs |= !value.equals(own.get(reference.get()));
                return Collection.class.isAssignableFrom(raw) ? List.of(value) : value;
            }
            if (Collection.class.isAssignableFrom(raw)) {
                Type element = argumentOf(type, 0);
                Class<?> elementClass = rawOf(element);
                Object value = depth > 0 && (elementClass.isRecord() || elementClass.isEnum())
                        ? valueOf(element, field, depth - 1, referring)
                        : null;
                return value == null ? List.of() : List.of(value);
            }
            if (raw.isRecord()) {
                return depth > 0 ? recordOf(raw, depth - 1, referring && !field.equals("seen")) : null;
            }
            return plain(raw, field);
        }

        private @Nullable Object recordOf(Class<?> type, int depth, boolean referring) {
            RecordComponent[] components = type.getRecordComponents();
            if (referring && isCustomer(components) && values.containsKey(Reference.ORGANIZATION)) {
                String organization = values.getOrDefault(Reference.ORGANIZATION, "");
                differs |= !organization.equals(own.get(Reference.ORGANIZATION));
                return Map.of("kind", "ORGANIZATION", "id", organization);
            }
            Map<String, @Nullable Object> fields = new LinkedHashMap<>();
            for (RecordComponent component : components) {
                String name = component.getName();
                boolean refers = referring
                        && Reference.named(name, elementOf(component.getGenericType()))
                                .filter(values::containsKey)
                                .isPresent();
                boolean optional = component.getAnnotatedType().isAnnotationPresent(Nullable.class);
                fields.put(
                        name,
                        optional && !refers && !name.equals("customers")
                                ? null
                                : valueOf(component.getGenericType(), name, depth, referring));
            }
            if (fields.containsKey("audience") && fields.containsKey("customers")) {
                fields.put("audience", "CUSTOMERS");
            }
            return fields;
        }

        private static boolean isCustomer(RecordComponent[] components) {
            return components.length == 2
                    && components[0].getName().equals("kind")
                    && components[0].getType().isEnum()
                    && components[1].getName().equals("id")
                    && components[1].getType().equals(UUID.class);
        }

        private static @Nullable Object plain(Class<?> type, String field) {
            if (type.isEnum()) {
                Object[] constants = type.getEnumConstants();
                return constants.length == 0 ? null : ((Enum<?>) constants[0]).name();
            }
            if (type.equals(String.class)) {
                return switch (field) {
                    case "zone", "timeZone" -> "Asia/Tokyo";
                    case "priority" -> "P3";
                    case "address", "digestAddress", "contact" -> "reference.sweep@example.com";
                    default -> "reference sweep " + field + " " + NAMES.incrementAndGet();
                };
            }
            if (type.equals(Boolean.class) || type.equals(boolean.class)) {
                return false;
            }
            if (Number.class.isAssignableFrom(type) || type.isPrimitive()) {
                return type.equals(BigDecimal.class) ? new BigDecimal("99.9") : 1;
            }
            if (type.equals(LocalDate.class)) {
                return LocalDate.now(ZoneId.of("Asia/Tokyo")).toString();
            }
            if (type.equals(LocalTime.class)) {
                return "09:00";
            }
            if (type.equals(LocalDateTime.class)) {
                return LocalDate.now(ZoneId.of("Asia/Tokyo")).atTime(9, 0).toString();
            }
            if (type.equals(Instant.class)) {
                return Instant.now().minus(Duration.ofHours(1)).toString();
            }
            if (Map.class.isAssignableFrom(type)) {
                return Map.of();
            }
            return null;
        }

        private static Class<?> elementOf(Type type) {
            Class<?> raw = rawOf(type);
            return Collection.class.isAssignableFrom(raw) ? rawOf(argumentOf(type, 0)) : raw;
        }

        private static Type argumentOf(Type type, int index) {
            return type instanceof ParameterizedType parameterized
                    ? parameterized.getActualTypeArguments()[index]
                    : Object.class;
        }

        private static Class<?> rawOf(Type type) {
            if (type instanceof ParameterizedType parameterized) {
                return (Class<?>) parameterized.getRawType();
            }
            return type instanceof Class<?> plain ? plain : Object.class;
        }
    }
}
