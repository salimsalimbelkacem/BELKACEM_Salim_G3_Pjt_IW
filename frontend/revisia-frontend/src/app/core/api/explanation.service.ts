import { Injectable, inject } from '@angular/core';
import { ExplanationDone, ProblemDetails } from './api.models';
import { apiUrl } from './api-config';
import { TokenStore } from '../auth/token-store.service';

export interface ExplanationHandlers {
  onToken: (token: string) => void;
  onDone?: (done: ExplanationDone | null) => void;
}

export interface ParsedSseFrame {
  event: string;
  data: string;
}

export function parseSseFrame(frame: string): ParsedSseFrame {
  let event = 'message';
  const dataLines: string[] = [];
  for (const line of frame.split(/\r?\n/)) {
    if (!line || line.startsWith(':')) {
      continue;
    }
    const separator = line.indexOf(':');
    if (separator === -1) {
      dataLines.push(line);
      continue;
    }
    const field = line.slice(0, separator);
    const value = line.slice(separator + 1).replace(/^ /, '');
    if (field === 'event') {
      event = value;
    } else if (field === 'data') {
      dataLines.push(value);
    }
  }
  return { event, data: dataLines.join('\n') };
}

@Injectable({ providedIn: 'root' })
export class ExplanationService {
  private readonly tokenStore = inject(TokenStore);

  async stream(
    attemptId: string,
    questionId: string,
    handlers: ExplanationHandlers,
    signal?: AbortSignal,
  ): Promise<ExplanationDone | null> {
    const token = this.tokenStore.token();
    if (!token) {
      throw new Error('Votre session a expiré. Reconnectez-vous.');
    }

    const response = await fetch(
      apiUrl(`/api/ai/attempts/${attemptId}/questions/${questionId}/explanation`),
      {
        headers: {
          Authorization: `Bearer ${token}`,
          Accept: 'text/event-stream',
        },
        signal,
      },
    );

    if (!response.ok) {
      throw new Error(await this.problemMessage(response));
    }
    if (!response.body) {
      throw new Error('La réponse du serveur ne contient pas de flux.');
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    let done: ExplanationDone | null = null;
    let receivedDone = false;

    const dispatch = (frame: string): void => {
      if (!frame.trim()) {
        return;
      }
      const parsed = parseSseFrame(frame);
      if (parsed.event === 'token') {
        handlers.onToken(parsed.data);
      } else if (parsed.event === 'done') {
        receivedDone = true;
        try {
          done = JSON.parse(parsed.data) as ExplanationDone;
        } catch {
          done = null;
        }
        handlers.onDone?.(done);
      } else if (parsed.event === 'error') {
        throw new Error(this.sseErrorMessage(parsed.data));
      }
    };

    for (;;) {
      const { done: streamDone, value } = await reader.read();
      if (streamDone) {
        buffer += decoder.decode();
        if (buffer.trim()) {
          dispatch(buffer);
        }
        break;
      }
      buffer += decoder.decode(value, { stream: true });
      let match: RegExpExecArray | null;
      const framePattern = /\r?\n\r?\n/g;
      let consumed = 0;
      while ((match = framePattern.exec(buffer)) !== null) {
        dispatch(buffer.slice(consumed, match.index));
        consumed = match.index + match[0].length;
      }
      buffer = buffer.slice(consumed);
    }

    if (!receivedDone) {
      throw new Error('Le flux d’explication s’est interrompu avant la fin.');
    }
    return done;
  }

  private sseErrorMessage(data: string): string {
    try {
      const parsed = JSON.parse(data) as { message?: string };
      return parsed.message || 'L’explication IA a échoué.';
    } catch {
      return data || 'L’explication IA a échoué.';
    }
  }

  private async problemMessage(response: Response): Promise<string> {
    const text = await response.text();
    if (!text.trim()) {
      if (response.status === 401) return 'Votre session a expiré. Reconnectez-vous.';
      if (response.status === 403) return 'Vous n’avez pas les droits pour cette action.';
      if (response.status === 404) return 'Tentative introuvable.';
      if (response.status === 409) return 'Une explication n’est disponible que pour une réponse incorrecte.';
      if (response.status >= 500) return 'Le service IA est temporairement indisponible.';
      return `Erreur ${response.status}.`;
    }
    try {
      const problem = JSON.parse(text) as ProblemDetails;
      return problem.detail || problem.title || `Erreur ${response.status}.`;
    } catch {
      return text;
    }
  }
}
