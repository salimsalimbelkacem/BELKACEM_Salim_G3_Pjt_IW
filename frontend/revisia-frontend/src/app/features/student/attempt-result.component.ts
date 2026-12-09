import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AttemptApiService } from '../../core/api/attempt-api.service';
import { AttemptDetail } from '../../core/api/api.models';
import { AuthService } from '../../core/auth/auth.service';
import { NotificationService } from '../../core/notifications/notification.service';
import { ExplanationPanelComponent } from '../../shared/explanation-panel.component';
import { formatScore } from '../../shared/format';

@Component({
  selector: 'app-attempt-result',
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressSpinnerModule,
    RouterLink,
    ExplanationPanelComponent,
  ],
  templateUrl: './attempt-result.component.html',
  styleUrl: './attempt-result.component.scss',
})
export class AttemptResultComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly attemptApi = inject(AttemptApiService);
  private readonly notifications = inject(NotificationService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly attempt = signal<AttemptDetail | null>(null);
  readonly teacherView = signal(false);

  readonly isStudent = this.auth.isStudent;
  readonly formatScore = formatScore;

  readonly score = computed(() => this.attempt()?.score ?? 0);
  readonly scoreRingStyle = computed(() => {
    const score = Math.max(0, Math.min(100, this.score()));
    const color = score >= 70 ? 'var(--success)' : score >= 50 ? 'var(--warning)' : 'var(--error)';
    return `conic-gradient(${color} ${score}%, var(--border) 0)`;
  });

  constructor() {
    this.teacherView.set(this.route.snapshot.data['teacherView'] === true);
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const id = params.get('attemptId');
      if (id) {
        this.load(id);
      }
    });
  }

  load(attemptId: string): void {
    this.loading.set(true);
    this.error.set(null);
    this.attemptApi
      .getAttempt(attemptId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (attempt) => {
          this.attempt.set(attempt);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger cette tentative.'));
        },
      });
  }

  reload(): void {
    const id = this.attempt()?.id ?? this.route.snapshot.paramMap.get('attemptId');
    if (id) {
      this.load(id);
    }
  }
}
