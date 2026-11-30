package com.example.backend.project.domain;

import com.example.backend.identity.domain.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public record RequestType(
        RequestTypeId id,
        String name,
        String description,
        String group,
        WorkCategory workCategory,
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
                            && condition
                                    .option()
                                    .equals(values.getOrDefault(
                                                    fields.get(condition.field())
                                                            .id(),
                                                    "")
                                            .strip()));
            if (shown[position]) {
                visible.add(field);
            }
        }
        return visible;
    }

    public boolean isOfferedTo(User viewer) {
        return viewer.role().isStaff() || workCategory.isOfferedToCustomers();
    }
}
