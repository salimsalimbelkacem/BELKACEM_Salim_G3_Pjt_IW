import { CommonModule } from '@angular/common';
import { Component, DestroyRef, Input, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ExplanationDone } from '../core/api/api.models';
import { ExplanationService } from '../core/api/explanation.service';
import { NotificationService } from '../core/notifications/notification.service';

@Component({
  selector: 'app-explanation-panel',
  imports: [CommonModule, MatButtonModule, MatCardModule, MatIconModule, MatProgressBarModule],
  template: `
    <div class="explanation-panel">
      @if (!streaming() && !text() && !error()) {
        <button mat-stroked-button color="primary" type="button" (click)="start()" [disabled]="disabled">
          <mat-icon>auto_awesome</mat-icon>
          Expliquer avec l’IA
        </button>
      }

      @if (streaming() || text() || error() || done()) {
        <mat-card appearance="outlined" class="stream-card">
          <mat-card-header>
            <mat-card-title>
              <span class="title-line">
                <mat-icon>auto_awesome</mat-icon>
                Explication IA
              </span>
            </mat-card-title>
            @if (done()) {
              <span class="pill neutral">{{ done()!.provider }} · {{ done()!.model }}</span>
            }
          </mat-card-header>
          <mat-card-content>
            @if (streaming()) {
              <mat-progress-bar mode="indeterminate" aria-label="Génération de l’explication" />
            }
            @if (error()) {
              <div class="error-box">{{ error() }}</div>
            } @else if (text()) {
              <p class="stream-text" aria-live="polite">{{ text() }}<span class="caret" *ngIf="streaming()"></span></p>
            } @else {
              <p class="muted">En attente des premiers mots…</p>
            }
          </mat-card-content>
          <mat-card-actions align="end">
            @if (streaming()) {
              <button mat-button type="button" (click)="stop()">
                <mat-icon>stop</mat-icon>
                Arrêter
              </button>
            } @else {
              <button mat-button color="primary" type="button" (click)="start()" [disabled]="disabled">
                <mat-icon>refresh</mat-icon>
                Régénérer
              </button>
            }
          </mat-card-actions>
        </mat-card>
      }
    </div>
  `,
  styles: `
    .stream-card {
      margin-top: 14px;
      border-radius: var(--radius-card);
      background: var(--bg-subtle);
    }

    .title-line {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      font-size: 0.98rem;
    }

    .stream-text {
      margin: 14px 0 4px;
      line-height: 1.75;
      white-space: pre-wrap;
    }

    .caret {
      display: inline-block;
      width: 8px;
      height: 1em;
      margin-left: 3px;
      vertical-align: -2px;
      background: var(--accent);
      animation: blink 0.9s steps(1) infinite;
    }

    @keyframes blink {
      50% {
        opacity: 0;
      }
    }
  `,
})
export class ExplanationPanelComponent {
  @Input({ required: true }) attemptId = '';
  @Input({ required: true }) questionId = '';
  @Input() disabled = false;

  private readonly explanationService = inject(ExplanationService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly text = signal('');
  readonly streaming = signal(false);
  readonly error = signal<string | null>(null);
  readonly done = signal<ExplanationDone | null>(null);
  private controller: AbortController | null = null;

  constructor() {
    this.destroyRef.onDestroy(() => this.controller?.abort());
  }

  async start(): Promise<void> {
    if (this.streaming()) {
      return;
    }
    this.controller = new AbortController();
    this.text.set('');
    this.error.set(null);
    this.done.set(null);
    this.streaming.set(true);
    try {
      const result = await this.explanationService.stream(
        this.attemptId,
        this.questionId,
        {
          onToken: (token) => this.text.update((value) => value + token),
          onDone: (done) => this.done.set(done),
        },
        this.controller.signal,
      );
      this.done.set(result);
    } catch (error) {
      if (this.controller?.signal.aborted) {
        this.text.update((value) => (value ? `${value}\n\n[Flux arrêté]` : 'Flux arrêté.'));
      } else {
        const message = this.notifications.messageFrom(
          error,
          'L’explication IA est temporairement indisponible.',
        );
        this.error.set(message);
      }
    } finally {
      this.streaming.set(false);
      this.controller = null;
    }
  }

  stop(): void {
    this.controller?.abort();
  }
}
