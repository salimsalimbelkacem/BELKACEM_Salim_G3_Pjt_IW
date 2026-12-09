package com.revisia.course.service;

import com.revisia.course.config.CourseProperties;
import com.revisia.course.exception.InvalidCourseFileException;
import com.revisia.course.seed.SeedPdfFactory;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfTextExtractorTest {

    @Test
    void extractsTextAndPageCount() {
        PdfTextExtractor extractor = extractor(DataSize.ofMegabytes(10), 100, 200000);
        byte[] pdf = new SeedPdfFactory().create(
                "Réseaux informatiques",
                "Le modèle OSI découpe la communication en sept couches. TCP assure une transmission fiable."
        );

        PdfContent content = extractor.extract(pdf);

        assertThat(content.pageCount()).isEqualTo(1);
        assertThat(content.text()).contains("Réseaux informatiques");
        assertThat(content.text().replaceAll("\\s+", " ")).contains("transmission fiable");
    }

    @Test
    void rejectsNonPdfContent() {
        PdfTextExtractor extractor = extractor(DataSize.ofMegabytes(10), 100, 200000);

        assertThatThrownBy(() -> extractor.extract("not a pdf".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(InvalidCourseFileException.class)
                .hasMessageContaining("valid PDF");
    }

    @Test
    void rejectsPdfWithoutText() throws IOException {
        PdfTextExtractor extractor = extractor(DataSize.ofMegabytes(10), 100, 200000);
        byte[] pdf = pdfWithPages(List.of("", ""));

        assertThatThrownBy(() -> extractor.extract(pdf))
                .isInstanceOf(InvalidCourseFileException.class)
                .hasMessageContaining("no extractable text");
    }

    @Test
    void rejectsPdfWithTooManyPages() throws IOException {
        PdfTextExtractor extractor = extractor(DataSize.ofMegabytes(10), 1, 200000);
        byte[] pdf = pdfWithPages(List.of("Première page", "Deuxième page"));

        assertThatThrownBy(() -> extractor.extract(pdf))
                .isInstanceOf(InvalidCourseFileException.class)
                .hasMessageContaining("at most 1 pages");
    }

    @Test
    void rejectsPdfWithTooMuchText() {
        PdfTextExtractor extractor = extractor(DataSize.ofMegabytes(10), 100, 10);
        byte[] pdf = new SeedPdfFactory().create("Cours", "Ce texte est beaucoup trop long pour la limite.");

        assertThatThrownBy(() -> extractor.extract(pdf))
                .isInstanceOf(InvalidCourseFileException.class)
                .hasMessageContaining("must not exceed 10 characters");
    }

    private PdfTextExtractor extractor(DataSize maxSize, int maxPages, int maxCharacters) {
        CourseProperties properties = new CourseProperties(
                "target/test-courses",
                maxSize,
                maxPages,
                maxCharacters
        );
        return new PdfTextExtractor(properties);
    }

    private byte[] pdfWithPages(List<String> texts) throws IOException {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (String text : texts) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(font, 12);
                    stream.newLineAtOffset(50, 700);
                    if (!text.isEmpty()) {
                        stream.showText(text);
                    }
                    stream.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
