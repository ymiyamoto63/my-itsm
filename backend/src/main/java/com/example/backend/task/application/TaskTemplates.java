package com.example.backend.task.application;

import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.task.domain.TaskTemplate;
import java.util.List;

public interface TaskTemplates {

    List<TaskTemplate> findFor(RequestTypeId type);

    void replace(RequestTypeId type, List<TaskTemplate> templates);
}
