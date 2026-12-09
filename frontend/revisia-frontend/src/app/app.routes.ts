import { Routes } from '@angular/router';
import { authGuard, guestGuard, homeRedirectGuard, roleGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    title: 'Connexion — RévisIA',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'register',
    title: 'Créer un compte — RévisIA',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/register.component').then((m) => m.RegisterComponent),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell.component').then((m) => m.ShellComponent),
    children: [
      { path: '', pathMatch: 'full', canActivate: [homeRedirectGuard], children: [] },
      {
        path: 'teacher',
        canActivate: [roleGuard('TEACHER')],
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
          {
            path: 'dashboard',
            title: 'Tableau de bord — RévisIA',
            loadComponent: () =>
              import('./features/teacher/teacher-dashboard.component').then((m) => m.TeacherDashboardComponent),
          },
          {
            path: 'courses',
            title: 'Mes cours — RévisIA',
            loadComponent: () =>
              import('./features/teacher/teacher-course-upload.component').then((m) => m.TeacherCourseUploadComponent),
          },
          {
            path: 'courses/:courseId',
            title: 'Cours — RévisIA',
            loadComponent: () =>
              import('./features/teacher/teacher-course-detail.component').then(
                (m) => m.TeacherCourseDetailComponent,
              ),
          },
          {
            path: 'settings',
            title: 'Moteur IA — RévisIA',
            loadComponent: () =>
              import('./features/teacher/teacher-ai-settings.component').then(
                (m) => m.TeacherAiSettingsComponent,
              ),
          },
          {
            path: 'quizzes',
            title: 'Mes quiz — RévisIA',
            loadComponent: () =>
              import('./features/teacher/teacher-quizzes.component').then((m) => m.TeacherQuizzesComponent),
          },
          {
            path: 'quizzes/:quizId',
            title: 'Édition du quiz — RévisIA',
            loadComponent: () =>
              import('./features/teacher/quiz-editor.component').then(
                (m) => m.QuizEditorComponent,
              ),
          },
          {
            path: 'quizzes/:quizId/statistics',
            title: 'Statistiques — RévisIA',
            loadComponent: () =>
              import('./features/teacher/teacher-quiz-statistics.component').then(
                (m) => m.TeacherQuizStatisticsComponent,
              ),
          },
          {
            path: 'attempts/:attemptId',
            title: 'Tentative — RévisIA',
            loadComponent: () =>
              import('./features/student/attempt-result.component').then((m) => m.AttemptResultComponent),
            data: { teacherView: true },
          },
        ],
      },
      {
        path: 'student',
        canActivate: [roleGuard('STUDENT')],
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'catalog' },
          {
            path: 'catalog',
            title: 'Catalogue — RévisIA',
            loadComponent: () =>
              import('./features/student/student-quiz-list.component').then((m) => m.StudentQuizListComponent),
          },
          {
            path: 'quizzes/:quizId',
            title: 'Quiz — RévisIA',
            loadComponent: () =>
              import('./features/student/quiz-player.component').then((m) => m.QuizPlayerComponent),
          },
          {
            path: 'attempts/:attemptId',
            title: 'Résultat — RévisIA',
            loadComponent: () =>
              import('./features/student/attempt-result.component').then((m) => m.AttemptResultComponent),
          },
          {
            path: 'history',
            title: 'Mes tentatives — RévisIA',
            loadComponent: () =>
              import('./features/student/student-history.component').then((m) => m.StudentHistoryComponent),
          },
        ],
      },
      {
        path: 'forbidden',
        title: 'Accès refusé — RévisIA',
        loadComponent: () => import('./features/misc/not-found.component').then((m) => m.NotFoundComponent),
        data: { forbidden: true },
      },
      {
        path: '**',
        title: 'Page introuvable — RévisIA',
        loadComponent: () => import('./features/misc/not-found.component').then((m) => m.NotFoundComponent),
      },
    ],
  },
  { path: '**', redirectTo: 'login' },
];
