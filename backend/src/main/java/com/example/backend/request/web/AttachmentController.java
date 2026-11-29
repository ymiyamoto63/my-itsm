package com.example.backend.request.web;

import com.example.backend.identity.application.SignedInUser;
import com.example.backend.request.application.RequestAttachments;
import com.example.backend.request.domain.Attachment;
import com.example.backend.request.domain.AttachmentFile;
import com.example.backend.request.domain.AttachmentId;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
                Objects.requireNonNullElse(file.getOriginalFilename(), ""),
                Objects.requireNonNullElse(file.getContentType(), Attachment.UNKNOWN_TYPE),
                file.getBytes()));
    }

    @GetMapping("/api/attachments/{id}")
    ResponseEntity<byte[]> download(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        AttachmentFile file = attachments.download(signedIn.user(), new AttachmentId(id));
        Attachment attachment = file.attachment();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(attachment.fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(file.content());
    }
}
