package com.revisia.course.service;

import com.revisia.course.config.CourseProperties;
import com.revisia.course.dto.CourseResponse;
import com.revisia.course.dto.CourseTextResponse;
import com.revisia.course.entity.Course;
import com.revisia.course.exception.CourseFileTooLargeException;
import com.revisia.course.exception.InvalidCourseFileException;
import com.revisia.course.exception.InvalidCourseRequestException;
import com.revisia.course.repository.CourseRepository;
import com.revisia.course.security.AuthenticatedUser;
import com.revisia.course.security.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courses;

    @Mock
    private CourseStorage storage;

    @Mock
    private PdfTextExtractor extractor;

    private CourseService courseService;

    private AuthenticatedUser teacher;

    @BeforeEach
    void setUp() {
        CourseProperties properties = new CourseProperties(
                "target/test-courses",
                DataSize.ofMegabytes(10),
                100,
                200000
        );
        courseService = new CourseService(courses, storage, extractor, properties);
        teacher = new AuthenticatedUser(
                UUID.randomUUID(),
                "teacher1@revisia.local",
                "Claire Martin",
                UserRole.TEACHER
        );
    }

    @Test
    void createsCourseWithNormalizedMetadataAndExtractedText() {
        byte[] pdfBytes = "%PDF-1.7 seed".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "..\\secrets\\reseau.pdf",
                "application/pdf",
                pdfBytes
        );
        when(extractor.extract(any(byte[].class))).thenReturn(new PdfContent("Texte du cours", 3));
        when(storage.store(any(byte[].class), any(UUID.class))).thenReturn("stored.pdf");
        when(courses.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CourseResponse response = courseService.create(teacher, "  Réseaux  ", "  Une description  ", file);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courses).save(captor.capture());
        Course saved = captor.getValue();

        assertThat(saved.getOwnerId()).isEqualTo(teacher.id());
        assertThat(saved.getTitle()).isEqualTo("Réseaux");
        assertThat(saved.getDescription()).isEqualTo("Une description");
        assertThat(saved.getOriginalFilename()).isEqualTo("reseau.pdf");
        assertThat(saved.getContentType()).isEqualTo("application/pdf");
        assertThat(saved.getStorageKey()).isEqualTo("stored.pdf");
        assertThat(saved.getExtractedText()).isEqualTo("Texte du cours");
        assertThat(saved.getPageCount()).isEqualTo(3);
        assertThat(saved.getFileSize()).isEqualTo(pdfBytes.length);
        assertThat(response.id()).isEqualTo(saved.getId().toString());
        assertThat(response.ownerId()).isEqualTo(teacher.id().toString());
    }

    @Test
    void createsCourseWithoutDescription() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "cours.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.UTF_8)
        );
        when(extractor.extract(any(byte[].class))).thenReturn(new PdfContent("Texte", 1));
        when(storage.store(any(byte[].class), any(UUID.class))).thenReturn("stored.pdf");
        when(courses.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CourseResponse response = courseService.create(teacher, "Cours", "   ", file);

        assertThat(response.description()).isNull();
    }

    @Test
    void rejectsNonPdfContentType() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "cours.txt",
                "text/plain",
                "hello".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> courseService.create(teacher, "Cours", null, file))
                .isInstanceOf(InvalidCourseFileException.class)
                .hasMessageContaining("Only PDF");
        verifyNoInteractions(extractor, storage);
    }

    @Test
    void rejectsEmptyTitle() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "cours.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> courseService.create(teacher, "  ", null, file))
                .isInstanceOf(InvalidCourseRequestException.class)
                .hasMessageContaining("title is required");
        verifyNoInteractions(extractor, storage);
    }

    @Test
    void rejectsOversizedFile() {
        CourseProperties smallLimit = new CourseProperties(
                "target/test-courses",
                DataSize.ofBytes(5),
                100,
                200000
        );
        CourseService limitedService = new CourseService(courses, storage, extractor, smallLimit);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "cours.pdf",
                "application/pdf",
                "123456".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> limitedService.create(teacher, "Cours", null, file))
                .isInstanceOf(CourseFileTooLargeException.class);
        verifyNoInteractions(extractor, storage);
    }

    @Test
    void deletesStoredFileWhenPersistenceFails() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "cours.pdf",
                "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.UTF_8)
        );
        when(extractor.extract(any(byte[].class))).thenReturn(new PdfContent("Texte", 1));
        when(storage.store(any(byte[].class), any(UUID.class))).thenReturn("stored.pdf");
        when(courses.save(any(Course.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> courseService.create(teacher, "Cours", null, file))
                .isInstanceOf(DataIntegrityViolationException.class);
        verify(storage).delete("stored.pdf");
    }

    @Test
    void returnsInternalText() {
        Course course = new Course(
                UUID.randomUUID(),
                teacher.id(),
                "Cours",
                "Description",
                "cours.pdf",
                "application/pdf",
                100,
                "stored.pdf",
                "Le texte extrait",
                2,
                Instant.now()
        );
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));

        CourseTextResponse response = courseService.getText(course.getId());

        assertThat(response.courseId()).isEqualTo(course.getId());
        assertThat(response.text()).isEqualTo("Le texte extrait");
        assertThat(response.pageCount()).isEqualTo(2);
    }
}
