import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { apiUrl } from './api-config';

export const GRAPHQL_ENDPOINTS = {
  courses: apiUrl('/graphql/courses'),
  quizzes: apiUrl('/graphql/quizzes'),
  attempts: apiUrl('/graphql/attempts'),
} as const;

interface GraphqlError {
  message: string;
}

interface GraphqlResponse<T> {
  data?: T;
  errors?: GraphqlError[];
}

export class GraphqlRequestError extends Error {
  readonly errors: GraphqlError[];

  constructor(errors: GraphqlError[]) {
    super(errors.map((error) => error.message).join(' ') || 'La requête GraphQL a échoué.');
    this.name = 'GraphqlRequestError';
    this.errors = errors;
  }
}

@Injectable({ providedIn: 'root' })
export class GraphqlService {
  private readonly http = inject(HttpClient);

  query<T>(endpoint: string, query: string, variables: Record<string, unknown> = {}): Observable<T> {
    return this.http.post<GraphqlResponse<T>>(endpoint, { query, variables }).pipe(
      map((response) => {
        if (response.errors && response.errors.length > 0) {
          throw new GraphqlRequestError(response.errors);
        }
        if (!response.data) {
          throw new Error('Réponse GraphQL vide.');
        }
        return response.data;
      }),
    );
  }
}
