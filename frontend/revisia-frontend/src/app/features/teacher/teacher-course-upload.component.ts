import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { CourseApiService } from '../../core/api/course-api.service';
import { Course, PageResponse } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { formatFileSize } from '../../shared/format';
import { SortState, nextSort, sortedBy } from '../../shared/table-sort';

type CourseSortKey = 'title' | 'pageCount' | 'createdAt';

const MAX_PDF_BYTES = 10 * 1024 * 1024;

@Component({
  selector: 'app-teacher-course-upload',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatTableModule,
    RouterLink,
  ],
  templateUrl: './teacher-course-upload.component.html',
  styleUrl: './teacher-course-upload.component.scss',
})
export class TeacherCourseUploadComponent {
  private readonly fb = inject(FormBuilder);
  private readonly courseApi = inject(CourseApiService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly uploading = signal(false);
  readonly error = signal<string | null>(null);
  readonly courses = signal<PageResponse<Course> | null>(null);
  readonly selectedFile = signal<File | null>(null);
  readonly pageIndex = signal(0);
  readonly pageSize = signal(12);

  readonly formatFileSize = formatFileSize;
  readonly displayedColumns = ['title', 'pages', 'size', 'createdAt', 'action'];
  readonly sort = signal<SortState<CourseSortKey>>({ key: 'createdAt', direction: 'desc' });
  readonly sortedCourses = computed(() =>
    sortedBy(this.courses()?.content ?? [], this.sort(), (course, key) => course[key]),
  );

  readonly form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    description: ['', [Validators.maxLength(2000)]],
  });

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.courseApi
      .myCourses(this.pageIndex(), this.pageSize())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.courses.set(page);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger vos cours.'));
        },
      });
  }

  pageChanged(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load();
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    this.setFile(file);
    input.value = '';
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.setFile(event.dataTransfer?.files?.[0] ?? null);
  }

  clearFile(): void {
    this.selectedFile.set(null);
  }

  submit(): void {
    this.error.set(null);
    if (this.form.invalid || !this.selectedFile()) {
      this.form.markAllAsTouched();
      if (!this.selectedFile()) {
        this.error.set('Choisissez un fichier PDF à importer.');
      }
      return;
    }
    const { title, description } = this.form.getRawValue();
    const formData = new FormData();
    formData.append('title', title.trim());
    if (description.trim()) {
      formData.append('description', description.trim());
    }
    formData.append('file', this.selectedFile()!);

    this.uploading.set(true);
    this.courseApi
      .uploadCourse(formData)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (course) => {
          this.uploading.set(false);
          this.notifications.success('Cours importé. Vous pouvez générer un quiz depuis sa page.');
          void this.router.navigate(['/teacher/courses', course.id]);
        },
        error: (error) => {
          this.uploading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'L’import du PDF a échoué.'));
        },
      });
  }

  toggleSort(key: CourseSortKey): void {
    this.sort.update((current) => nextSort(current, key));
  }

  sortIcon(key: CourseSortKey): string {
    if (this.sort().key !== key) return 'unfold_more';
    return this.sort().direction === 'asc' ? 'arrow_upward' : 'arrow_downward';
  }

  private setFile(file: File | null): void {
    if (!file) {
      return;
    }
    const isPdf = file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf');
    if (!isPdf) {
      this.error.set('Seuls les fichiers PDF sont acceptés.');
      return;
    }
    if (file.size > MAX_PDF_BYTES) {
      this.error.set('Le PDF dépasse la taille maximale de 10 Mo.');
      return;
    }
    this.error.set(null);
    this.selectedFile.set(file);
    if (!this.form.controls.title.value.trim()) {
      this.form.controls.title.setValue(file.name.replace(/\.pdf$/i, '').replace(/[_-]+/g, ' ').trim());
    }
  }
}
