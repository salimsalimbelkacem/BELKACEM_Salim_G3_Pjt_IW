import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AiSettingsService } from './ai-settings.service';

describe('AiSettingsService', () => {
  let httpMock: HttpTestingController;
  let service: AiSettingsService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    service = TestBed.inject(AiSettingsService);
  });

  afterEach(() => httpMock.verify());

  it('loads the masked settings and the downloaded local models', () => {
    service.getSettings().subscribe();
    const settingsRequest = httpMock.expectOne('/api/ai/settings');
    expect(settingsRequest.request.method).toBe('GET');
    settingsRequest.flush({
      mode: 'LOCAL',
      baseUrl: 'http://ollama:11434/v1',
      model: 'qwen2.5:3b-instruct',
      hasApiKey: false,
      apiKeyLast4: null,
      source: 'environment',
      fallbackToMock: true,
    });

    service.listLocalModels().subscribe();
    const modelsRequest = httpMock.expectOne('/api/ai/local/models');
    expect(modelsRequest.request.method).toBe('GET');
    modelsRequest.flush({ models: ['qwen2.5:3b-instruct'] });
  });

  it('sends the cloud key only on update/test payloads', () => {
    const payload = {
      mode: 'CLOUD' as const,
      baseUrl: 'https://api.openai.com/v1',
      model: 'gpt-4o-mini',
      apiKey: 'sk-secret',
      clearApiKey: false,
    };

    service.testSettings(payload).subscribe();
    const testRequest = httpMock.expectOne('/api/ai/settings/test');
    expect(testRequest.request.method).toBe('POST');
    expect(testRequest.request.body).toEqual(payload);
    testRequest.flush({ ok: true, message: 'ok', latencyMs: 12, provider: 'openai', model: 'gpt-4o-mini' });
  });
});
