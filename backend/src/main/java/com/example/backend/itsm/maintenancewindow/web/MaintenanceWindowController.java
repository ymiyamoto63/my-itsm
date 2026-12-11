package com.example.backend.itsm.maintenancewindow.web;

import com.example.backend.itsm.maintenancewindow.application.MaintenanceWindowDesk;
import com.example.backend.itsm.maintenancewindow.domain.AffectedCompany;
import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindow;
import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindows;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MaintenanceWindowController {

    record WindowBody(
            @NotNull DayOfWeek day,
            @NotNull LocalTime start,
            @NotNull LocalTime end) {

        static WindowBody of(MaintenanceWindow window) {
            return new WindowBody(window.day(), window.start(), window.end());
        }

        MaintenanceWindow window() {
            return new MaintenanceWindow(day, start, end);
        }
    }

    record WindowsBody(@NotNull List<@NotNull @Valid WindowBody> windows) {

        static WindowsBody of(MaintenanceWindows windows) {
            return new WindowsBody(
                    windows.windows().stream().map(WindowBody::of).toList());
        }
    }

    record AffectedCompanyResponse(
            UUID id,
            String name,
            List<WindowBody> windows,
            @Nullable Boolean fits) {

        static AffectedCompanyResponse of(AffectedCompany company) {
            return new AffectedCompanyResponse(
                    company.id().value(),
                    company.name(),
                    WindowsBody.of(company.windows()).windows(),
                    company.fits());
        }
    }

    private final MaintenanceWindowDesk desk;

    MaintenanceWindowController(MaintenanceWindowDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/customer-companies/{id}/maintenance-windows")
    WindowsBody of(@PathVariable UUID id) {
        return WindowsBody.of(desk.of(new CustomerCompanyId(id)));
    }

    @PutMapping("/api/customer-companies/{id}/maintenance-windows")
    WindowsBody replace(
            @PathVariable UUID id,
            @Valid @RequestBody WindowsBody body,
            @AuthenticationPrincipal SignedInUser signedIn) {
        return WindowsBody.of(desk.replace(
                new CustomerCompanyId(id),
                new MaintenanceWindows(
                        body.windows().stream().map(WindowBody::window).toList()),
                signedIn.user()));
    }

    @GetMapping("/api/requests/{key}/maintenance-windows")
    List<AffectedCompanyResponse> affectedBy(@PathVariable String key, @AuthenticationPrincipal SignedInUser signedIn) {
        return desk.affectedBy(RequestKey.parse(key), signedIn.user()).stream()
                .map(AffectedCompanyResponse::of)
                .toList();
    }
}
