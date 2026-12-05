package com.example.backend.servicedesk.task.application;

import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.servicedesk.task.domain.TaskTemplate;
import java.util.List;

public interface TaskTemplates {

    List<TaskTemplate> findFor(RequestTypeId type);

    void replace(RequestTypeId type, List<TaskTemplate> templates);
}
