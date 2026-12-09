package com.revisia.course.seed;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class SeedPdfFactory {

    private static final float MARGIN = 50;
    private static final float PAGE_HEIGHT = 842;
    private static final float LEADING = 16;
    private static final int MAX_LINE_LENGTH = 88;
    private static final int LINES_PER_PAGE = 44;

    public byte[] create(String title, String body) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            List<String> lines = new ArrayList<>();
            lines.addAll(wrap(title));
            lines.add("");
            for (String paragraph : body.strip().split("\\n\\s*\\n")) {
                lines.addAll(wrap(paragraph));
                lines.add("");
            }

            int index = 0;
            while (index < lines.size()) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(font, 11);
                    stream.setLeading(LEADING);
                    stream.newLineAtOffset(MARGIN, PAGE_HEIGHT - MARGIN);
                    int lineCount = 0;
                    while (index < lines.size() && lineCount < LINES_PER_PAGE) {
                        String line = lines.get(index++);
                        stream.showText(line.isEmpty() ? " " : line);
                        stream.newLine();
                        lineCount++;
                    }
                    stream.endText();
                }
            }

            document.save(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate seed PDF", ex);
        }
    }

    private List<String> wrap(String text) {
        String normalized = text == null ? "" : text.strip().replaceAll("\\s+", " ");
        if (normalized.isEmpty()) {
            return List.of("");
        }
        List<String> lines = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + MAX_LINE_LENGTH, normalized.length());
            if (end < normalized.length()) {
                int space = normalized.lastIndexOf(' ', end);
                if (space > start) {
                    end = space;
                }
            }
            lines.add(normalized.substring(start, end).strip());
            start = end;
            while (start < normalized.length() && normalized.charAt(start) == ' ') {
                start++;
            }
        }
        return lines;
    }
}
