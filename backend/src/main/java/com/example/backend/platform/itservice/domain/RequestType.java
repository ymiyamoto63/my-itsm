package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.identity.domain.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public record RequestType(
        RequestTypeId id,
        String name,
        String description,
        String group,
        WorkCategory workCategory,
        boolean standardChange,
        List<FormField> fields) {

    public RequestType {
        fields = List.copyOf(fields);
    }

    public List<FormField> visibleFields(Map<FieldId, String> values) {
        List<FormField> visible = new ArrayList<>();
        boolean[] shown = new boolean[fields.size()];
        for (int position = 0; position < fields.size(); position++) {
            FormField field = fields.get(position);
            ShownWhen condition = field.definition().shownWhen();
            shown[position] = condition == null
                    || (shown[condition.field()]
                            && FieldValue.choices(values.getOrDefault(
                                            fields.get(condition.field()).id(), ""))
                                    .contains(condition.option()));
            if (shown[position]) {
                visible.add(field);
            }
        }
        return visible;
    }

    public boolean isOfferedTo(User viewer) {
        return viewer.role().isStaff() || workCategory.isOfferedToCustomers();
    }

    public boolean acceptsReporter(User reporter) {
        return reporter.role().isStaff() ? workCategory.isRaisedByStaff() : workCategory.isOfferedToCustomers();
    }
}
