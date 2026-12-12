package com.example.backend.integration.digest.web;

import com.example.backend.integration.digest.application.DigestDesk;
import com.example.backend.integration.digest.domain.DigestSetting;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DigestController {

    record SettingBody(@NotNull LocalTime sendAt, boolean assigned, boolean teamUnassigned, boolean sla) {

        DigestSetting toSetting() {
            return new DigestSetting(sendAt, assigned, teamUnassigned, sla);
        }
    }

    record SettingResponse(LocalTime sendAt, boolean assigned, boolean teamUnassigned, boolean sla) {

        static SettingResponse of(DigestSetting setting) {
            return new SettingResponse(setting.sendAt(), setting.assigned(), setting.teamUnassigned(), setting.sla());
        }
    }

    record DigestResponse(@Nullable SettingResponse setting) {}

    private final DigestDesk desk;

    DigestController(DigestDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/me/digest")
    DigestResponse setting(@AuthenticationPrincipal SignedInUser signedIn) {
        return new DigestResponse(
                desk.setting(signedIn.user()).map(SettingResponse::of).orElse(null));
    }

    @PutMapping("/api/me/digest")
    SettingResponse save(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody SettingBody body) {
        return SettingResponse.of(desk.save(signedIn.user(), body.toSetting()));
    }

    @DeleteMapping("/api/me/digest")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void stop(@AuthenticationPrincipal SignedInUser signedIn) {
        desk.stop(signedIn.user());
    }
}
