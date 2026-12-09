import { TestBed } from '@angular/core/testing';
import { StoredSession } from './auth.models';
import { TokenStore } from './token-store.service';

const user = {
  id: 'teacher-id',
  email: 'teacher1@revisia.local',
  firstName: 'Claire',
  lastName: 'Martin',
  role: 'TEACHER' as const,
  createdAt: '2026-01-01T00:00:00Z',
};

describe('TokenStore', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({});
  });

  it('stores a valid session and exposes the user', () => {
    const store = TestBed.inject(TokenStore);
    const session: StoredSession = {
      token: 'jwt-token',
      expiresAt: Date.now() + 60_000,
      user,
    };

    store.save(session);

    expect(store.token()).toBe('jwt-token');
    expect(store.user()).toEqual(user);
    expect(store.isAuthenticated()).toBe(true);
  });

  it('treats expired sessions as unauthenticated', () => {
    const store = TestBed.inject(TokenStore);
    store.save({ token: 'expired', expiresAt: Date.now() - 1, user });
    expect(store.isAuthenticated()).toBe(false);
  });

  it('clears the session', () => {
    const store = TestBed.inject(TokenStore);
    store.save({ token: 'jwt-token', expiresAt: Date.now() + 60_000, user });
    store.clear();

    expect(store.token()).toBeNull();
    expect(store.user()).toBeNull();
    expect(localStorage.getItem('revisia.session')).toBeNull();
  });
});
