import { Injectable, computed, signal } from '@angular/core';
import { StoredSession } from './auth.models';

const STORAGE_KEY = 'revisia.session';

@Injectable({ providedIn: 'root' })
export class TokenStore {
  private readonly sessionSignal = signal<StoredSession | null>(this.restore());

  readonly session = this.sessionSignal.asReadonly();
  readonly token = computed(() => this.session()?.token ?? null);
  readonly user = computed(() => this.session()?.user ?? null);
  readonly isAuthenticated = computed(() => {
    const session = this.session();
    return !!session && session.expiresAt > Date.now();
  });

  save(session: StoredSession): void {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    this.sessionSignal.set(session);
  }

  updateUser(user: StoredSession['user']): void {
    const session = this.session();
    if (!session) {
      return;
    }
    const updated = { ...session, user };
    localStorage.setItem(STORAGE_KEY, JSON.stringify(updated));
    this.sessionSignal.set(updated);
  }

  clear(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.sessionSignal.set(null);
  }

  private restore(): StoredSession | null {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return null;
    }
    try {
      const session = JSON.parse(raw) as StoredSession;
      if (!session.token || !session.user || session.expiresAt <= Date.now()) {
        localStorage.removeItem(STORAGE_KEY);
        return null;
      }
      return session;
    } catch {
      localStorage.removeItem(STORAGE_KEY);
      return null;
    }
  }
}
