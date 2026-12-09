import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { AttemptApiService } from '../../core/api/attempt-api.service';
import { AttemptSummary, PageResponse } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { formatScore } from '../../shared/format';

@Component({
  selector: 'app-student-history',
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    RouterLink,
  ],
  templateUrl: './student-history.component.html',
  styleUrl: './student-history.component.scss',
})
export class StudentHistoryComponent {
  private readonly attemptApi = inject(AttemptApiService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly attempts = signal<PageResponse<AttemptSummary> | null>(null);
  readonly pageIndex = signal(0);
  readonly pageSize = signal(12);

  readonly formatScore = formatScore;

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.attemptApi
      .myAttempts(this.pageIndex(), this.pageSize())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.attempts.set(page);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger vos tentatives.'));
        },
      });
  }

  pageChanged(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load();
  }

  scorePillClass(score: number): string {
    if (score >= 70) return 'success';
    if (score >= 50) return 'pending';
    return 'failed';
  }
}
