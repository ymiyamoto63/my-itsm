package com.example.backend.servicedesk.stafffield.application;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.stafffield.domain.StaffAnswer;
import com.example.backend.servicedesk.stafffield.domain.StaffField;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldDraft;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldId;
import java.util.List;

public interface StaffFields {

    List<StaffField> findBySupportDesk(SupportDeskId supportDesk);

    void replace(SupportDeskId supportDesk, List<StaffFieldDraft> fields);

    List<StaffAnswer> answers(SupportDeskId supportDesk, RequestId request);

    void answer(RequestId request, StaffFieldId field, String value);
}
