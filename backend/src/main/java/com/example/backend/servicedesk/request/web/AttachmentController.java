package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.application.RequestAttachments;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentFile;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.FileUpload;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
class AttachmentController {

    private final RequestAttachments attachments;

    AttachmentController(RequestAttachments attachments) {
        this.attachments = attachments;
    }

    @PostMapping("/api/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    AttachmentResponse upload(@AuthenticationPrincipal SignedInUser signedIn, @RequestParam MultipartFile file)
            throws IOException {
        return AttachmentResponse.of(attachments.upload(
                signedIn.user(),
                new FileUpload(
                        Objects.requireNonNullElse(file.getOriginalFilename(), ""),
                        Objects.requireNonNullElse(file.getContentType(), Attachment.UNKNOWN_TYPE),
                        file.getBytes())));
    }

    @GetMapping("/api/requests/{key}/attachments")
    List<AttachmentResponse> ofRequest(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return attachments.ofRequest(signedIn.user(), RequestKey.parse(key)).stream()
                .map(AttachmentResponse::of)
                .toList();
    }

    @GetMapping("/api/attachments/{id}")
    ResponseEntity<byte[]> download(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return serve(attachments.download(signedIn.user(), new AttachmentId(id)), ContentDisposition.attachment());
    }

    @GetMapping("/api/attachments/{id}/preview")
    ResponseEntity<byte[]> preview(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return serve(attachments.preview(signedIn.user(), new AttachmentId(id)), ContentDisposition.inline());
    }

    private static ResponseEntity<byte[]> serve(AttachmentFile file, ContentDisposition.Builder disposition) {
        Attachment attachment = file.attachment();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        disposition
                                .filename(attachment.fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(file.content());
    }
}
