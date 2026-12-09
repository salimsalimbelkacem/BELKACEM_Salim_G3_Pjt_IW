import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { debounceTime, distinctUntilChanged } from 'rxjs';
import { QuizApiService } from '../../core/api/quiz-api.service';
import { Difficulty, PageResponse, QuizSummary, difficultyLabel } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { SortState, nextSort, sortedBy } from '../../shared/table-sort';

type SortKey = 'title' | 'questionCount' | 'publishedAt';

@Component({
  selector: 'app-student-quiz-list',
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
    MatSelectModule,
    MatTableModule,
    RouterLink,
  ],
  templateUrl: './student-quiz-list.component.html',
  styleUrl: './student-quiz-list.component.scss',
})
export class StudentQuizListComponent {
  private readonly quizApi = inject(QuizApiService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly quizzes = signal<PageResponse<QuizSummary> | null>(null);
  readonly difficulty = signal<Difficulty | ''>('');
  readonly searchControl = new FormControl('', { nonNullable: true });
  readonly pageIndex = signal(0);
  readonly pageSize = signal(12);
  readonly sort = signal<SortState<SortKey>>({ key: 'publishedAt', direction: 'desc' });

  readonly difficultyLabel = difficultyLabel;
  readonly displayedColumns = ['title', 'difficulty', 'questionCount', 'publishedAt', 'action'];

  readonly sortedQuizzes = computed(() =>
    sortedBy(this.quizzes()?.content ?? [], this.sort(), (quiz, key) => quiz[key]),
  );

  constructor() {
    this.searchControl.valueChanges
      .pipe(debounceTime(350), distinctUntilChanged(), takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.pageIndex.set(0);
        this.load();
      });
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.quizApi
      .publishedQuizzes(
        this.pageIndex(),
        this.pageSize(),
        this.searchControl.value.trim() || null,
        this.difficulty() || null,
      )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.quizzes.set(page);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger le catalogue.'));
        },
      });
  }

  onDifficultyChange(value: Difficulty | ''): void {
    this.difficulty.set(value);
    this.pageIndex.set(0);
    this.load();
  }

  clearFilters(): void {
    this.searchControl.setValue('');
    this.difficulty.set('');
    this.pageIndex.set(0);
    this.load();
  }

  pageChanged(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load();
  }

  toggleSort(key: SortKey): void {
    this.sort.update((current) => nextSort(current, key));
  }

  sortIcon(key: SortKey): string {
    if (this.sort().key !== key) return 'unfold_more';
    return this.sort().direction === 'asc' ? 'arrow_upward' : 'arrow_downward';
  }
}
