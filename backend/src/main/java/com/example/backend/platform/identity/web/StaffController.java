package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.StaffDirectory;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StaffController {

    private final StaffDirectory directory;

    StaffController(StaffDirectory directory) {
        this.directory = directory;
    }

    @GetMapping("/api/staff")
    List<UserResponse> staff() {
        return directory.listStaff().stream().map(UserResponse::of).toList();
    }
}
