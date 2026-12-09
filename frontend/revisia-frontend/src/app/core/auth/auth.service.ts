import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { AuthResponse, LoginRequest, RegisterRequest, UserProfile, UserRole } from './auth.models';
import { TokenStore } from './token-store.service';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly store = inject(TokenStore);

  readonly user = this.store.user;
  readonly isAuthenticated = computed(() => this.store.isAuthenticated());
  readonly role = computed<UserRole | null>(() => this.user()?.role ?? null);
  readonly isTeacher = computed(() => this.role() === 'TEACHER');
  readonly isStudent = computed(() => this.role() === 'STUDENT');
  readonly displayName = computed(() => {
    const user = this.user();
    return user ? `${user.firstName} ${user.lastName}` : '';
  });
  readonly initials = computed(() => {
    const user = this.user();
    if (!user) {
      return '?';
    }
    return `${user.firstName.charAt(0)}${user.lastName.charAt(0)}`.toUpperCase();
  });

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/login', request).pipe(
      tap((response) =>
        this.store.save({
          token: response.token,
          expiresAt: Date.now() + response.expiresIn * 1000,
          user: response.user,
        }),
      ),
    );
  }

  register(request: RegisterRequest): Observable<UserProfile> {
    return this.http.post<UserProfile>('/api/auth/register', request);
  }

  refreshProfile(): Observable<UserProfile> {
    return this.http
      .get<UserProfile>('/api/auth/me')
      .pipe(tap((user) => this.store.updateUser(user)));
  }

  homePath(): string {
    return this.role() === 'TEACHER' ? '/teacher/dashboard' : '/student/catalog';
  }

  logout(redirect = true): void {
    this.store.clear();
    if (redirect) {
      void this.router.navigate(['/login']);
    }
  }
}
