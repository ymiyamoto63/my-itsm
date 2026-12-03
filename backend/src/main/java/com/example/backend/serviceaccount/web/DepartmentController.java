package com.example.backend.serviceaccount.web;

import com.example.backend.serviceaccount.application.ServiceAccountAdministration;
import com.example.backend.serviceaccount.domain.PlaceKind;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/departments")
class DepartmentController extends PlaceController {

    DepartmentController(ServiceAccountAdministration administration) {
        super(administration, PlaceKind.DEPARTMENT);
    }
}
