package com.revisia.course.service;

import com.revisia.course.config.CourseProperties;
import com.revisia.course.exception.InvalidCourseFileException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class PdfTextExtractor {

    private static final byte[] PDF_SIGNATURE = {0x25, 0x50, 0x44, 0x46, 0x2D};

    private final CourseProperties properties;

    public PdfTextExtractor(CourseProperties properties) {
        this.properties = properties;
    }

    public PdfContent extract(byte[] content) {
        validateSignature(content);
        try (PDDocument document = Loader.loadPDF(content)) {
            int pageCount = document.getNumberOfPages();
            if (pageCount == 0) {
                throw new InvalidCourseFileException("The PDF file has no pages");
            }
            if (pageCount > properties.maxPages()) {
                throw new InvalidCourseFileException(
                        "The PDF file must have at most " + properties.maxPages() + " pages"
                );
            }
            String text = new PDFTextStripper()
                    .getText(document)
                    .replace("\u0000", "")
                    .strip();
            if (text.isBlank()) {
                throw new InvalidCourseFileException("The PDF file contains no extractable text");
            }
            if (text.length() > properties.maxExtractedCharacters()) {
                throw new InvalidCourseFileException(
                        "The PDF text must not exceed " + properties.maxExtractedCharacters() + " characters"
                );
            }
            return new PdfContent(text, pageCount);
        } catch (InvalidPasswordException ex) {
            throw new InvalidCourseFileException("The PDF file is password-protected");
        } catch (IOException | IllegalArgumentException ex) {
            throw new InvalidCourseFileException("The PDF file could not be read");
        }
    }

    private void validateSignature(byte[] content) {
        if (content == null || content.length < PDF_SIGNATURE.length) {
            throw new InvalidCourseFileException("The uploaded file is not a valid PDF");
        }
        for (int i = 0; i < PDF_SIGNATURE.length; i++) {
            if (content[i] != PDF_SIGNATURE[i]) {
                throw new InvalidCourseFileException("The uploaded file is not a valid PDF");
            }
        }
    }
}
