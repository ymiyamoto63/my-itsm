package com.example.backend.serviceaccount.web;

import com.example.backend.serviceaccount.application.ServiceAccountAdministration;
import com.example.backend.serviceaccount.domain.PlaceKind;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sites")
class SiteController extends PlaceController {

    SiteController(ServiceAccountAdministration administration) {
        super(administration, PlaceKind.SITE);
    }
}
