import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import {
  Difficulty,
  GenerateQuizRequest,
  GenerateQuizResponse,
  GenerationJob,
  PageResponse,
  PublicationResponse,
  QuestionMutationResponse,
  QuestionRequest,
  QuizDetail,
  QuizStatus,
  QuizSummary,
  StudentQuiz,
} from './api.models';
import { apiUrl } from './api-config';
import { GRAPHQL_ENDPOINTS, GraphqlService } from './graphql.service';

const SUMMARY_FIELDS = `
  id courseId ownerId title description difficulty status questionCount createdAt publishedAt
`;

@Injectable({ providedIn: 'root' })
export class QuizApiService {
  private readonly http = inject(HttpClient);
  private readonly graphql = inject(GraphqlService);

  myQuizzes(page = 0, size = 20, status?: QuizStatus | null): Observable<PageResponse<QuizSummary>> {
    return this.graphql
      .query<{ myQuizzes: PageResponse<QuizSummary> }>(
        GRAPHQL_ENDPOINTS.quizzes,
        `query MyQuizzes($page: Int!, $size: Int!, $status: QuizStatus) {
          myQuizzes(page: $page, size: $size, status: $status) {
            content { ${SUMMARY_FIELDS} }
            page size totalElements totalPages
          }
        }`,
        { page, size, status: status ?? null },
      )
      .pipe(map((data) => data.myQuizzes));
  }

  publishedQuizzes(
    page = 0,
    size = 20,
    search?: string | null,
    difficulty?: Difficulty | null,
  ): Observable<PageResponse<QuizSummary>> {
    return this.graphql
      .query<{ publishedQuizzes: PageResponse<QuizSummary> }>(
        GRAPHQL_ENDPOINTS.quizzes,
        `query PublishedQuizzes($page: Int!, $size: Int!, $search: String, $difficulty: Difficulty) {
          publishedQuizzes(page: $page, size: $size, search: $search, difficulty: $difficulty) {
            content { ${SUMMARY_FIELDS} }
            page size totalElements totalPages
          }
        }`,
        { page, size, search: search || null, difficulty: difficulty ?? null },
      )
      .pipe(map((data) => data.publishedQuizzes));
  }

  publishedQuiz(id: string): Observable<StudentQuiz | null> {
    return this.graphql
      .query<{ publishedQuiz: StudentQuiz | null }>(
        GRAPHQL_ENDPOINTS.quizzes,
        `query PublishedQuiz($id: ID!) {
          publishedQuiz(id: $id) {
            id courseId title description difficulty questionCount
            questions {
              id prompt position
              answers { id text position }
            }
          }
        }`,
        { id },
      )
      .pipe(map((data) => data.publishedQuiz));
  }

  getQuiz(id: string): Observable<QuizDetail> {
    return this.http.get<QuizDetail>(apiUrl(`/api/quizzes/${id}`));
  }

  generateQuiz(courseId: string, request: GenerateQuizRequest): Observable<GenerateQuizResponse> {
    return this.http.post<GenerateQuizResponse>(apiUrl(`/api/courses/${courseId}/generate-quiz`), request);
  }

  getGenerationJob(jobId: string): Observable<GenerationJob> {
    return this.http.get<GenerationJob>(apiUrl(`/api/quiz-jobs/${jobId}`));
  }

  updateQuiz(quizId: string, title: string, description?: string | null): Observable<QuizSummary> {
    return this.http.patch<QuizSummary>(apiUrl(`/api/quizzes/${quizId}`), {
      title,
      description: description ?? null,
    });
  }

  addQuestion(quizId: string, request: QuestionRequest): Observable<QuestionMutationResponse> {
    return this.http.post<QuestionMutationResponse>(apiUrl(`/api/quizzes/${quizId}/questions`), request);
  }

  updateQuestion(
    quizId: string,
    questionId: string,
    request: QuestionRequest,
  ): Observable<QuestionMutationResponse> {
    return this.http.put<QuestionMutationResponse>(
      apiUrl(`/api/quizzes/${quizId}/questions/${questionId}`),
      request,
    );
  }

  deleteQuestion(quizId: string, questionId: string): Observable<QuestionMutationResponse> {
    return this.http.delete<QuestionMutationResponse>(
      apiUrl(`/api/quizzes/${quizId}/questions/${questionId}`),
    );
  }

  publishQuiz(quizId: string): Observable<PublicationResponse> {
    return this.http.post<PublicationResponse>(apiUrl(`/api/quizzes/${quizId}/publish`), {});
  }

  deleteQuiz(quizId: string): Observable<void> {
    return this.http.delete<void>(apiUrl(`/api/quizzes/${quizId}`));
  }
}
