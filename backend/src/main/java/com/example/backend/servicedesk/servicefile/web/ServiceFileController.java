package com.example.backend.servicedesk.servicefile.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.servicefile.application.ServiceFileLibrary;
import com.example.backend.servicedesk.servicefile.domain.ServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileContent;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileId;
import com.example.backend.shared.domain.FilePreview;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/services/{key}/files")
class ServiceFileController {

    private static final String FRAMED = "default-src 'none'; frame-ancestors 'self'";
    private static final String FRAMED_SANDBOX = FRAMED + "; sandbox";

    private final ServiceFileLibrary library;

    ServiceFileController(ServiceFileLibrary library) {
        this.library = library;
    }

    @GetMapping
    List<ServiceFileResponse> list(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return library.list(signedIn.user(), new ItServiceKey(key)).stream()
                .map(file -> ServiceFileResponse.of(file, signedIn.user()))
                .toList();
    }

    @PostMapping
    ResponseEntity<ServiceFileResponse> upload(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ServiceFileRequest request) {
        ServiceFile uploaded = library.upload(
                signedIn.user(), new ItServiceKey(key), new AttachmentId(request.attachmentId()), request.toDraft());
        return ResponseEntity.created(URI.create(
                        "/api/services/" + key + "/files/" + uploaded.id().value()))
                .body(ServiceFileResponse.of(uploaded, signedIn.user()));
    }

    @GetMapping("/{id}")
    ResponseEntity<byte[]> download(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        ServiceFileContent content = library.download(signedIn.user(), new ItServiceKey(key), new ServiceFileId(id));
        ServiceFile file = content.file();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(content.content());
    }

    @GetMapping("/{id}/preview")
    ResponseEntity<byte[]> preview(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        ServiceFileContent content = library.preview(signedIn.user(), new ItServiceKey(key), new ServiceFileId(id));
        ServiceFile file = content.file();
        FilePreview preview = file.preview().orElseThrow();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(preview.mediaType(file.contentType(), file.fileName())))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename(file.fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .header("Content-Security-Policy", preview.sandboxed() ? FRAMED_SANDBOX : FRAMED)
                .header("X-Frame-Options", "SAMEORIGIN")
                .body(preview.body(content.content()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        library.delete(signedIn.user(), new ItServiceKey(key), new ServiceFileId(id));
    }
}
