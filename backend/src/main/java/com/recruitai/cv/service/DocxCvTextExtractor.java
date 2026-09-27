package com.recruitai.cv.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

@Component
class DocxCvTextExtractor implements CvTextExtractor {
    private final ExtractedTextPolicy textPolicy;

    DocxCvTextExtractor(ExtractedTextPolicy textPolicy) { this.textPolicy = textPolicy; }

    @Override
    public boolean supports(String mimeType) { return CvUploadValidator.DOCX.equals(mimeType); }

    @Override
    public String extract(byte[] content) {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(content));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return textPolicy.validate(extractor.getText());
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof CvTextExtractionException extractionException) throw extractionException;
            throw failed(exception);
        }
    }

    private static CvTextExtractionException failed(Exception cause) {
        CvTextExtractionException exception = new CvTextExtractionException("TEXT_EXTRACTION_FAILED",
                "The DOCX text could not be extracted.");
        exception.initCause(cause);
        return exception;
    }
}
