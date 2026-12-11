package com.example.backend.itsm.change.application;

import com.example.backend.itsm.change.domain.ChangeRecord;
import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.itsm.change.domain.ChangeReview;
import com.example.backend.itsm.change.domain.ChangeType;
import com.example.backend.platform.itservice.application.RequestTypes;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ChangeDesk {

    private final RequestChanges changes;
    private final RequestTypes requestTypes;
    private final ChangeRecords records;

    public ChangeDesk(RequestChanges changes, RequestTypes requestTypes, ChangeRecords records) {
        this.changes = changes;
        this.requestTypes = requestTypes;
        this.records = records;
    }

    @Transactional(readOnly = true)
    public Map<RequestId, ChangeResult> resultsOf(List<RequestId> changes) {
        return records.findResults(changes);
    }

    @Transactional(readOnly = true)
    public ChangeRecord recordOf(RequestKey key) {
        ServiceRequest change = change(key);
        ChangeRecord saved = records.find(change.id()).orElse(new ChangeRecord(ChangeType.NORMAL, "", null));
        return isStandard(change) ? new ChangeRecord(ChangeType.STANDARD, saved.rollbackPlan(), saved.review()) : saved;
    }

    @Transactional
    public ChangeRecord record(RequestKey key, ChangeRecord record) {
        ServiceRequest change = change(key);
        changes.requireEditable(change);
        if (isStandard(change) != (record.type() == ChangeType.STANDARD)) {
            throw new InvalidInputException("only a change of a standard change request type is a standard change");
        }
        records.save(change.id(), record);
        return recordOf(key);
    }

    @Transactional
    public ChangeRecord review(RequestKey key, ChangeReview review) {
        ServiceRequest change = change(key);
        changes.requireEditable(change);
        if (change.status().category().isOpen()) {
            throw new ConflictException(key.value() + " is reviewed once it is resolved");
        }
        records.saveReview(change.id(), review);
        return recordOf(key);
    }

    private boolean isStandard(ServiceRequest change) {
        RequestTypeId type = change.requestTypeId();
        return type != null && requestTypes.isStandardChange(type);
    }

    private ServiceRequest change(RequestKey key) {
        ServiceRequest request = changes.get(key);
        if (request.workCategory() != WorkCategory.CHANGE) {
            throw new NotFoundException(key.value() + " is not a change");
        }
        return request;
    }
}
