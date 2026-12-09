import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AttemptApiService } from '../../core/api/attempt-api.service';
import { QuizApiService } from '../../core/api/quiz-api.service';
import { AttemptSummary, PageResponse, QuizDetail, QuizStatistics, difficultyLabel, statusLabel } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { formatScore } from '../../shared/format';

@Component({
  selector: 'app-teacher-quiz-statistics',
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
    MatTableModule,
    RouterLink,
  ],
  templateUrl: './teacher-quiz-statistics.component.html',
  styleUrl: './teacher-quiz-statistics.component.scss',
})
export class TeacherQuizStatisticsComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly quizApi = inject(QuizApiService);
  private readonly attemptApi = inject(AttemptApiService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly quiz = signal<QuizDetail | null>(null);
  readonly statistics = signal<QuizStatistics | null>(null);
  readonly attempts = signal<PageResponse<AttemptSummary> | null>(null);
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);

  readonly difficultyLabel = difficultyLabel;
  readonly statusLabel = statusLabel;
  readonly formatScore = formatScore;
  readonly displayedColumns = ['quiz', 'score', 'result', 'submitted', 'action'];

  private quizId = '';

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const id = params.get('quizId');
      if (id) {
        this.quizId = id;
        this.pageIndex.set(0);
        this.load();
      }
    });
  }

  load(): void {
    if (!this.quizId) return;
    this.loading.set(true);
    this.error.set(null);
    forkJoin({
      quiz: this.quizApi.getQuiz(this.quizId),
      statistics: this.attemptApi.statistics(this.quizId),
      attempts: this.attemptApi.quizAttempts(this.quizId, this.pageIndex(), this.pageSize()),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ quiz, statistics, attempts }) => {
          this.quiz.set(quiz);
          this.statistics.set(statistics);
          this.attempts.set(attempts);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger les statistiques.'));
        },
      });
  }

  pageChanged(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load();
  }

  failurePercent(value: number): number {
    return Math.max(0, Math.min(100, value));
  }

  scoreClass(score: number): string {
    if (score >= 70) return 'good';
    if (score >= 50) return 'average';
    return 'low';
  }
}
