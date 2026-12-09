import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { QuizApiService } from '../../core/api/quiz-api.service';
import { Question, QuestionRequest, QuizDetail, difficultyLabel, statusLabel } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { ConfirmDialogService } from '../../shared/confirm-dialog.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { QuestionEditorDialogComponent } from './question-editor-dialog.component';

@Component({
  selector: 'app-quiz-editor',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
    RouterLink,
    EmptyStateComponent,
  ],
  templateUrl: './quiz-editor.component.html',
  styleUrl: './quiz-editor.component.scss',
})
export class QuizEditorComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder);
  private readonly quizApi = inject(QuizApiService);
  private readonly notifications = inject(NotificationService);
  private readonly confirmDialog = inject(ConfirmDialogService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly quiz = signal<QuizDetail | null>(null);

  readonly difficultyLabel = difficultyLabel;
  readonly statusLabel = statusLabel;

  readonly isDraft = computed(() => this.quiz()?.status === 'DRAFT');
  readonly isPublished = computed(() => this.quiz()?.status === 'PUBLISHED');

  readonly metadataForm = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    description: ['', [Validators.maxLength(2000)]],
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
    this.quizApi
      .getQuiz(this.quizId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (quiz) => {
          this.quiz.set(quiz);
          this.metadataForm.patchValue({ title: quiz.title, description: quiz.description ?? '' });
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger ce quiz.'));
        },
      });
  }

  saveMetadata(): void {
    if (!this.isDraft() || this.metadataForm.invalid) {
      this.metadataForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const { title, description } = this.metadataForm.getRawValue();
    this.quizApi
      .updateQuiz(this.quizId, title.trim(), description.trim() || null)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.notifications.success('Informations du quiz enregistrées.');
          this.load();
        },
        error: (error) => {
          this.saving.set(false);
          this.notifications.error(error, 'Impossible d’enregistrer le quiz.');
        },
      });
  }

  openQuestionDialog(question?: Question): void {
    if (!this.isDraft()) return;
    const ref = this.dialog.open<QuestionEditorDialogComponent, { question?: Question | null }, QuestionRequest | null>(
      QuestionEditorDialogComponent,
      {
        data: { question: question ?? null },
        width: '760px',
        maxWidth: 'calc(100vw - 32px)',
        autoFocus: false,
      },
    );
    ref
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((payload) => {
        if (!payload) return;
        this.saving.set(true);
        const request$ = question
          ? this.quizApi.updateQuestion(this.quizId, question.id, payload)
          : this.quizApi.addQuestion(this.quizId, payload);
        request$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
          next: () => {
            this.saving.set(false);
            this.notifications.success(question ? 'Question mise à jour.' : 'Question ajoutée.');
            this.load();
          },
          error: (error) => {
            this.saving.set(false);
            this.notifications.error(error, 'Impossible d’enregistrer la question.');
          },
        });
      });
  }

  async deleteQuestion(question: Question): Promise<void> {
    if (!this.isDraft()) return;
    const confirmed = await this.confirmDialog.confirm({
      title: 'Supprimer cette question ?',
      message: 'La question et ses réponses seront retirées du brouillon.',
      confirmLabel: 'Supprimer',
      destructive: true,
    });
    if (!confirmed) return;
    this.saving.set(true);
    this.quizApi
      .deleteQuestion(this.quizId, question.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.notifications.success('Question supprimée.');
          this.load();
        },
        error: (error) => {
          this.saving.set(false);
          this.notifications.error(error, 'Impossible de supprimer la question.');
        },
      });
  }

  async publish(): Promise<void> {
    if (!this.isDraft()) return;
    const confirmed = await this.confirmDialog.confirm({
      title: 'Publier ce quiz ?',
      message: 'Après publication, le quiz devient visible par les étudiants et ne pourra plus être modifié.',
      confirmLabel: 'Publier',
    });
    if (!confirmed) return;
    this.saving.set(true);
    this.quizApi
      .publishQuiz(this.quizId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.notifications.success('Quiz publié. Vos étudiants peuvent maintenant le passer.');
          this.load();
        },
        error: (error) => {
          this.saving.set(false);
          this.notifications.error(error, 'Impossible de publier ce quiz. Vérifiez les questions puis réessayez.');
        },
      });
  }

  async deleteQuiz(): Promise<void> {
    if (!this.isDraft()) return;
    const confirmed = await this.confirmDialog.confirm({
      title: 'Supprimer ce brouillon ?',
      message: 'Le quiz et toutes ses questions seront définitivement supprimés.',
      confirmLabel: 'Supprimer',
      destructive: true,
    });
    if (!confirmed) return;
    this.saving.set(true);
    this.quizApi
      .deleteQuiz(this.quizId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.notifications.success('Brouillon supprimé.');
          void this.router.navigate(['/teacher/quizzes']);
        },
        error: (error) => {
          this.saving.set(false);
          this.notifications.error(error, 'Impossible de supprimer ce brouillon.');
        },
      });
  }
}
