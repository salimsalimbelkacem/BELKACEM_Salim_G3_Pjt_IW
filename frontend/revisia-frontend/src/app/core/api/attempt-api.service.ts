import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { AttemptDetail, AttemptSummary, PageResponse, QuizStatistics } from './api.models';
import { apiUrl } from './api-config';
import { GRAPHQL_ENDPOINTS, GraphqlService } from './graphql.service';

export interface AttemptSubmission {
  quizId: string;
  answers: Array<{ questionId: string; answerId: string }>;
}

const SUMMARY_FIELDS = `
  id quizId quizTitle totalQuestions correctAnswers score submittedAt
`;

@Injectable({ providedIn: 'root' })
export class AttemptApiService {
  private readonly http = inject(HttpClient);
  private readonly graphql = inject(GraphqlService);

  submit(submission: AttemptSubmission): Observable<AttemptDetail> {
    return this.http.post<AttemptDetail>(apiUrl('/api/attempts'), submission);
  }

  getAttempt(attemptId: string): Observable<AttemptDetail> {
    return this.http.get<AttemptDetail>(apiUrl(`/api/attempts/${attemptId}`));
  }

  statistics(quizId: string): Observable<QuizStatistics> {
    return this.http.get<QuizStatistics>(apiUrl(`/api/attempts/quizzes/${quizId}/statistics`));
  }

  myAttempts(page = 0, size = 20): Observable<PageResponse<AttemptSummary>> {
    return this.graphql
      .query<{ myAttempts: PageResponse<AttemptSummary> }>(
        GRAPHQL_ENDPOINTS.attempts,
        `query MyAttempts($page: Int!, $size: Int!) {
          myAttempts(page: $page, size: $size) {
            content { ${SUMMARY_FIELDS} }
            page size totalElements totalPages
          }
        }`,
        { page, size },
      )
      .pipe(map((data) => data.myAttempts));
  }

  quizAttempts(quizId: string, page = 0, size = 20): Observable<PageResponse<AttemptSummary>> {
    return this.graphql
      .query<{ quizAttempts: PageResponse<AttemptSummary> }>(
        GRAPHQL_ENDPOINTS.attempts,
        `query QuizAttempts($quizId: ID!, $page: Int!, $size: Int!) {
          quizAttempts(quizId: $quizId, page: $page, size: $size) {
            content { ${SUMMARY_FIELDS} }
            page size totalElements totalPages
          }
        }`,
        { quizId, page, size },
      )
      .pipe(map((data) => data.quizAttempts));
  }
}
