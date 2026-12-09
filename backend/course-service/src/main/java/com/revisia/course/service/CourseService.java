package com.revisia.course.service;

import com.revisia.course.config.CourseProperties;
import com.revisia.course.dto.CourseMetadataResponse;
import com.revisia.course.dto.CoursePage;
import com.revisia.course.dto.CourseResponse;
import com.revisia.course.dto.CourseTextResponse;
import com.revisia.course.entity.Course;
import com.revisia.course.exception.CourseFileTooLargeException;
import com.revisia.course.exception.CourseNotFoundException;
import com.revisia.course.exception.InvalidCourseFileException;
import com.revisia.course.exception.InvalidCourseRequestException;
import com.revisia.course.repository.CourseRepository;
import com.revisia.course.security.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class CourseService {

    private static final int MAX_TITLE_LENGTH = 200;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final int MAX_FILENAME_LENGTH = 255;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String PDF_CONTENT_TYPE = "application/pdf";

    private final CourseRepository courses;
    private final CourseStorage storage;
    private final PdfTextExtractor extractor;
    private final CourseProperties properties;

    public CourseService(
            CourseRepository courses,
            CourseStorage storage,
            PdfTextExtractor extractor,
            CourseProperties properties
    ) {
        this.courses = courses;
        this.storage = storage;
        this.extractor = extractor;
        this.properties = properties;
    }

    public CourseResponse create(
            AuthenticatedUser owner,
            String title,
            String description,
            MultipartFile file
    ) {
        String normalizedTitle = normalizeTitle(title);
        String normalizedDescription = normalizeDescription(description);
        String originalFilename = normalizeFilename(file == null ? null : file.getOriginalFilename());
        validateContentType(file);
        byte[] content = readContent(file);

        PdfContent pdf = extractor.extract(content);
        UUID id = UUID.randomUUID();
        String storageKey = storage.store(content, id);
        Course course = new Course(
                id,
                owner.id(),
                normalizedTitle,
                normalizedDescription,
                originalFilename,
                PDF_CONTENT_TYPE,
                content.length,
                storageKey,
                pdf.text(),
                pdf.pageCount(),
                Instant.now()
        );
        try {
            return CourseResponse.from(courses.save(course));
        } catch (RuntimeException ex) {
            storage.delete(storageKey);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public CourseResponse get(UUID id) {
        return CourseResponse.from(findById(id));
    }

    @Transactional(readOnly = true)
    public CourseResponse findOrNull(UUID id) {
        return courses.findById(id).map(CourseResponse::from).orElse(null);
    }

    @Transactional(readOnly = true)
    public CoursePage listMine(UUID ownerId, int page, int size) {
        return CoursePage.from(courses.findByOwnerId(ownerId, pageable(page, size)));
    }

    @Transactional(readOnly = true)
    public CoursePage list(String search, int page, int size) {
        Pageable pageable = pageable(page, size);
        String normalizedSearch = search == null ? "" : search.strip();
        Page<Course> result = normalizedSearch.isBlank()
                ? courses.findAll(pageable)
                : courses.findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCase(
                        normalizedSearch,
                        normalizedSearch,
                        pageable
                );
        return CoursePage.from(result);
    }

    @Transactional(readOnly = true)
    public CourseMetadataResponse getMetadata(UUID id) {
        return CourseMetadataResponse.from(findById(id));
    }

    @Transactional(readOnly = true)
    public CourseTextResponse getText(UUID id) {
        return CourseTextResponse.from(findById(id));
    }

    private Course findById(UUID id) {
        return courses.findById(id).orElseThrow(() -> new CourseNotFoundException(id));
    }

    private Pageable pageable(int page, int size) {
        if (page < 0) {
            throw new InvalidCourseRequestException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidCourseRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new InvalidCourseRequestException("Course title is required");
        }
        String normalized = title.strip();
        if (normalized.length() > MAX_TITLE_LENGTH) {
            throw new InvalidCourseRequestException(
                    "Course title must not exceed " + MAX_TITLE_LENGTH + " characters"
            );
        }
        return normalized;
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String normalized = description.strip();
        if (normalized.length() > MAX_DESCRIPTION_LENGTH) {
            throw new InvalidCourseRequestException(
                    "Course description must not exceed " + MAX_DESCRIPTION_LENGTH + " characters"
            );
        }
        return normalized;
    }

    private String normalizeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "course.pdf";
        }
        String normalized = originalFilename.replace('\\', '/');
        int separator = normalized.lastIndexOf('/');
        if (separator >= 0) {
            normalized = normalized.substring(separator + 1);
        }
        normalized = normalized.strip();
        if (normalized.isEmpty()) {
            return "course.pdf";
        }
        if (normalized.length() > MAX_FILENAME_LENGTH) {
            throw new InvalidCourseRequestException(
                    "Original filename must not exceed " + MAX_FILENAME_LENGTH + " characters"
            );
        }
        if (normalized.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidCourseRequestException("Original filename contains invalid characters");
        }
        return normalized;
    }

    private void validateContentType(MultipartFile file) {
        if (file == null) {
            throw new InvalidCourseFileException("A PDF file is required");
        }
        String contentType = file.getContentType();
        if (contentType == null || !PDF_CONTENT_TYPE.equals(contentType.toLowerCase(Locale.ROOT))) {
            throw new InvalidCourseFileException("Only PDF files are accepted");
        }
    }

    private byte[] readContent(MultipartFile file) {
        if (file.getSize() <= 0) {
            throw new InvalidCourseFileException("The PDF file is empty");
        }
        long maxBytes = properties.maxFileSize().toBytes();
        if (file.getSize() > maxBytes) {
            throw new CourseFileTooLargeException(maxBytes);
        }
        try {
            byte[] content = file.getBytes();
            if (content.length > maxBytes) {
                throw new CourseFileTooLargeException(maxBytes);
            }
            return content;
        } catch (IOException ex) {
            throw new InvalidCourseFileException("The PDF file could not be read");
        }
    }
}
