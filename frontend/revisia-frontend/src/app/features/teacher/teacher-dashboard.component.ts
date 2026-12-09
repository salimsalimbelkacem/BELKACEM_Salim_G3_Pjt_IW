import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of, switchMap } from 'rxjs';
import { AttemptApiService } from '../../core/api/attempt-api.service';
import { CourseApiService } from '../../core/api/course-api.service';
import { Course, PageResponse, QuizStatistics, QuizSummary, difficultyLabel, statusLabel } from '../../core/api/api.models';
import { QuizApiService } from '../../core/api/quiz-api.service';
import { NotificationService } from '../../core/notifications/notification.service';
import { formatScore } from '../../shared/format';

@Component({
  selector: 'app-teacher-dashboard',
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
    MatTableModule,
    RouterLink,
  ],
  templateUrl: './teacher-dashboard.component.html',
  styleUrl: './teacher-dashboard.component.scss',
})
export class TeacherDashboardComponent {
  private readonly courseApi = inject(CourseApiService);
  private readonly quizApi = inject(QuizApiService);
  private readonly attemptApi = inject(AttemptApiService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly courses = signal<PageResponse<Course> | null>(null);
  readonly quizzes = signal<PageResponse<QuizSummary> | null>(null);
  readonly statistics = signal<QuizStatistics[]>([]);

  readonly difficultyLabel = difficultyLabel;
  readonly statusLabel = statusLabel;
  readonly formatScore = formatScore;
  readonly quizColumns = ['title', 'status', 'questions', 'action'];
  readonly courseColumns = ['title', 'pages', 'action'];
  readonly statColumns = ['quiz', 'average', 'attempts', 'action'];

  readonly publishedCount = computed(
    () => this.quizzes()?.content.filter((quiz) => quiz.status === 'PUBLISHED').length ?? 0,
  );
  readonly draftCount = computed(
    () => this.quizzes()?.content.filter((quiz) => quiz.status === 'DRAFT').length ?? 0,
  );
  readonly totalAttempts = computed(() =>
    this.statistics().reduce((total, stat) => total + stat.attemptCount, 0),
  );
  readonly weightedAverage = computed(() => {
    const attempts = this.totalAttempts();
    if (!attempts) return 0;
    const weighted = this.statistics().reduce(
      (total, stat) => total + stat.averageScore * stat.attemptCount,
      0,
    );
    return weighted / attempts;
  });
  readonly recentQuizzes = computed(() => this.quizzes()?.content.slice(0, 6) ?? []);
  readonly recentCourses = computed(() => this.courses()?.content.slice(0, 4) ?? []);

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      courses: this.courseApi.myCourses(0, 20),
      quizzes: this.quizApi.myQuizzes(0, 50),
    })
      .pipe(
        switchMap(({ courses, quizzes }) => {
          const published = quizzes.content.filter((quiz) => quiz.status === 'PUBLISHED');
          if (!published.length) {
            return of({ courses, quizzes, statistics: [] as QuizStatistics[] });
          }
          return forkJoin(
            published.map((quiz) =>
              this.attemptApi.statistics(quiz.id).pipe(catchError(() => of<QuizStatistics | null>(null))),
            ),
          ).pipe(
            switchMap((stats) =>
              of({
                courses,
                quizzes,
                statistics: stats.filter((stat): stat is QuizStatistics => stat !== null),
              }),
            ),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ courses, quizzes, statistics }) => {
          this.courses.set(courses);
          this.quizzes.set(quizzes);
          this.statistics.set(statistics);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger le tableau de bord.'));
        },
      });
  }
}
