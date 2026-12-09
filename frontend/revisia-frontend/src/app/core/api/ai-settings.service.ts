import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { LocalModels, ProviderSettingsRequest, ProviderSettingsView, ProviderTestResult } from './api.models';
import { apiUrl } from './api-config';

@Injectable({ providedIn: 'root' })
export class AiSettingsService {
  private readonly http = inject(HttpClient);

  getSettings(): Observable<ProviderSettingsView> {
    return this.http.get<ProviderSettingsView>(apiUrl('/api/ai/settings'));
  }

  updateSettings(request: ProviderSettingsRequest): Observable<ProviderSettingsView> {
    return this.http.put<ProviderSettingsView>(apiUrl('/api/ai/settings'), request);
  }

  clearApiKey(): Observable<ProviderSettingsView> {
    return this.http.delete<ProviderSettingsView>(apiUrl('/api/ai/settings/api-key'));
  }

  testSettings(request?: ProviderSettingsRequest | null): Observable<ProviderTestResult> {
    return this.http.post<ProviderTestResult>(apiUrl('/api/ai/settings/test'), request ?? {});
  }

  listLocalModels(): Observable<LocalModels> {
    return this.http.get<LocalModels>(apiUrl('/api/ai/local/models'));
  }
}
