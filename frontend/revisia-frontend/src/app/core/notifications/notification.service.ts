import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ProblemDetails } from '../api/api.models';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.snackBar.open(message, 'Fermer', {
      duration: 4200,
      horizontalPosition: 'end',
      verticalPosition: 'bottom',
      panelClass: 'success-snackbar',
    });
  }

  error(error: unknown, fallback = 'Une erreur est survenue. Réessayez.'): string {
    const message = this.messageFrom(error, fallback);
    this.snackBar.open(message, 'Fermer', {
      duration: 7000,
      horizontalPosition: 'end',
      verticalPosition: 'bottom',
      panelClass: 'error-snackbar',
    });
    return message;
  }

  info(message: string, action?: string): void {
    this.snackBar.open(message, action ?? 'Fermer', {
      duration: 6500,
      horizontalPosition: 'end',
      verticalPosition: 'bottom',
    });
  }

  messageFrom(error: unknown, fallback = 'Une erreur est survenue. Réessayez.'): string {
    if (error instanceof HttpErrorResponse) {
      const body = error.error as ProblemDetails | string | null;
      if (typeof body === 'string' && body.trim()) {
        return body;
      }
      if (body && typeof body === 'object') {
        if (body.errors && Object.keys(body.errors).length > 0) {
          return Object.values(body.errors).join(' ');
        }
        if (body.detail) {
          return body.detail;
        }
        if (body.title) {
          return body.title;
        }
      }
      if (error.status === 0) {
        return 'Impossible de joindre le serveur. Vérifiez que les services sont démarrés.';
      }
      if (error.status === 401) {
        return 'Votre session a expiré. Reconnectez-vous.';
      }
      if (error.status === 403) {
        return 'Vous n’avez pas les droits pour cette action.';
      }
      if (error.status === 404) {
        return 'La ressource demandée est introuvable.';
      }
      if (error.status === 409) {
        return 'Conflit avec l’état actuel de la ressource.';
      }
      if (error.status >= 500) {
        return 'Le service est temporairement indisponible. Réessayez dans un instant.';
      }
      return error.message || fallback;
    }
    if (error instanceof Error && error.message.trim()) {
      return error.message;
    }
    if (typeof error === 'string' && error.trim()) {
      return error;
    }
    return fallback;
  }
}
