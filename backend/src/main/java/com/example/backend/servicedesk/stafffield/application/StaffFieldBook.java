package com.example.backend.servicedesk.stafffield.application;

import com.example.backend.platform.identity.application.StaffDirectory;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.FieldKind;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.stafffield.domain.StaffAnswer;
import com.example.backend.servicedesk.stafffield.domain.StaffField;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldDraft;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class StaffFieldBook {

    public static final int MAX_FIELDS = 20;

    private final ItServices itServices;
    private final RequestChanges requests;
    private final StaffFields fields;
    private final StaffDirectory staff;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public StaffFieldBook(
            ItServices itServices,
            RequestChanges requests,
            StaffFields fields,
            StaffDirectory staff,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.requests = requests;
        this.fields = fields;
        this.staff = staff;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<StaffField> list(ItServiceKey key) {
        return fields.findByItService(itService(key));
    }

    @StaffOnly
    @Transactional
    public List<StaffField> replace(ItServiceKey key, List<StaffFieldDraft> drafts, User actor) {
        stewards.check(actor, key);
        if (drafts.size() > MAX_FIELDS) {
            throw new InvalidInputException("a itService has at most " + MAX_FIELDS + " staff fields");
        }
        if (drafts.stream().map(StaffFieldDraft::label).distinct().count() != drafts.size()) {
            throw new InvalidInputException("staff field labels must be unique");
        }
        ItServiceId itService = itService(key);
        List<StaffField> before = fields.findByItService(itService);
        Set<StaffFieldId> known = before.stream().map(StaffField::id).collect(Collectors.toSet());
        if (!drafts.stream().map(StaffFieldDraft::id).filter(Objects::nonNull).allMatch(known::contains)) {
            throw new InvalidInputException("a staff field is not in " + key.value());
        }
        fields.replace(itService, drafts);
        List<StaffField> after = fields.findByItService(itService);
        List<SettingChange> changes =
                SettingChange.differences(new SettingChange("staffFields", describe(before), describe(after)));
        if (!changes.isEmpty()) {
            events.publishEvent(
                    new ItServiceSettingChanged(actor, key, ItServiceSetting.STAFF_FIELDS_CHANGED, null, changes));
        }
        return after;
    }

    @Transactional(readOnly = true)
    public List<StaffAnswer> forRequest(RequestKey key) {
        ServiceRequest request = requests.get(key);
        return fields.answers(itService(key.itService()), request.id());
    }

    @Transactional
    public StaffAnswer answer(RequestKey key, StaffFieldId id, String value) {
        ServiceRequest request = requests.editable(key);
        StaffField field = fields.findByItService(itService(key.itService())).stream()
                .filter(candidate -> candidate.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("no staff field " + id.value()));
        String accepted = field.accept(value);
        if (field.kind() == FieldKind.USER && !accepted.isEmpty() && !isStaff(accepted)) {
            throw new InvalidInputException(field.label() + " must be an agent or an admin");
        }
        fields.answer(request.id(), id, accepted);
        return new StaffAnswer(field, accepted);
    }

    private boolean isStaff(String id) {
        return staff.listStaff().stream()
                .anyMatch(user -> user.id().value().toString().equals(id));
    }

    private static String describe(List<StaffField> list) {
        return list.stream().map(StaffFieldBook::describe).collect(Collectors.joining("、"));
    }

    private static String describe(StaffField field) {
        return switch (field.kind()) {
            case SHORT_TEXT -> field.label() + "（短いテキスト）";
            case LONG_TEXT -> field.label() + "（長いテキスト）";
            case SELECT -> field.label() + "（選択肢: " + String.join(" / ", field.options()) + "）";
            case MULTI_SELECT -> field.label() + "（複数選択: " + String.join(" / ", field.options()) + "）";
            case DATE -> field.label() + "（日付）";
            case NUMBER -> field.label() + "（数値）";
            case CHECKBOX -> field.label() + "（チェックボックス）";
            case USER -> field.label() + "（ユーザー）";
        };
    }

    private ItServiceId itService(ItServiceKey key) {
        return itServices
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no itService " + key.value()))
                .id();
    }
}
