package com.recruitai.cv.service;

import com.recruitai.cv.config.CvProperties;
import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CvTextExtractionServiceTest {
    private final ExtractedTextPolicy policy = new ExtractedTextPolicy(new CvProperties());
    private final CvTextExtractionService service = new CvTextExtractionService(
            java.util.List.of(new PdfCvTextExtractor(policy), new DocxCvTextExtractor(policy)));

    @Test
    void extractsPdfText() throws Exception {
        assertThat(service.extract(CvUploadValidator.PDF, pdf("Java Spring developer")))
                .contains("Java Spring developer");
    }

    @Test
    void extractsDocxText() throws Exception {
        assertThat(service.extract(CvUploadValidator.DOCX, docx("PostgreSQL engineer")))
                .contains("PostgreSQL engineer");
    }

    @Test
    void returnsSafeCodesForUnreadableAndEmptyDocuments() {
        assertThatThrownBy(() -> service.extract(CvUploadValidator.PDF, "not-pdf".getBytes()))
                .isInstanceOfSatisfying(CvTextExtractionException.class,
                        exception -> assertThat(exception.code()).isEqualTo("TEXT_EXTRACTION_FAILED"))
                .hasMessageNotContaining("not-pdf");
        assertThatThrownBy(() -> service.extract(CvUploadValidator.PDF, new byte[0]))
                .isInstanceOfSatisfying(CvTextExtractionException.class,
                        exception -> assertThat(exception.code()).isEqualTo("NO_EXTRACTABLE_TEXT"));
    }

    private static byte[] pdf(String text) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(72, 700);
                content.showText(text);
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private static byte[] docx(String text) throws Exception {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText(text);
            document.write(output);
            return output.toByteArray();
        }
    }
}
