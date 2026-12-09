import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSliderModule } from '@angular/material/slider';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription, interval, switchMap } from 'rxjs';
import { CourseApiService } from '../../core/api/course-api.service';
import { QuizApiService } from '../../core/api/quiz-api.service';
import { Course, Difficulty, GenerateQuizResponse, GenerationJob, QuizSummary, difficultyLabel, statusLabel } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { formatFileSize } from '../../shared/format';
import { JobStatusComponent } from '../../shared/job-status.component';
import { AiSettingsService } from '../../core/api/ai-settings.service';
import { providerModeLabel } from '../../core/api/api.models';

@Component({
  selector: 'app-teacher-course-detail',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatSliderModule,
    RouterLink,
    JobStatusComponent,
  ],
  templateUrl: './teacher-course-detail.component.html',
  styleUrl: './teacher-course-detail.component.scss',
})
export class TeacherCourseDetailComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder);
  private readonly courseApi = inject(CourseApiService);
  private readonly quizApi = inject(QuizApiService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly aiSettings = inject(AiSettingsService);

  readonly loading = signal(true);
  readonly generating = signal(false);
  readonly error = signal<string | null>(null);
  readonly course = signal<Course | null>(null);
  readonly quizzes = signal<QuizSummary[]>([]);
  readonly currentJob = signal<GenerationJob | null>(null);
  readonly lastGeneration = signal<GenerateQuizResponse | null>(null);
  readonly jobError = signal<string | null>(null);
  readonly engineLabel = signal<string | null>(null);

  readonly difficultyLabel = difficultyLabel;
  readonly statusLabel = statusLabel;
  readonly formatFileSize = formatFileSize;

  readonly form = this.fb.nonNullable.group({
    difficulty: this.fb.nonNullable.control<Difficulty>('MEDIUM'),
    questionCount: this.fb.nonNullable.control(5, [Validators.required, Validators.min(5), Validators.max(20)]),
  });

  readonly selectedDifficulty = computed(() => this.form.controls.difficulty.value);
  readonly selectedCount = computed(() => this.form.controls.questionCount.value);

  private courseId = '';
  private jobSubscription: Subscription | null = null;

  constructor() {
    this.destroyRef.onDestroy(() => this.stopPolling());
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const id = params.get('courseId');
      if (id) {
        this.courseId = id;
        this.load();
        this.loadEngineLabel();
      }
    });
  }

  load(): void {
    if (!this.courseId) return;
    this.loading.set(true);
    this.error.set(null);
    this.courseApi
      .getCourse(this.courseId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (course) => {
          this.course.set(course);
          this.loading.set(false);
          this.loadQuizzes();
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger ce cours.'));
        },
      });
  }

  loadEngineLabel(): void {
    this.aiSettings
      .getSettings()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (settings) =>
          this.engineLabel.set(`${providerModeLabel(settings.mode)} — ${settings.model}`),
        error: () => undefined,
      });
  }

  loadQuizzes(): void {
    this.quizApi
      .myQuizzes(0, 50)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => this.quizzes.set(page.content.filter((quiz) => quiz.courseId === this.courseId)),
        error: () => undefined,
      });
  }

  generate(): void {
    this.jobError.set(null);
    this.lastGeneration.set(null);
    this.currentJob.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.generating.set(true);
    const request = this.form.getRawValue();
    this.quizApi
      .generateQuiz(this.courseId, request)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.lastGeneration.set(response);
          this.generating.set(false);
          if (response.status === 'COMPLETED') {
            this.notifications.success('Brouillon généré. Relisez-le avant publication.');
            this.loadQuizzes();
          } else if (response.status === 'PENDING') {
            this.notifications.info('Génération lancée. Vous serez prévenu quand le brouillon sera prêt.');
            this.startPolling(response.jobId);
          } else {
            this.jobError.set('La génération a échoué. Réessayez depuis ce cours.');
          }
        },
        error: (error) => {
          this.generating.set(false);
          this.error.set(this.notifications.messageFrom(error, 'La génération n’a pas pu être lancée.'));
        },
      });
  }

  private startPolling(jobId: string): void {
    this.stopPolling();
    let attempts = 0;
    this.jobSubscription = interval(1500)
      .pipe(
        switchMap(() => this.quizApi.getGenerationJob(jobId)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (job) => {
          attempts += 1;
          this.currentJob.set(job);
          if (job.status === 'COMPLETED') {
            this.stopPolling();
            this.notifications.success(job.error ? 'Brouillon prêt à relire.' : 'Brouillon prêt à relire.');
            this.loadQuizzes();
          } else if (job.status === 'FAILED') {
            this.stopPolling();
            this.jobError.set(job.error || 'La génération a échoué.');
          } else if (attempts >= 80) {
            this.stopPolling();
            this.jobError.set('La génération prend plus de temps que prévu. Vérifiez plus tard dans « Mes quiz ».');
          }
        },
        error: (error) => {
          this.stopPolling();
          this.jobError.set(this.notifications.messageFrom(error, 'Impossible de suivre la génération.'));
        },
      });
  }

  private stopPolling(): void {
    this.jobSubscription?.unsubscribe();
    this.jobSubscription = null;
  }
}
