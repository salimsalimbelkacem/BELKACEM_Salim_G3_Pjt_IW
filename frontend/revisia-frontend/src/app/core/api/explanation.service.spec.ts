import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { TokenStore } from '../auth/token-store.service';
import { ExplanationService, parseSseFrame } from './explanation.service';

describe('ExplanationService', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({});
    const store = TestBed.inject(TokenStore);
    store.save({
      token: 'jwt-token',
      expiresAt: Date.now() + 60_000,
      user: {
        id: 'student-id',
        email: 'student1@revisia.local',
        firstName: 'Alice',
        lastName: 'Dupont',
        role: 'STUDENT',
        createdAt: '2026-01-01T00:00:00Z',
      },
    });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
  });

  it('parses SSE frames', () => {
    expect(parseSseFrame('event:token\ndata:Bonjour')).toEqual({ event: 'token', data: 'Bonjour' });
    expect(parseSseFrame('data:first\ndata:second')).toEqual({ event: 'message', data: 'first\nsecond' });
  });

  it('streams tokens and the done event', async () => {
    const stream = new ReadableStream<Uint8Array>({
      start(controller) {
        const encoder = new TextEncoder();
        controller.enqueue(
          encoder.encode(
            [
              'event:token',
              'data:Bonjour ',
              '',
              'event:token',
              'data:monde',
              '',
              'event:done',
              'data:{"provider":"mock","model":"revisia-mock-v1","tokenCount":2,"fallback":false}',
              '',
              '',
            ].join('\n'),
          ),
        );
        controller.close();
      },
    });
    const fetchMock = vi.fn(async () => ({ ok: true, body: stream }) as Response);
    vi.stubGlobal('fetch', fetchMock);

    const service = TestBed.inject(ExplanationService);
    const tokens: string[] = [];
    let doneProvider: string | undefined;

    const result = await service.stream('attempt-id', 'question-id', {
      onToken: (token) => tokens.push(token),
      onDone: (done) => {
        doneProvider = done?.provider;
      },
    });

    expect(tokens).toEqual(['Bonjour ', 'monde']);
    expect(doneProvider).toBe('mock');
    expect(result).toEqual({ provider: 'mock', model: 'revisia-mock-v1', tokenCount: 2, fallback: false });
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/ai/attempts/attempt-id/questions/question-id/explanation',
      expect.objectContaining({
        headers: expect.objectContaining({ Authorization: 'Bearer jwt-token' }),
      }),
    );
  });
});
