package com.example.backend.operator.web;

import com.example.backend.operator.application.TenantConsole;
import com.example.backend.operator.application.TenantConsole.FirstAdministrator;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/operator/tenants")
class OperatorTenantController {

    record AdministratorBody(@NotNull String email, @NotNull String displayName) {

        FirstAdministrator toAdministrator() {
            return new FirstAdministrator(email, displayName);
        }
    }

    record TenantBody(
            @NotNull String slug,
            @NotNull String name,
            @NotNull @Valid AdministratorBody administrator) {}

    record StatusBody(@NotNull TenantStatus status) {}

    record DeletionBody(@NotNull String slug) {}

    private final TenantConsole console;

    OperatorTenantController(TenantConsole console) {
        this.console = console;
    }

    @GetMapping
    List<TenantResponse> list() {
        return console.list().stream().map(TenantResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TenantResponse create(@Valid @RequestBody TenantBody body) {
        return TenantResponse.of(
                console.create(body.slug(), body.name(), body.administrator().toAdministrator()));
    }

    @PostMapping("/{id}/administrators")
    @ResponseStatus(HttpStatus.CREATED)
    TenantResponse inviteAdministrator(@PathVariable UUID id, @Valid @RequestBody AdministratorBody body) {
        return TenantResponse.of(console.inviteAdministrator(new TenantId(id), body.toAdministrator()));
    }

    @PutMapping("/{id}/status")
    TenantResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody StatusBody body) {
        return TenantResponse.of(console.changeStatus(new TenantId(id), body.status()));
    }

    @PostMapping("/{id}/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, @Valid @RequestBody DeletionBody body) {
        console.delete(new TenantId(id), body.slug());
    }
}
