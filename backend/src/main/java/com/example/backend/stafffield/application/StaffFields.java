package com.example.backend.stafffield.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.request.domain.RequestId;
import com.example.backend.stafffield.domain.StaffAnswer;
import com.example.backend.stafffield.domain.StaffField;
import com.example.backend.stafffield.domain.StaffFieldDraft;
import com.example.backend.stafffield.domain.StaffFieldId;
import java.util.List;

public interface StaffFields {

    List<StaffField> findByProject(ProjectId project);

    void replace(ProjectId project, List<StaffFieldDraft> fields);

    List<StaffAnswer> answers(ProjectId project, RequestId request);

    void answer(RequestId request, StaffFieldId field, String value);
}
