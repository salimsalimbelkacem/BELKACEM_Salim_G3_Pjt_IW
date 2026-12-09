import { Component, EventEmitter, Input, Output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-empty-state',
  imports: [MatButtonModule, MatIconModule],
  template: `
    <div class="empty-state">
      <mat-icon aria-hidden="true">{{ icon }}</mat-icon>
      <div>
        <h3>{{ title }}</h3>
        @if (message) {
          <p class="muted">{{ message }}</p>
        }
      </div>
      @if (actionLabel) {
        <button mat-flat-button color="primary" type="button" (click)="action.emit()">{{ actionLabel }}</button>
      }
    </div>
  `,
  styles: `
    h3 {
      margin-bottom: 6px;
    }

    p {
      margin-bottom: 0;
    }
  `,
})
export class EmptyStateComponent {
  @Input({ required: true }) icon = 'inbox';
  @Input({ required: true }) title = '';
  @Input() message = '';
  @Input() actionLabel = '';
  @Output() action = new EventEmitter<void>();
}
