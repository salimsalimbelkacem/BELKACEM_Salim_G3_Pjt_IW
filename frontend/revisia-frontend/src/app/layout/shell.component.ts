import { BreakpointObserver, Breakpoints } from '@angular/cdk/layout';
import { CommonModule } from '@angular/common';
import { Component, DestroyRef, OnDestroy, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatToolbarModule } from '@angular/material/toolbar';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { ThemeMode, ThemeService } from '../core/theme/theme.service';
import { WebsocketService } from '../core/notifications/websocket.service';

interface NavItem {
  label: string;
  path: string;
  icon: string;
}

interface Crumb {
  label: string;
  path: string | null;
}

const SEGMENT_LABELS: Record<string, string> = {
  teacher: 'Enseignant',
  student: 'Étudiant',
  dashboard: 'Tableau de bord',
  courses: 'Cours',
  quizzes: 'Quiz',
  catalog: 'Catalogue',
  history: 'Tentatives',
  statistics: 'Statistiques',
  attempts: 'Tentative',
  settings: 'Moteur IA',
  login: 'Connexion',
  register: 'Inscription',
};

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

@Component({
  selector: 'app-shell',
  imports: [
    CommonModule,
    MatButtonModule,
    MatDividerModule,
    MatIconModule,
    MatListModule,
    MatMenuModule,
    MatSidenavModule,
    MatToolbarModule,
    RouterLink,
    RouterLinkActive,
    RouterOutlet,
  ],
  templateUrl: './shell.component.html',
  styleUrl: './shell.component.scss',
})
export class ShellComponent implements OnDestroy {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly websocket = inject(WebsocketService);
  private readonly theme = inject(ThemeService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly breakpointObserver = inject(BreakpointObserver);
  private readonly destroyRef = inject(DestroyRef);

  readonly user = this.auth.user;
  readonly displayName = this.auth.displayName;
  readonly initials = this.auth.initials;
  readonly isTeacher = this.auth.isTeacher;
  readonly isSmall = signal(false);
  readonly sidenavOpened = signal(true);
  readonly currentUrl = signal(this.router.url);

  readonly themeMode = this.theme.mode;
  readonly resolvedTheme = this.theme.resolved;

  readonly navItems = computed<NavItem[]>(() => {
    if (this.auth.isTeacher()) {
      return [
        { label: 'Tableau de bord', path: '/teacher/dashboard', icon: 'dashboard' },
        { label: 'Cours', path: '/teacher/courses', icon: 'school' },
        { label: 'Quiz', path: '/teacher/quizzes', icon: 'quiz' },
        { label: 'Moteur IA', path: '/teacher/settings', icon: 'smart_toy' },
      ];
    }
    return [
      { label: 'Catalogue', path: '/student/catalog', icon: 'library_books' },
      { label: 'Mes tentatives', path: '/student/history', icon: 'history' },
    ];
  });

  readonly sidenavMode = computed<'side' | 'over'>(() => (this.isSmall() ? 'over' : 'side'));

  readonly roleIcon = computed(() => (this.auth.isTeacher() ? 'school' : 'person'));
  readonly roleLabel = computed(() => (this.auth.isTeacher() ? 'Enseignant' : 'Étudiant'));

  readonly breadcrumbs = computed<Crumb[]>(() => {
    const segments = this.currentUrl().split('?')[0].split('/').filter(Boolean);
    const crumbs: Crumb[] = [];
    let path = '';
    segments.forEach((segment, index) => {
      path += `/${segment}`;
      const isLast = index === segments.length - 1;
      if (UUID_PATTERN.test(segment)) {
        crumbs.push({ label: 'Détail', path: null });
      } else {
        crumbs.push({
          label: SEGMENT_LABELS[segment] ?? segment,
          path: isLast ? null : path,
        });
      }
    });
    return crumbs;
  });

  constructor() {
    this.breakpointObserver
      .observe([Breakpoints.Handset])
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((result) => {
        this.isSmall.set(result.matches);
        this.sidenavOpened.set(!result.matches);
      });

    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((event) => {
        this.currentUrl.set(event.urlAfterRedirects);
        if (this.isSmall()) {
          this.sidenavOpened.set(false);
        }
      });

    if (this.auth.isTeacher()) {
      this.websocket.connect();
      this.websocket.messages$
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe((notification) => {
          if (notification.status === 'COMPLETED') {
            const ref = this.snackBar.open(notification.message, 'Ouvrir le brouillon', {
              duration: 9000,
              horizontalPosition: 'end',
              verticalPosition: 'bottom',
            });
            ref
              .onAction()
              .pipe(takeUntilDestroyed(this.destroyRef))
              .subscribe(() => void this.router.navigate(['/teacher/quizzes', notification.quizId]));
          } else if (notification.status === 'FAILED') {
            this.snackBar.open(notification.message, 'Fermer', {
              duration: 9000,
              horizontalPosition: 'end',
              verticalPosition: 'bottom',
              panelClass: 'error-snackbar',
            });
          }
        });
    }

    this.auth.refreshProfile().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      error: () => undefined,
    });
  }

  toggleSidenav(): void {
    this.sidenavOpened.update((opened) => !opened);
  }

  setTheme(mode: ThemeMode): void {
    this.theme.setMode(mode);
  }

  isThemeActive(mode: ThemeMode): boolean {
    return this.themeMode() === mode;
  }

  logout(): void {
    this.websocket.disconnect();
    this.auth.logout();
  }

  ngOnDestroy(): void {
    this.websocket.disconnect();
  }
}
