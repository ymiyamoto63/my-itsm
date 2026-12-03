package com.example.backend.dataexport.web;

import com.example.backend.dataexport.application.TableWriter;
import com.example.backend.dataexport.application.TenantExport;
import com.example.backend.identity.application.SignedInUser;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TenantExportController {

    private final TenantExport export;

    TenantExportController(TenantExport export) {
        this.export = export;
    }

    @GetMapping("/api/settings/export")
    void export(@AuthenticationPrincipal SignedInUser signedIn, HttpServletResponse response) throws IOException {
        String fileName = export.fileName();
        response.setContentType("application/zip");
        response.setHeader(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(fileName).build().toString());
        try (ZipOutputStream zip = new ZipOutputStream(response.getOutputStream(), StandardCharsets.UTF_8)) {
            export.export(signedIn.user(), new ZipTables(zip));
        }
    }

    private static final class ZipTables implements TableWriter {

        private final ZipOutputStream zip;

        ZipTables(ZipOutputStream zip) {
            this.zip = zip;
        }

        @Override
        public void table(String name) {
            try {
                zip.putNextEntry(new ZipEntry(name + ".jsonl"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public void row(String json) {
            try {
                zip.write(json.getBytes(StandardCharsets.UTF_8));
                zip.write('\n');
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
