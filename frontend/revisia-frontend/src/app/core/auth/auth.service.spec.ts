import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let httpMock: HttpTestingController;
  let service: AuthService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    httpMock = TestBed.inject(HttpTestingController);
    service = TestBed.inject(AuthService);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('stores the token and user after a successful login', () => {
    let responseRole: string | undefined;
    service.login({ email: 'teacher1@revisia.local', password: 'Teacher123!' }).subscribe({
      next: (response) => {
        responseRole = response.user.role;
      },
    });

    const request = httpMock.expectOne('/api/auth/login');
    expect(request.request.method).toBe('POST');
    request.flush({
      token: 'jwt-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
      user: {
        id: 'teacher-id',
        email: 'teacher1@revisia.local',
        firstName: 'Claire',
        lastName: 'Martin',
        role: 'TEACHER',
        createdAt: '2026-01-01T00:00:00Z',
      },
    });

    expect(responseRole).toBe('TEACHER');
    expect(service.isAuthenticated()).toBe(true);
    expect(service.role()).toBe('TEACHER');
    expect(service.homePath()).toBe('/teacher/dashboard');
    expect(service.displayName()).toBe('Claire Martin');
  });

  it('clears the session on logout', () => {
    service.login({ email: 'student1@revisia.local', password: 'Student123!' }).subscribe();
    httpMock.expectOne('/api/auth/login').flush({
      token: 'jwt-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
      user: {
        id: 'student-id',
        email: 'student1@revisia.local',
        firstName: 'Alice',
        lastName: 'Dupont',
        role: 'STUDENT',
        createdAt: '2026-01-01T00:00:00Z',
      },
    });

    service.logout(false);

    expect(service.isAuthenticated()).toBe(false);
    expect(service.user()).toBeNull();
  });
});
