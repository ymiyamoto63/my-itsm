package com.example.backend.integration.intake.web;

import com.example.backend.integration.intake.domain.InboundMail;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.servicedesk.request.domain.FileUpload;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeUtility;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

final class InboundMailParser {

    private InboundMailParser() {}

    private static final Pattern AUTHENTICATION_RESULT = Pattern.compile("\\s*([^\\s;]+)[^;]*(;.*)", Pattern.DOTALL);
    private static final Pattern DMARC_PASS =
            Pattern.compile("(^|[;\\s])dmarc\\s*=\\s*pass(\\s|;|$)", Pattern.CASE_INSENSITIVE);

    static InboundMail parse(byte[] raw, String trustedAuthservId) {
        try {
            MimeMessage message = new MimeMessage(Session.getInstance(new Properties()), new ByteArrayInputStream(raw));
            InternetAddress sender = internetAddresses(message.getFrom()).stream()
                    .findFirst()
                    .orElseThrow(() -> new InvalidInputException("the mail has no sender"));
            return new InboundMail(
                    messageId(message, raw),
                    EmailAddress.parse(sender.getAddress()).orElseThrow(),
                    Objects.requireNonNullElse(sender.getPersonal(), ""),
                    internetAddresses(message.getAllRecipients()).stream()
                            .map(address ->
                                    EmailAddress.parse(address.getAddress()).orElseThrow())
                            .toList(),
                    Optional.ofNullable(message.getSubject()).orElse(""),
                    plainText(message).orElse(""),
                    isAutomated(message),
                    passedDmarc(message, trustedAuthservId),
                    files(message));
        } catch (MessagingException | IOException e) {
            throw new InvalidInputException("the mail could not be read: " + e.getMessage());
        }
    }

    private static String messageId(MimeMessage message, byte[] raw) throws MessagingException {
        String id = message.getMessageID();
        return id == null || id.isBlank() ? "sha256:" + sha256(raw) : id.strip();
    }

    private static List<InternetAddress> internetAddresses(Address @Nullable [] addresses) {
        if (addresses == null) {
            return List.of();
        }
        return Arrays.stream(addresses)
                .filter(InternetAddress.class::isInstance)
                .map(InternetAddress.class::cast)
                .filter(address -> EmailAddress.parse(address.getAddress()).isPresent())
                .toList();
    }

    private static Optional<String> plainText(Part part) throws MessagingException, IOException {
        if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            return Optional.empty();
        }
        if (part.isMimeType("text/plain")) {
            return Optional.of((String) part.getContent());
        }
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                Optional<String> text = plainText(multipart.getBodyPart(i));
                if (text.isPresent()) {
                    return text;
                }
            }
        }
        return Optional.empty();
    }

    private static List<FileUpload> files(Part part) throws MessagingException, IOException {
        if (part.getContent() instanceof Multipart multipart) {
            List<FileUpload> files = new ArrayList<>();
            for (int i = 0; i < multipart.getCount(); i++) {
                files.addAll(files(multipart.getBodyPart(i)));
            }
            return files;
        }
        String name = part.getFileName();
        if (name == null) {
            return List.of();
        }
        try (InputStream content = part.getInputStream()) {
            return List.of(new FileUpload(MimeUtility.decodeText(name), part.getContentType(), content.readAllBytes()));
        }
    }

    private static boolean passedDmarc(MimeMessage message, String trustedAuthservId) throws MessagingException {
        String[] results = message.getHeader("Authentication-Results");
        if (trustedAuthservId.isBlank() || results == null || results.length == 0) {
            return false;
        }
        Matcher topmost = AUTHENTICATION_RESULT.matcher(MimeUtility.unfold(results[0]));
        return topmost.matches()
                && topmost.group(1).equalsIgnoreCase(trustedAuthservId.strip())
                && DMARC_PASS.matcher(topmost.group(2)).find();
    }

    private static boolean isAutomated(MimeMessage message) throws MessagingException {
        String[] autoSubmitted = message.getHeader("Auto-Submitted");
        return autoSubmitted != null
                && Arrays.stream(autoSubmitted).anyMatch(value -> !value.strip().equalsIgnoreCase("no"));
    }

    private static String sha256(byte[] raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every Java runtime provides SHA-256", e);
        }
    }
}
