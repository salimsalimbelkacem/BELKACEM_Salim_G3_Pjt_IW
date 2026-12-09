import { DestroyRef, Injectable, computed, effect, inject, signal } from '@angular/core';

export type ThemeMode = 'system' | 'light' | 'dark';
export type ResolvedTheme = 'light' | 'dark';

/** Stored separately from the auth session (`revisia.session`): a UI preference, never a credential. */
const STORAGE_KEY = 'revisia.theme';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly systemDark = signal(
    typeof window !== 'undefined' &&
      typeof window.matchMedia === 'function' &&
      window.matchMedia('(prefers-color-scheme: dark)').matches,
  );

  readonly mode = signal<ThemeMode>(this.restore());
  readonly resolved = computed<ResolvedTheme>(() => {
    const mode = this.mode();
    if (mode === 'light' || mode === 'dark') {
      return mode;
    }
    return this.systemDark() ? 'dark' : 'light';
  });

  private readonly destroyRef = inject(DestroyRef);

  constructor() {
    if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
      const query = window.matchMedia('(prefers-color-scheme: dark)');
      const listener = (event: MediaQueryListEvent) => this.systemDark.set(event.matches);
      query.addEventListener('change', listener);
      this.destroyRef.onDestroy(() => query.removeEventListener('change', listener));
      effect(() => {
        const theme = this.resolved();
        document.documentElement.dataset['theme'] = theme;
        document.documentElement.style.colorScheme = theme;
      });
    }
  }

  setMode(mode: ThemeMode): void {
    localStorage.setItem(STORAGE_KEY, mode);
    this.mode.set(mode);
  }

  /** Light <-> dark quick toggle (keeps explicit choices; system remains available in the menu). */
  toggle(): void {
    this.setMode(this.resolved() === 'dark' ? 'light' : 'dark');
  }

  modeLabel(mode: ThemeMode): string {
    return mode === 'dark' ? 'Sombre' : mode === 'light' ? 'Clair' : 'Système';
  }

  private restore(): ThemeMode {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      return stored === 'dark' || stored === 'light' || stored === 'system' ? stored : 'system';
    } catch {
      return 'system';
    }
  }
}
