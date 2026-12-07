package com.example.backend.platform.branding.web;

import com.example.backend.platform.branding.application.ServiceDeskBranding;
import com.example.backend.platform.branding.domain.BrandColor;
import com.example.backend.platform.branding.domain.Branding;
import com.example.backend.platform.branding.domain.Logo;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class BrandingController {

    record BrandingResponse(
            String name, BrandColor color, @Nullable Instant logoUpdatedAt) {

        static BrandingResponse of(Branding branding) {
            return new BrandingResponse(branding.name().value(), branding.color(), branding.logoUpdatedAt());
        }
    }

    record NameBody(@NotNull String name) {}

    record ColorBody(@NotNull BrandColor color) {}

    private final ServiceDeskBranding branding;

    BrandingController(ServiceDeskBranding branding) {
        this.branding = branding;
    }

    @GetMapping("/api/branding")
    BrandingResponse current() {
        return BrandingResponse.of(branding.current());
    }

    @GetMapping("/api/branding/logo")
    ResponseEntity<byte[]> logo() {
        Logo logo = branding.logo();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(logo.format().mediaType()))
                .cacheControl(CacheControl.noCache())
                .body(logo.image());
    }

    @PutMapping("/api/settings/branding")
    BrandingResponse rename(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody NameBody body) {
        return BrandingResponse.of(branding.rename(body.name(), signedIn.user()));
    }

    @PutMapping("/api/settings/branding/color")
    BrandingResponse recolor(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ColorBody body) {
        return BrandingResponse.of(branding.recolor(body.color(), signedIn.user()));
    }

    @PutMapping("/api/settings/branding/logo")
    BrandingResponse setLogo(@AuthenticationPrincipal SignedInUser signedIn, InputStream image) throws IOException {
        return BrandingResponse.of(branding.setLogo(Logo.of(image.readNBytes(Logo.MAX_BYTES + 1)), signedIn.user()));
    }

    @DeleteMapping("/api/settings/branding/logo")
    BrandingResponse removeLogo(@AuthenticationPrincipal SignedInUser signedIn) {
        return BrandingResponse.of(branding.removeLogo(signedIn.user()));
    }
}
