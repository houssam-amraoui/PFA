package com.recruitai.cv.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.config.CvProperties;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CvUploadValidatorTest {
    private final CvProperties properties = new CvProperties();
    private final CvUploadValidator validator = new CvUploadValidator(properties);

    @Test
    void acceptsPdfAndDocxWithMatchingSignatures() throws IOException {
        var pdf = validator.validate(new MockMultipartFile("file", "resume.pdf", "application/pdf",
                "%PDF-1.7\nbody".getBytes()));
        var docx = validator.validate(new MockMultipartFile("file", "resume.docx", CvUploadValidator.DOCX,
                docx()));

        assertThat(pdf.mimeType()).isEqualTo(CvUploadValidator.PDF);
        assertThat(docx.mimeType()).isEqualTo(CvUploadValidator.DOCX);
    }

    @Test
    void rejectsEmptyOversizedSpoofedExecutableAndTraversalNames() {
        assertCode(new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]), "EMPTY_FILE");
        properties.setMaxBytes(4);
        assertCode(new MockMultipartFile("file", "large.pdf", "application/pdf", "%PDF-big".getBytes()),
                "FILE_TOO_LARGE");
        properties.setMaxBytes(10L * 1024 * 1024);
        assertCode(new MockMultipartFile("file", "fake.pdf", "application/pdf", "not-pdf".getBytes()),
                "INVALID_DOCUMENT");
        assertCode(new MockMultipartFile("file", "malware.pdf", "application/pdf", "MZ-binary".getBytes()),
                "INVALID_DOCUMENT");
        assertCode(new MockMultipartFile("file", "../resume.pdf", "application/pdf", "%PDF-1".getBytes()),
                "INVALID_DOCUMENT");
        assertCode(new MockMultipartFile("file", "resume.pdf", "application/octet-stream", "%PDF-1".getBytes()),
                "UNSUPPORTED_MEDIA_TYPE");
    }

    private void assertCode(MockMultipartFile file, String code) {
        assertThatThrownBy(() -> validator.validate(file)).isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code()).isEqualTo(code));
    }

    private static byte[] docx() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml")); zip.write("<Types/>".getBytes()); zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/document.xml")); zip.write("<document/>".getBytes()); zip.closeEntry();
        }
        return bytes.toByteArray();
    }
}
