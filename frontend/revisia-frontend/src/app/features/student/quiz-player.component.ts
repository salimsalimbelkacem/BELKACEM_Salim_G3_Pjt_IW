import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatRadioChange, MatRadioModule } from '@angular/material/radio';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AttemptApiService } from '../../core/api/attempt-api.service';
import { QuizApiService } from '../../core/api/quiz-api.service';
import { StudentQuiz, difficultyLabel } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { ConfirmDialogService } from '../../shared/confirm-dialog.component';

@Component({
  selector: 'app-quiz-player',
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
    MatRadioModule,
    RouterLink,
  ],
  templateUrl: './quiz-player.component.html',
  styleUrl: './quiz-player.component.scss',
})
export class QuizPlayerComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly quizApi = inject(QuizApiService);
  private readonly attemptApi = inject(AttemptApiService);
  private readonly notifications = inject(NotificationService);
  private readonly confirmDialog = inject(ConfirmDialogService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly submitting = signal(false);
  readonly error = signal<string | null>(null);
  readonly quiz = signal<StudentQuiz | null>(null);
  readonly answers = signal<Record<string, string>>({});

  readonly difficultyLabel = difficultyLabel;
  readonly answeredCount = computed(() => Object.keys(this.answers()).length);
  readonly progress = computed(() => {
    const total = this.quiz()?.questions.length ?? 0;
    return total ? Math.round((this.answeredCount() / total) * 100) : 0;
  });
  readonly canSubmit = computed(() => {
    const quiz = this.quiz();
    return !!quiz && quiz.questions.length > 0 && this.answeredCount() === quiz.questions.length && !this.submitting();
  });

  private quizId = '';

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const id = params.get('quizId');
      if (id) {
        this.quizId = id;
        this.load();
      }
    });
  }

  load(): void {
    if (!this.quizId) return;
    this.loading.set(true);
    this.error.set(null);
    this.answers.set({});
    this.quizApi
      .publishedQuiz(this.quizId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (quiz) => {
          this.loading.set(false);
          if (!quiz) {
            this.error.set('Ce quiz est introuvable ou n’est plus publié.');
            return;
          }
          this.quiz.set(quiz);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger ce quiz.'));
        },
      });
  }

  selectedAnswer(questionId: string): string | null {
    return this.answers()[questionId] ?? null;
  }

  selectAnswer(questionId: string, event: MatRadioChange): void {
    this.answers.update((answers) => ({ ...answers, [questionId]: String(event.value) }));
  }

  async submit(): Promise<void> {
    const quiz = this.quiz();
    if (!quiz || !this.canSubmit()) return;

    const confirmed = await this.confirmDialog.confirm({
      title: 'Soumettre vos réponses ?',
      message: `Vous avez répondu à ${this.answeredCount()} question(s) sur ${quiz.questions.length}. Le score sera calculé immédiatement.`,
      confirmLabel: 'Soumettre',
    });
    if (!confirmed) return;

    this.submitting.set(true);
    this.error.set(null);
    const selected = this.answers();
    this.attemptApi
      .submit({
        quizId: quiz.id,
        answers: [...quiz.questions]
          .sort((a, b) => a.position - b.position)
          .map((question) => ({ questionId: question.id, answerId: selected[question.id]! })),
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (attempt) => {
          this.submitting.set(false);
          void this.router.navigate(['/student/attempts', attempt.id]);
        },
        error: (error) => {
          this.submitting.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible d’enregistrer votre tentative.'));
        },
      });
  }
}
