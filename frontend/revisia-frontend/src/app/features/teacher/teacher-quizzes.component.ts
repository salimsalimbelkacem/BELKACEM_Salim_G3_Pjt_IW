import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { QuizApiService } from '../../core/api/quiz-api.service';
import { PageResponse, QuizStatus, QuizSummary, difficultyLabel, statusLabel } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';

@Component({
  selector: 'app-teacher-quizzes',
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    RouterLink,
  ],
  templateUrl: './teacher-quizzes.component.html',
  styleUrl: './teacher-quizzes.component.scss',
})
export class TeacherQuizzesComponent {
  private readonly quizApi = inject(QuizApiService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly quizzes = signal<PageResponse<QuizSummary> | null>(null);
  readonly statusFilter = signal<QuizStatus | ''>('');
  readonly pageIndex = signal(0);
  readonly pageSize = signal(12);

  readonly difficultyLabel = difficultyLabel;
  readonly statusLabel = statusLabel;

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.quizApi
      .myQuizzes(this.pageIndex(), this.pageSize(), this.statusFilter() || null)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.quizzes.set(page);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger vos quiz.'));
        },
      });
  }

  onFilterChange(value: QuizStatus | ''): void {
    this.statusFilter.set(value);
    this.pageIndex.set(0);
    this.load();
  }

  pageChanged(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load();
  }
}
