export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';
export type QuizStatus = 'DRAFT' | 'PUBLISHED';
export type GenerationStatus = 'PENDING' | 'COMPLETED' | 'FAILED';

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ProblemDetails {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  correlationId?: string;
  errors?: Record<string, string>;
}

export interface Course {
  id: string;
  ownerId: string;
  title: string;
  description?: string | null;
  originalFilename: string;
  fileSize: number;
  pageCount: number;
  createdAt: string;
}

export interface QuizSummary {
  id: string;
  courseId: string;
  ownerId: string;
  title: string;
  description?: string | null;
  difficulty: Difficulty;
  status: QuizStatus;
  questionCount: number;
  createdAt: string;
  publishedAt?: string | null;
}

export interface Answer {
  id: string;
  text: string;
  correct: boolean;
  position: number;
}

export interface Question {
  id: string;
  prompt: string;
  explanation?: string | null;
  position: number;
  answers: Answer[];
}

export interface QuizDetail extends QuizSummary {
  questions: Question[];
}

export interface StudentAnswer {
  id: string;
  text: string;
  position: number;
}

export interface StudentQuestion {
  id: string;
  prompt: string;
  position: number;
  answers: StudentAnswer[];
}

export interface StudentQuiz {
  id: string;
  courseId: string;
  title: string;
  description?: string | null;
  difficulty: Difficulty;
  questionCount: number;
  questions: StudentQuestion[];
}

export interface AnswerRequest {
  text: string;
  correct: boolean;
}

export interface QuestionRequest {
  prompt: string;
  explanation?: string | null;
  answers: AnswerRequest[];
}

export interface GenerateQuizRequest {
  difficulty: Difficulty;
  questionCount: number;
}

export interface GenerateQuizResponse {
  jobId: string;
  quizId: string;
  status: GenerationStatus;
}

export interface GenerationJob {
  id: string;
  quizId: string;
  courseId: string;
  status: GenerationStatus;
  difficulty: Difficulty;
  questionCount: number;
  error?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PublicationResponse {
  quizId: string;
  status: string;
  questionCount: number;
  publishedAt?: string | null;
}

export interface QuestionMutationResponse {
  questionId: string;
  quizId: string;
  questionCount: number;
}

export interface AttemptAnswer {
  questionId: string;
  prompt: string;
  position: number;
  selectedAnswerId: string;
  selectedAnswerText: string;
  correctAnswerId: string;
  correctAnswerText: string;
  explanation?: string | null;
  correct: boolean;
}

export interface AttemptDetail {
  id: string;
  quizId: string;
  courseId: string;
  quizOwnerId: string;
  studentId: string;
  quizTitle: string;
  totalQuestions: number;
  correctAnswers: number;
  score: number;
  submittedAt: string;
  answers: AttemptAnswer[];
}

export interface AttemptSummary {
  id: string;
  quizId: string;
  quizTitle: string;
  totalQuestions: number;
  correctAnswers: number;
  score: number;
  submittedAt: string;
}

export interface FailedQuestion {
  questionId: string;
  prompt: string;
  failureCount: number;
  failureRate: number;
}

export interface QuizStatistics {
  quizId: string;
  quizTitle: string;
  attemptCount: number;
  studentCount: number;
  averageScore: number;
  mostFailedQuestions: FailedQuestion[];
}

export interface ExplanationDone {
  provider: string;
  model: string;
  tokenCount: number;
  fallback: boolean;
}

export function difficultyLabel(difficulty: Difficulty | string | null | undefined): string {
  switch (difficulty) {
    case 'EASY':
      return 'Facile';
    case 'HARD':
      return 'Difficile';
    case 'MEDIUM':
      return 'Moyen';
    default:
      return difficulty ?? '—';
  }
}

export function statusLabel(status: QuizStatus | GenerationStatus | string): string {
  switch (status) {
    case 'DRAFT':
      return 'Brouillon';
    case 'PUBLISHED':
      return 'Publié';
    case 'PENDING':
      return 'En cours';
    case 'COMPLETED':
      return 'Terminé';
    case 'FAILED':
      return 'Échoué';
    default:
      return status;
  }
}

export type ProviderMode = 'LOCAL' | 'CLOUD' | 'MOCK';

export interface ProviderSettingsView {
  mode: ProviderMode;
  baseUrl: string;
  model: string;
  hasApiKey: boolean;
  apiKeyLast4: string | null;
  source: string;
  fallbackToMock: boolean;
}

export interface ProviderSettingsRequest {
  mode: ProviderMode;
  baseUrl: string;
  model: string;
  apiKey?: string | null;
  clearApiKey?: boolean;
}

export interface ProviderTestResult {
  ok: boolean;
  message: string;
  latencyMs: number;
  provider: string;
  model: string;
}

export interface LocalModels {
  models: string[];
}

export function providerModeLabel(mode: ProviderMode): string {
  switch (mode) {
    case 'LOCAL':
      return 'Local (Ollama du service)';
    case 'CLOUD':
      return 'Cloud (clé API)';
    case 'MOCK':
      return 'Mock hors-ligne';
  }
}
