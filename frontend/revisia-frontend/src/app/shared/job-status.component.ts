import { CommonModule } from '@angular/common';
import { Component, Input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { GenerationStatus } from '../core/api/api.models';

@Component({
  selector: 'app-job-status',
  imports: [CommonModule, MatIconModule, MatProgressBarModule],
  template: `
    <div class="job-status" role="status" aria-live="polite">
      @if (status === 'PENDING') {
        <span class="pill pending">
          <mat-icon aria-hidden="true">hourglass_top</mat-icon>
          Génération en file d’attente
        </span>
        <mat-progress-bar mode="indeterminate" aria-label="Génération en cours" />
        <p>Lecture du cours PDF et préparation des questions…</p>
      } @else if (status === 'COMPLETED') {
        <span class="pill success">
          <mat-icon aria-hidden="true">check_circle</mat-icon>
          Brouillon prêt à relire
        </span>
        <p>Relisez chaque question, corrigez si nécessaire, puis publiez le quiz.</p>
      } @else {
        <span class="pill failed">
          <mat-icon aria-hidden="true">error</mat-icon>
          Génération échouée
        </span>
        <p>{{ error || 'La génération n’a pas abouti. Relancez-la depuis le formulaire ci-dessus.' }}</p>
      }
    </div>
  `,
  styles: `
    .job-status {
      display: grid;
      gap: var(--space-3);
      padding: var(--space-4);
      border: 1px solid var(--border);
      border-radius: var(--radius-card);
      background: var(--bg-subtle);
    }

    .job-status p {
      margin: 0;
      color: var(--text-secondary);
      line-height: 1.55;
    }

    .pill .mat-icon {
      width: 16px;
      height: 16px;
      font-size: 16px;
    }
  `,
})
export class JobStatusComponent {
  @Input({ required: true }) status: GenerationStatus = 'PENDING';
  @Input() error: string | null | undefined = null;
}
