package com.example.backend.platform.department.infrastructure;

import com.example.backend.platform.department.application.DocumentReader;
import com.example.backend.platform.department.domain.DocumentUpload;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class TextDocumentReader implements DocumentReader {

    static final long PDF_MEMORY_LIMIT = 64L * 1024 * 1024;
    private static final Logger LOG = LoggerFactory.getLogger(TextDocumentReader.class);
    private static final Set<String> TEXT_TYPES =
            Set.of("application/json", "application/xml", "application/csv", "application/x-yaml");
    private static final Set<String> TEXT_EXTENSIONS =
            Set.of("txt", "md", "csv", "tsv", "json", "xml", "yaml", "yml", "log");

    @Override
    public String textOf(DocumentUpload upload) {
        String type = upload.contentType();
        String extension = extensionOf(upload.fileName());
        String text;
        if (type.equals("application/pdf") || extension.equals("pdf")) {
            text = pdfText(upload);
        } else if (type.startsWith("text/") || TEXT_TYPES.contains(type) || TEXT_EXTENSIONS.contains(extension)) {
            text = new String(upload.content(), StandardCharsets.UTF_8);
        } else {
            text = "";
        }
        String stripped = text.replace(String.valueOf((char) 0), "").strip();
        return stripped.substring(0, Math.min(stripped.length(), TEXT_LIMIT));
    }

    private static String pdfText(DocumentUpload upload) {
        try (PDDocument pdf = Loader.loadPDF(
                upload.content(),
                "",
                null,
                null,
                MemoryUsageSetting.setupMainMemoryOnly(PDF_MEMORY_LIMIT).streamCache)) {
            return new PDFTextStripper().getText(pdf);
        } catch (IOException unreadable) {
            LOG.info("could not read the text of {}: {}", upload.fileName(), unreadable.getMessage());
            return "";
        }
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
