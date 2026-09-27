package com.recruitai.cv.service;

import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

@Component
class PdfCvTextExtractor implements CvTextExtractor {
    private final ExtractedTextPolicy textPolicy;

    PdfCvTextExtractor(ExtractedTextPolicy textPolicy) { this.textPolicy = textPolicy; }

    @Override
    public boolean supports(String mimeType) { return CvUploadValidator.PDF.equals(mimeType); }

    @Override
    public String extract(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return textPolicy.validate(stripper.getText(document));
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof CvTextExtractionException extractionException) throw extractionException;
            throw failed(exception);
        }
    }

    private static CvTextExtractionException failed(Exception cause) {
        CvTextExtractionException exception = new CvTextExtractionException("TEXT_EXTRACTION_FAILED",
                "The PDF text could not be extracted.");
        exception.initCause(cause);
        return exception;
    }
}
