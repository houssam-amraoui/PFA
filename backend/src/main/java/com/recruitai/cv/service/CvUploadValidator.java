package com.recruitai.cv.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.config.CvProperties;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class CvUploadValidator {
    public static final String PDF = "application/pdf";
    public static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private final CvProperties properties;

    public CvUploadValidator(CvProperties properties) { this.properties = properties; }

    public ValidatedCvFile validate(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() <= 0)
            throw problem(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Choose a non-empty PDF or DOCX file.");
        if (file.getSize() > properties.getMaxBytes())
            throw problem(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "The CV exceeds the configured upload limit.");

        String original = safeOriginalFilename(file.getOriginalFilename());
        String extension = extension(original);
        String expectedMime = switch (extension) { case "pdf" -> PDF; case "docx" -> DOCX; default -> null; };
        if (expectedMime == null) throw unsupported();
        String reported = file.getContentType();
        if (reported != null && !reported.isBlank() && !expectedMime.equalsIgnoreCase(reported)) throw unsupported();

        byte[] bytes;
        try { bytes = file.getBytes(); }
        catch (IOException exception) {
            throw problem(HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT", "The CV could not be read.");
        }
        if (bytes.length == 0)
            throw problem(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Choose a non-empty PDF or DOCX file.");
        if (bytes.length > properties.getMaxBytes())
            throw problem(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "The CV exceeds the configured upload limit.");
        if (extension.equals("pdf")) validatePdf(bytes); else validateDocx(bytes);
        return new ValidatedCvFile(original, extension, expectedMime, bytes);
    }

    static String safeOriginalFilename(String value) {
        if (value == null || value.isBlank() || value.length() > 255 || value.contains("/") || value.contains("\\")
                || value.contains("\0") || value.equals(".") || value.equals("..") || value.chars().anyMatch(Character::isISOControl))
            throw problem(HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT", "The CV filename is invalid.");
        return value.trim();
    }

    private static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static void validatePdf(byte[] bytes) {
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F' || bytes[4] != '-')
            throw invalid();
    }

    private void validateDocx(byte[] bytes) {
        if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') throw invalid();
        Set<String> required = new HashSet<>(Set.of("[Content_Types].xml", "word/document.xml"));
        long expanded = 0;
        int entries = 0;
        byte[] buffer = new byte[8192];
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > properties.getMaxDocxEntries()) throw invalid();
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("/") || name.contains("../")) throw invalid();
                required.remove(name);
                int read;
                while ((read = zip.read(buffer)) != -1) {
                    expanded += read;
                    if (expanded > properties.getMaxDocxExpandedBytes()) throw invalid();
                }
            }
        } catch (IOException exception) { throw invalid(); }
        if (!required.isEmpty()) throw invalid();
    }

    private static ApiException unsupported() {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "Only PDF and DOCX CV files are accepted.");
    }
    private static ApiException invalid() {
        return problem(HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT", "The file is not a valid PDF or DOCX document.");
    }
    private static ApiException problem(HttpStatus status, String code, String detail) {
        return new ApiException(status, code, detail);
    }

    public record ValidatedCvFile(String originalFilename, String extension,
                                  String mimeType, byte[] content) {}
}
