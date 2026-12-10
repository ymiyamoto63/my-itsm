package com.example.backend.platform.department.web;

import com.example.backend.platform.department.application.DepartmentDocuments;
import com.example.backend.platform.department.domain.DepartmentDocument;
import com.example.backend.platform.department.domain.DepartmentDocumentFile;
import com.example.backend.platform.department.domain.DepartmentDocumentId;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DocumentUpload;
import com.example.backend.platform.identity.application.SignedInUser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/departments/{id}/documents")
class DepartmentDocumentController {

    record DocumentResponse(
            UUID id,
            String title,
            String fileName,
            String contentType,
            int size,
            boolean readable,
            @Nullable String uploadedBy,
            Instant uploadedAt) {

        static DocumentResponse of(DepartmentDocument document) {
            var uploader = document.uploader();
            return new DocumentResponse(
                    document.id().value(),
                    document.title(),
                    document.fileName(),
                    document.contentType(),
                    document.size(),
                    document.readable(),
                    uploader == null ? null : uploader.displayName(),
                    document.uploadedAt());
        }
    }

    private final DepartmentDocuments documents;

    DepartmentDocumentController(DepartmentDocuments documents) {
        this.documents = documents;
    }

    @GetMapping
    List<DocumentResponse> list(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return documents.list(signedIn.user(), new DepartmentId(id)).stream()
                .map(DocumentResponse::of)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    DocumentResponse add(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "") String title)
            throws IOException {
        return DocumentResponse.of(documents.add(
                signedIn.user(),
                new DepartmentId(id),
                new DocumentUpload(
                        title,
                        Objects.requireNonNullElse(file.getOriginalFilename(), ""),
                        Objects.requireNonNullElse(file.getContentType(), DocumentUpload.UNKNOWN_TYPE),
                        file.getBytes())));
    }

    @GetMapping("/{documentId}")
    ResponseEntity<byte[]> download(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @PathVariable UUID documentId) {
        DepartmentDocumentFile file =
                documents.download(signedIn.user(), new DepartmentId(id), new DepartmentDocumentId(documentId));
        DepartmentDocument document = file.document();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(document.fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(file.content());
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @PathVariable UUID documentId) {
        documents.delete(signedIn.user(), new DepartmentId(id), new DepartmentDocumentId(documentId));
    }
}
