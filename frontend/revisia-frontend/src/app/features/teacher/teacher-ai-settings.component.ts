import { CommonModule } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { AiSettingsService } from '../../core/api/ai-settings.service';
import { ProviderSettingsRequest, ProviderSettingsView, ProviderTestResult, providerModeLabel } from '../../core/api/api.models';
import { NotificationService } from '../../core/notifications/notification.service';

@Component({
  selector: 'app-teacher-ai-settings',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './teacher-ai-settings.component.html',
  styleUrl: './teacher-ai-settings.component.scss',
})
export class TeacherAiSettingsComponent {
  private readonly fb = inject(FormBuilder);
  private readonly aiSettings = inject(AiSettingsService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly testing = signal(false);
  readonly error = signal<string | null>(null);
  readonly settings = signal<ProviderSettingsView | null>(null);
  readonly testResult = signal<ProviderTestResult | null>(null);
  readonly hideApiKey = signal(true);

  readonly providerModeLabel = providerModeLabel;

  readonly form = this.fb.nonNullable.group({
    baseUrl: ['', [Validators.required, Validators.maxLength(512)]],
    model: ['', [Validators.required, Validators.maxLength(128)]],
    apiKey: ['', [Validators.maxLength(512)]],
  });

  readonly isMockEnv = computed(() => this.settings()?.mode === 'MOCK');

  readonly currentSummary = computed(() => {
    const current = this.settings();
    if (!current) return null;
    const host = current.baseUrl.replace(/^https?:\/\//, '').replace(/\/$/, '');
    return `${providerModeLabel(current.mode)} — ${current.model} @ ${host}`;
  });

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.aiSettings
      .getSettings()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (settings) => {
          this.settings.set(settings);
          this.form.patchValue({
            baseUrl: settings.baseUrl,
            model: settings.model,
            apiKey: '',
          });
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.error.set(this.notifications.messageFrom(error, 'Impossible de charger les paramètres du moteur IA.'));
        },
      });
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.testResult.set(null);
    this.aiSettings
      .updateSettings(this.payload())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (settings) => {
          this.saving.set(false);
          this.settings.set(settings);
          this.form.controls.apiKey.setValue('');
          this.notifications.success('Paramètres du moteur IA enregistrés.');
        },
        error: (error) => {
          this.saving.set(false);
          this.notifications.error(error, 'Impossible d’enregistrer les paramètres.');
        },
      });
  }

  test(): void {
    this.testing.set(true);
    this.testResult.set(null);
    this.aiSettings
      .testSettings(this.payload())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (result) => {
          this.testing.set(false);
          this.testResult.set(result);
        },
        error: (error) => {
          this.testing.set(false);
          this.notifications.error(error, 'Le test de connexion a échoué.');
        },
      });
  }

  clearApiKey(): void {
    this.aiSettings
      .clearApiKey()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (settings) => {
          this.settings.set(settings);
          this.notifications.success('Clé API retirée.');
        },
        error: (error) => {
          this.notifications.error(error, 'Impossible de retirer la clé API.');
        },
      });
  }

  toggleApiKeyVisibility(): void {
    this.hideApiKey.update((value) => !value);
  }

  private payload(): ProviderSettingsRequest {
    const value = this.form.getRawValue();
    return {
      mode: 'CLOUD',
      baseUrl: value.baseUrl.trim(),
      model: value.model.trim(),
      apiKey: value.apiKey.trim() || null,
      clearApiKey: false,
    };
  }
}
