package com.example.backend.servicedesk.stafffield.application;

import com.example.backend.platform.identity.application.StaffDirectory;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.FieldKind;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.stafffield.domain.StaffAnswer;
import com.example.backend.servicedesk.stafffield.domain.StaffField;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldDraft;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldId;
import com.example.backend.shared.application.AdminOnly;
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

    private final SupportDesks supportDesks;
    private final RequestChanges requests;
    private final StaffFields fields;
    private final StaffDirectory staff;
    private final ApplicationEventPublisher events;

    public StaffFieldBook(
            SupportDesks supportDesks,
            RequestChanges requests,
            StaffFields fields,
            StaffDirectory staff,
            ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.requests = requests;
        this.fields = fields;
        this.staff = staff;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<StaffField> list(SupportDeskKey key) {
        return fields.findBySupportDesk(supportDesk(key));
    }

    @AdminOnly
    @Transactional
    public List<StaffField> replace(SupportDeskKey key, List<StaffFieldDraft> drafts, User actor) {
        if (drafts.size() > MAX_FIELDS) {
            throw new InvalidInputException("a supportDesk has at most " + MAX_FIELDS + " staff fields");
        }
        if (drafts.stream().map(StaffFieldDraft::label).distinct().count() != drafts.size()) {
            throw new InvalidInputException("staff field labels must be unique");
        }
        SupportDeskId supportDesk = supportDesk(key);
        List<StaffField> before = fields.findBySupportDesk(supportDesk);
        Set<StaffFieldId> known = before.stream().map(StaffField::id).collect(Collectors.toSet());
        if (!drafts.stream().map(StaffFieldDraft::id).filter(Objects::nonNull).allMatch(known::contains)) {
            throw new InvalidInputException("a staff field is not in " + key.value());
        }
        fields.replace(supportDesk, drafts);
        List<StaffField> after = fields.findBySupportDesk(supportDesk);
        List<SettingChange> changes =
                SettingChange.differences(new SettingChange("staffFields", describe(before), describe(after)));
        if (!changes.isEmpty()) {
            events.publishEvent(
                    new SupportDeskSettingChanged(actor, key, SupportDeskSetting.STAFF_FIELDS_CHANGED, null, changes));
        }
        return after;
    }

    @Transactional(readOnly = true)
    public List<StaffAnswer> forRequest(RequestKey key) {
        ServiceRequest request = requests.get(key);
        return fields.answers(supportDesk(key.supportDesk()), request.id());
    }

    @Transactional
    public StaffAnswer answer(RequestKey key, StaffFieldId id, String value) {
        ServiceRequest request = requests.get(key);
        StaffField field = fields.findBySupportDesk(supportDesk(key.supportDesk())).stream()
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

    private SupportDeskId supportDesk(SupportDeskKey key) {
        return supportDesks
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()))
                .id();
    }
}
