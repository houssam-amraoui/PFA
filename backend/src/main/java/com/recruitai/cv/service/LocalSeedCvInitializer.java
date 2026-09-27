package com.recruitai.cv.service;

import com.recruitai.cv.config.CvProperties;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("local-seed")
final class LocalSeedCvInitializer implements ApplicationRunner {
    static final UUID DOCUMENT_ID = UUID.fromString("80000000-0000-0000-0000-000000000001");
    static final String STORAGE_KEY = "seed-candidate-cv.pdf";

    private final Path storageRoot;
    private final JdbcTemplate jdbc;

    LocalSeedCvInitializer(CvProperties properties, JdbcTemplate jdbc) {
        this.storageRoot = properties.getStorageRoot().toAbsolutePath().normalize();
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments arguments) throws Exception {
        Files.createDirectories(storageRoot);
        Path realRoot = storageRoot.toRealPath(LinkOption.NOFOLLOW_LINKS);
        if (Files.isSymbolicLink(storageRoot)) {
            throw new IllegalStateException("Local seed CV storage root cannot be a symbolic link");
        }
        Path target = realRoot.resolve(STORAGE_KEY).normalize();
        if (!target.getParent().equals(realRoot)) {
            throw new IllegalStateException("Local seed CV path escaped its storage root");
        }
        if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            Files.write(target, pdf(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        }
        long size = Files.size(target);
        int updated = jdbc.update("update cv_documents set size_bytes = ? where id = ?", size, DOCUMENT_ID);
        if (updated != 1) {
            throw new IllegalStateException("Local seed CV metadata is missing");
        }
    }

    private static byte[] pdf() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(72, 720);
                content.showText("Synthetic RecruitAI local seed CV - no real personal data.");
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
