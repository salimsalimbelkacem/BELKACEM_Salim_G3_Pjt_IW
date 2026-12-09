# RévisIA

Academic full-stack project: a teacher uploads a PDF course, AI drafts a quiz, the teacher validates it, and students take the published quiz with immediate scoring and streamed AI explanations for failed questions.

## Student information

- Last name: BELKACEM
- First name: Salim
- Group: 3
- Project folder: `BELKACEM_Salim_G3_Pjt_IW`
- Report: `docs/BELKACEM_Salim_G3_Pjt_IW.pdf`

## Deadline note

The course material gives two dates, 1 December 2026 and 8 December 2026. This project treats **8 December 2026** as the working deadline and records the conflict here. No date is hardcoded in the application.

## Core rule

The AI proposes, the teacher decides. No AI-generated question, answer or explanation is visible to students until the teacher has reviewed it and explicitly published the quiz.

## Scope

- Teacher: upload a PDF course, choose difficulty and 5 to 20 questions, receive an immediate acknowledgement, get notified when the draft is ready, review/edit/delete questions and answers, publish the quiz, and consult attempts, average score and most-failed questions.
- Student: browse published quizzes, submit an attempt, receive an immediate score with per-question detail, and request a word-by-word streamed AI explanation for a failed question.
- Roles: `TEACHER`, `STUDENT`.

## Architecture

### Technical services

| Service | Port | Role |
|---|---:|---|
| `config-service` | 8888 | Spring Cloud Config Server, native profile |
| `discovery-service` | 8761 | Eureka service registry |
| `gateway-service` | 8080 | Spring Cloud Gateway, JWT validation, routing, CORS, SSE and WebSocket proxying |

### Business services

| Service | Port | Owned schema | Responsibilities |
|---|---:|---|---|
| `auth-service` | 8081 | `auth` | Users, roles, registration, login, BCrypt passwords, JWT issuance |
| `course-service` | 8082 | `course` | PDF upload/storage, PDFBox text extraction, course metadata, REST and GraphQL |
| `quiz-service` | 8083 | `quiz` | Quiz/question/answer CRUD, generation jobs, review workflow, publication, WebSocket notifications |
| `attempt-service` | 8084 | `attempt` | Attempts, scoring, student history, teacher dashboard aggregates, REST and GraphQL |
| `ai-service` | 8085 HTTP, 9090 gRPC | `ai` | AI provider abstraction, generation worker, streaming explanations, gRPC server, AI audit |

PostgreSQL 16 is shared as one database (`revisia`) with one schema per business service. Services never read another service's schema directly.

### Protocols

| Protocol | Usage | Justification |
|---|---|---|
| REST | Auth, PDF upload, quiz CRUD/edit/publish, attempt submission, job polling, internal reads | Commands, multipart uploads and request/response flows |
| GraphQL | Course browsing, quiz listing/filtering/detail, student history, teacher dashboard | Read-heavy screens with nested data and aggregation |
| gRPC | `quiz-service` to `ai-service` (`GenerateQuiz`); `ai-service` also exposes `ExplainQuestion` | Typed internal service-to-service contracts with deadlines |
| SSE | `ai-service` to Angular explanation streaming, proxied by the gateway | One-way token streaming over HTTP |
| WebSocket | `quiz-service` to Angular draft-ready notifications, proxied by the gateway | Server-initiated push to a teacher |
| RabbitMQ | `quiz.generation.requested`, `quiz.generation.completed`, `quiz.generation.failed` | Decouples slow AI generation from the upload request |

The specified primary generation path is RabbitMQ. When the broker is unavailable, `quiz-service` calls the typed gRPC `GenerateQuiz` fallback synchronously; if that fallback also fails, the request returns `503` and the draft/job transaction is rolled back. SSE is the specified explanation streaming path; `ExplainQuestion` is also exposed over gRPC for synchronous internal use.

### Sync and async flows

```text
Angular -> gateway -> auth / course / quiz / attempt (REST and GraphQL)
Angular -> gateway -> ai-service (SSE)
Angular -> gateway -> quiz-service (WebSocket)

ai-service -> course-service (internal REST, course text)
quiz-service -> course-service (internal REST, course metadata and ownership)
attempt-service -> quiz-service (internal REST, answer key)
ai-service -> attempt-service (internal REST, explanation context and ownership)

quiz-service -> ai-service (gRPC, GenerateQuiz fallback)
ai-service gRPC server -> GenerateQuiz and ExplainQuestion (internal contract)

quiz-service -> RabbitMQ -> ai-service (quiz.generation.requested)
ai-service -> RabbitMQ -> quiz-service (quiz.generation.completed / failed)
```

### Auth flow

1. Student registers. Passwords are BCrypt-hashed. Teacher accounts are seeded, preventing self-service role escalation.
2. Login returns a stateless HS256 JWT containing user id, email, role, first name, last name, issue time and expiry.
3. Angular stores the token in `localStorage` and attaches it with an HTTP interceptor.
4. The gateway validates signature and expiry, strips spoofed identity headers, and propagates `X-User-Id`, `X-User-Role`, `X-User-Email`, `X-User-Name` and `X-Gateway-Secret`.
5. Business services authenticate from those headers with Spring Security and enforce roles with `@PreAuthorize`. Internal endpoints require `X-Internal-Secret` and are not routed by the gateway.
6. WebSocket authentication uses a short-lived token in the query string because the browser WebSocket API cannot set headers. SSE uses `fetch` streaming with the normal `Authorization` header instead of `EventSource`.

### AI flow

1. `POST /api/courses/{courseId}/generate-quiz` validates the course and ownership, creates a draft quiz and a `PENDING` generation job, publishes `quiz.generation.requested`, and returns `202` with the job id.
2. `ai-service` consumes the event, fetches the course text from `course-service`, truncates it to `AI_MAX_COURSE_CHARS`, calls the configured provider, validates the strict JSON schema (5 to 20 questions, 2 to 6 unique answers, exactly one correct answer), and retries transient OpenAI failures up to `AI_RETRY_MAX_ATTEMPTS`.
3. If OpenAI remains unavailable and `AI_FALLBACK_TO_MOCK=true`, the deterministic mock provider extracts cloze questions from the course text. The provider used for every attempt is recorded in `ai.ai_audits`.
4. `ai-service` publishes `quiz.generation.completed` with the questions, or `quiz.generation.failed` with a sanitized reason.
5. `quiz-service` consumes the result, persists the draft questions, updates the job, and pushes a WebSocket notification to the teacher.
6. If RabbitMQ publishing fails, `quiz-service` calls `GenerateQuiz` over gRPC, applies the generated questions in the same transaction, and returns `202` with status `COMPLETED`. If gRPC also fails, the request returns `503` and rolls back.
7. The teacher reviews, edits or deletes questions and publishes. Published quizzes are immutable.
8. For a failed question, Angular streams tokens from `ai-service` through the gateway. `ai-service` validates attempt ownership and failed-question status through `attempt-service` before calling the provider. Every explanation is audited.

## Version matrix

| Component | Version |
|---|---|
| Java | 21 |
| Spring Boot | 3.3.5 |
| Spring Cloud | 2023.0.3 |
| PostgreSQL | 16 |
| RabbitMQ | 3.13 |
| JJWT | 0.12.7 |
| springdoc OpenAPI | 2.6.0 |
| gRPC | 1.63.0 |
| Protocol Buffers | 3.25.3 |
| Angular | 22 |
| Angular Material | 22 |
| Node | 22 LTS |
| Maven | 3.9.x |

Additional libraries are pinned in the backend parent POM and the Angular `package.json`.

## Repository layout

```text
BELKACEM_Salim_G3_Pjt_IW/
├── README.md
├── .gitignore
├── .env.example
├── docker-compose.yml
├── docs/
│   ├── BELKACEM_Salim_G3_Pjt_IW.pdf
│   ├── contracts/
│   └── e2e/
├── backend/
│   ├── pom.xml
│   ├── config-service/
│   ├── discovery-service/
│   ├── gateway-service/
│   ├── auth-service/
│   ├── course-service/
│   ├── quiz-service/
│   ├── attempt-service/
│   ├── ai-contracts/
│   └── ai-service/
└── frontend/
    └── revisia-frontend/
```

## How to run

### Prerequisites

- Docker Engine with Docker Compose v2
- At least 6 GB of free RAM recommended for the full stack
- Optional: an OpenAI API key for real AI generation; without a key the application can use the mock provider

### Full stack

```bash
docker compose up --build
```

After startup:

| Endpoint | URL |
|---|---|
| Angular application | http://localhost:4200 |
| API gateway | http://localhost:8080 |
| Eureka dashboard | http://localhost:8761 |
| Config server | http://localhost:8888 |
| RabbitMQ management | http://localhost:15672 |
| PostgreSQL | `localhost:5432` |

RabbitMQ management credentials are `revisia` / `revisia`.

### Current delivery stage

Stage 5 delivers the infrastructure, all backend business services and the Angular application. The backend includes `auth-service`, `course-service`, `quiz-service`, `attempt-service` and `ai-service`, with the RabbitMQ generation worker, the gRPC `GenerateQuiz` fallback, provider abstraction with OpenAI and mock implementations, streamed failed-question explanations and AI audit. The Angular app uses standalone components, signals, Angular Material, lazy-loaded role-guarded routes, typed REST/GraphQL clients, SSE streaming explanations and WebSocket draft notifications. Docker Compose starts PostgreSQL, RabbitMQ, config-service, discovery-service, gateway-service, all business services and the frontend (nginx on `http://localhost:4200`).

All business services, including `ai-service`, are internal: Compose publishes only the frontend, gateway, config server, discovery server and infrastructure ports. gRPC port `9090` is internal to the Compose network. Browser traffic goes to the Angular app at `http://localhost:4200`; nginx proxies `/api`, `/graphql` and `/ws` to the gateway, and in local development the Angular dev-server proxy (`proxy.conf.json`) does the same to `http://localhost:8080`. Generated contracts are stored in `docs/contracts/` as `auth-openapi.yaml`, `auth-openapi.json`, `course-openapi.yaml`, `course-openapi.json`, `course.graphql`, `quiz-openapi.yaml`, `quiz-openapi.json`, `quiz.graphql`, `attempt-openapi.yaml`, `attempt-openapi.json`, `attempt.graphql`, `ai-openapi.yaml`, `ai-openapi.json` and `ai-service.proto`.


### Frontend (Angular)

The Angular 22 application lives in `frontend/revisia-frontend/`. It uses standalone components, signals, Angular Material, lazy-loaded routes and role guards. Key screens map to the required components: `LoginComponent`, `TeacherCourseUploadComponent`, `QuizEditorComponent`, `QuizPlayerComponent`, `AttemptResultComponent` (with streaming AI explanations), `TeacherDashboardComponent` and `StudentQuizListComponent`, plus register, teacher quizzes/statistics, course detail and student history screens.

Run only the frontend against an already-running backend stack:

```bash
cd frontend/revisia-frontend
npm install
npm start
```

`npm start` uses `proxy.conf.json` to forward `/api`, `/graphql` and `/ws` to the gateway on `http://localhost:8080`. JWTs are stored in `localStorage` (see Security notes). AI explanations are consumed with `fetch` streaming because `EventSource` cannot send the `Authorization` header. The UI follows a token-based design system (`src/styles.scss`): one warm accent hue, light/dark themes (system default, persisted toggle in the shell, token pairs verified ≥ 4.5:1 in both themes), Source Sans 3 + Fraunces type, tables for structured data, and no decorative gradients/hero imagery inside the app (the SVG asset is used only as the favicon).

Frontend tests (Vitest):

```bash
cd frontend/revisia-frontend
npm test
```

### Auth API

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/auth/register` | Public | Register a student account; the role is forced to `STUDENT` |
| `POST` | `/api/auth/login` | Public | Verify BCrypt credentials and return an HS256 JWT |
| `GET` | `/api/auth/me` | Bearer JWT via gateway | Return the authenticated user profile |
| `GET` | `/internal/users?role=STUDENT` | `X-Internal-Secret` | Internal user lookup for other services |
| `GET` | `/internal/users/{id}` | `X-Internal-Secret` | Internal user lookup by id |

The gateway does not route `/internal/**`. Internal endpoints are reachable only inside the Compose network.

Example login through the gateway:

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"teacher1@revisia.local","password":"Teacher123!"}'
```

The JWT carries `sub` (user id), `email`, `role`, `firstName`, `lastName`, `iat` and `exp`. The gateway validates it and propagates the identity headers to business services.

Errors are returned as RFC 7807 `application/problem+json` responses. Domain and validation errors include a `correlationId` that matches the `X-Correlation-Id` response header and the service logs.

### Course API

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/courses` | Teacher JWT via gateway | Upload a PDF course as `multipart/form-data` with `title`, optional `description` and `file` |
| `GET` | `/api/courses/{id}` | Bearer JWT via gateway | Return course metadata; extracted text and storage keys are never exposed |
| `POST` | `/graphql/courses` | Bearer JWT via gateway | GraphQL queries `courses`, `course` and teacher-only `myCourses` |
| `GET` | `/internal/courses/{id}/metadata` | `X-Internal-Secret` | Internal course metadata for quiz-service |
| `GET` | `/internal/courses/{id}/text` | `X-Internal-Secret` | Internal extracted text for ai-service |

Example upload through the gateway:

```bash
curl -X POST http://localhost:8080/api/courses \
  -H "Authorization: Bearer $TOKEN" \
  -F 'title=Introduction aux réseaux' \
  -F 'description=Réseaux et protocoles' \
  -F 'file=@course.pdf;type=application/pdf'
```

Uploads are limited to 10 MB, 100 pages and 200,000 extracted characters. The service checks the PDF content type, the `%PDF-` magic bytes and that the PDF contains extractable text. Files are stored under `COURSE_STORAGE_ROOT` with generated UUID filenames, outside the web root. The default local path is `./data/courses`; Compose uses the `course-storage` volume at `/var/lib/revisia/courses`.

Example GraphQL query through the gateway:

```bash
curl -X POST http://localhost:8080/graphql/courses \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"query { courses(search: \"réseaux\", page: 0, size: 10) { content { id title pageCount } totalElements } }"}'
```

`myCourses` requires the `TEACHER` role and returns only the authenticated teacher's courses. `courses` and `course` are available to any authenticated user.

### Quiz API

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/courses/{courseId}/generate-quiz` | Teacher JWT via gateway | Verify course ownership, create a draft quiz and a `PENDING` job, publish `quiz.generation.requested`, return `202` |
| `GET` | `/api/quizzes/{quizId}` | Teacher JWT via gateway | Return the teacher's quiz with questions and answers |
| `PATCH` | `/api/quizzes/{quizId}` | Teacher JWT via gateway | Update the title and description of a draft |
| `POST` | `/api/quizzes/{quizId}/questions` | Teacher JWT via gateway | Append a question to a draft |
| `PUT` | `/api/quizzes/{quizId}/questions/{questionId}` | Teacher JWT via gateway | Replace a question and its answers |
| `DELETE` | `/api/quizzes/{quizId}/questions/{questionId}` | Teacher JWT via gateway | Delete a question from a draft |
| `POST` | `/api/quizzes/{quizId}/publish` | Teacher JWT via gateway | Validate the draft and publish it; publishing is idempotent |
| `DELETE` | `/api/quizzes/{quizId}` | Teacher JWT via gateway | Delete a draft quiz |
| `GET` | `/api/quiz-jobs/{jobId}` | Teacher JWT via gateway | Poll a generation job |
| `POST` | `/graphql/quizzes` | Bearer JWT via gateway | GraphQL queries `publishedQuizzes`, `myQuizzes`, `publishedQuiz`, `myQuiz` and `generationJob` |
| `GET` | `/internal/quizzes/{quizId}/answer-key` | `X-Internal-Secret` | Internal published answer key for attempt-service |
| `WS` | `/ws/notifications?token=...` | Teacher JWT via gateway | Push generation completion or failure notifications |

Drafts are editable but cannot be published until they contain exactly the requested number of questions, each with 2 to 6 unique answers and exactly one correct answer. Published quizzes are immutable. Student-facing GraphQL intentionally omits correct flags and explanations.

Example GraphQL query through the gateway:

```bash
curl -X POST http://localhost:8080/graphql/quizzes \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"query { publishedQuizzes(page: 0, size: 10, search: \"réseaux\") { content { id title difficulty questionCount } totalElements } }"}'
```

The WebSocket sends messages after the database transaction commits:

```json
{
  "type": "QUIZ_GENERATION_COMPLETED",
  "jobId": "uuid",
  "quizId": "uuid",
  "status": "COMPLETED",
  "message": "Quiz draft generated",
  "timestamp": "2026-12-09T08:00:00Z"
}
```

If RabbitMQ is unavailable, `quiz-service` attempts the gRPC `GenerateQuiz` fallback. A successful fallback returns `202` with status `COMPLETED`; if the AI service is also unreachable, the request returns `503` and the draft/job transaction is rolled back.

### AI API

| Method | Path | Access | Purpose |
|---|---|---|---|
| `GET` | `/api/ai/attempts/{attemptId}/questions/{questionId}/explanation` | Owning student JWT via gateway | Stream an AI explanation for a failed question as Server-Sent Events |
| `gRPC` | `revisia.ai.v1.AiService/GenerateQuiz` | Internal network only | Typed generation fallback used when RabbitMQ publishing fails |
| `gRPC` | `revisia.ai.v1.AiService/ExplainQuestion` | Internal network only | Synchronous explanation fallback with the same attempt ownership checks |

The SSE response emits `token` events while the explanation is generated and ends with a `done` event:

```text
event:token
data:La 

event:token
data:réponse 

event:done
data:{"provider":"mock","model":"revisia-mock-v1","tokenCount":38,"fallback":false}
```

Errors before streaming use the standard Problem Details format (`400`, `401`, `403`, `404`, `409`, `502`, `503`). An error after streaming starts is emitted as an `error` SSE event. Correct answers return `409`; wrong students get `404`; teachers get `403`; malformed UUIDs get `400`.

Example explanation stream through the gateway:

```bash
curl -N http://localhost:8080/api/ai/attempts/$ATTEMPT_ID/questions/$QUESTION_ID/explanation \
  -H "Authorization: Bearer $STUDENT_TOKEN"
```

Provider selection is controlled by `AI_PROVIDER` (`openai` or `mock`). OpenAI transient failures (`429`, `5xx`, connection errors) are retried with linear backoff; after exhaustion, or when no key is configured, the mock provider is used if `AI_FALLBACK_TO_MOCK=true`. The mock provider is deterministic and extracts cloze questions from the course text, so the whole flow works offline. Provider, model, status (`SUCCESS`, `FALLBACK`, `FAILED`), question/token counts, latency and a sanitized error are persisted in `ai.ai_audits` without storing prompts or student answers.

The gRPC contract is generated from `backend/ai-contracts/src/main/proto/ai_service.proto`; a copy is kept in `docs/contracts/ai-service.proto`.

### Attempt API

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/attempts` | Student JWT via gateway | Submit all answers for a published quiz and receive the immediate scored result |
| `GET` | `/api/attempts/{attemptId}` | Owning student or quiz owner via gateway | Return the scored attempt with per-question detail |
| `GET` | `/api/attempts/quizzes/{quizId}/statistics` | Quiz owner via gateway | Return attempt count, student count, average score and most-failed questions |
| `POST` | `/graphql/attempts` | Bearer JWT via gateway | GraphQL queries `myAttempts`, `attempt`, `quizAttempts` (teacher owner) and `quizStatistics` (teacher owner) |
| `GET` | `/internal/attempts/{attemptId}/questions/{questionId}/context?studentId=...` | `X-Internal-Secret` | Internal failed-question context used by ai-service for streamed explanations |

Multiple attempts per student and quiz are allowed. Every attempt snapshots the quiz title, question prompts, selected and correct answer text, and explanation, so later history is independent of subsequent quiz edits. The score is a percentage from `0.00` to `100.00`; the response also includes the number of correct answers and total questions. Students see only their own attempts and never see answer keys before submitting. Teachers see attempts only for quizzes they own. The internal context endpoint validates the student id and rejects correct questions with `409`.

Example submission through the gateway:

```bash
curl -X POST http://localhost:8080/api/attempts \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"quizId":"b8290686-934e-3a58-bac0-ed8e6bd81692","answers":[{"questionId":"00713b02-2c43-36ec-8fe0-3dba087fcf99","answerId":"d5ba0fc9-1797-313b-9f86-da28fbabd17b"},{"questionId":"77607b15-3d23-3abd-9796-acf2ef86e1e4","answerId":"a62613ff-f39d-30e4-9007-d585a1110dec"},{"questionId":"4c95f554-fad7-37c0-9c25-e7b88b91d871","answerId":"549956fe-0e6e-34c7-b4b1-a7260ffb13a4"},{"questionId":"d32cbd43-326c-38ed-8635-c3ccf7ec5381","answerId":"2e58957f-66b2-397d-9cdb-777b5cbedc9d"},{"questionId":"89411aa4-daf7-30f3-9c95-9cbfcf0b7fb5","answerId":"4fcb8e73-bc9a-33d5-b119-c4c881fe88e1"}]}'
```

Example student GraphQL query through the gateway:

```bash
curl -X POST http://localhost:8080/graphql/attempts \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"query { myAttempts(page: 0, size: 10) { content { id quizTitle score correctAnswers totalQuestions submittedAt } totalElements } }"}'
```

`quizAttempts` and `quizStatistics` require the `TEACHER` role and quiz ownership. `attempt` is restricted to the attempting student or the quiz owner.

### Tests

```bash
cd backend
mvn test

cd ../frontend/revisia-frontend
npm test
```

The backend suite contains 74 tests and the frontend suite contains 13 tests. The auth-service tests cover registration, duplicate detection, login, JWT claims and role filtering. The course-service tests cover PDF extraction limits, upload validation, metadata normalization, storage cleanup and internal text reads. The quiz-service tests cover answer validation, publication rules, ownership checks, generated-result persistence, idempotent completion, Rabbit listener error handling and the synchronous gRPC fallback. The attempt-service tests cover scoring, duplicate and missing answer rejection, published-only submission, student/teacher ownership, teacher statistics and internal explanation-context authorization. The ai-service tests cover OpenAI request/stream parsing, strict output validation, mock generation, provider retry/fallback, generation orchestration, sanitized failures, explanation auditing and correct-question rejection.

### End-to-end checks

A Bruno collection covering every scenario (auth, course upload, generation, quiz review/publish, attempts, statistics, SSE explanations, security negatives and a manual WebSocket check) lives in `docs/e2e/revisia-bruno/`; see `docs/e2e/README.md` for how to run it. Presentation/demo extension points, the fastest live features to add, and the documented patterns are gathered in `docs/live-test-readiness.md`.

### Environment variables

Copy `.env.example` to `.env` and adjust values. The main variables are:

| Variable | Purpose |
|---|---|
| `JWT_SECRET` | Shared JWT signing secret, at least 32 bytes |
| `JWT_EXPIRATION` | JWT lifetime, default `8h` |
| `INTERNAL_SECRET` | Secret for internal service-to-service endpoints and gateway identity headers |
| `OPENAI_API_KEY` | OpenAI key, never committed |
| `AI_PROVIDER` | `openai` or `mock` |
| `AI_FALLBACK_TO_MOCK` | Fall back to the mock provider if OpenAI is unavailable |
| `AI_MODEL` | OpenAI chat model, default `gpt-4o-mini` |
| `AI_MAX_COURSE_CHARS` | Maximum course characters sent to the provider, default `120000` |
| `AI_RETRY_MAX_ATTEMPTS` | OpenAI attempts before fallback, default `3` |
| `AI_GRPC_ENABLED` | Enable the ai-service gRPC server and quiz fallback client, default `true` |
| `AI_GRPC_PORT` | ai-service gRPC port, default `9090` |
| `AI_GRPC_HOST` | Host used by quiz-service for the gRPC fallback, default `localhost` in local runs and `ai-service` in Compose |
| `AI_GRPC_DEADLINE_SECONDS` | Quiz gRPC fallback deadline, default `120` |
| `AI_SSE_TIMEOUT_MS` | SSE timeout, default `120000` |
| `SEED_ENABLED` | Enable per-service seed data |
| `COURSE_STORAGE_ROOT` | Directory for uploaded and seeded course PDFs |
| `RABBITMQ_HOST` | RabbitMQ host, default `localhost` |
| `RABBITMQ_PORT` | RabbitMQ AMQP port, default `5672` |
| `RABBITMQ_USERNAME` | RabbitMQ username, default `revisia` |
| `RABBITMQ_PASSWORD` | RabbitMQ password, default `revisia` |
| `RABBIT_LISTENERS_ENABLED` | Start quiz result and AI generation listeners, default `true` |

If `AI_PROVIDER=openai` and no key is present, the AI service falls back to the mock provider when `AI_FALLBACK_TO_MOCK=true`. Set `AI_PROVIDER=mock` to force deterministic local generation.

## Default credentials

The auth-service seeder creates the following accounts:

| Role | Email | Password |
|---|---|---|
| Teacher | `teacher1@revisia.local` | `Teacher123!` |
| Teacher | `teacher2@revisia.local` | `Teacher123!` |
| Teacher | `teacher3@revisia.local` | `Teacher123!` |
| Student | `student1@revisia.local` | `Student123!` |
| Student | `student2@revisia.local` to `student30@revisia.local` | `Student123!` |

These accounts are created when the auth-service starts with `SEED_ENABLED=true`.

## Seed data

- 3 teachers and 30 students (delivered in auth-service)
- 10 courses with generated PDF files and extracted text (delivered in course-service)
- 10 quizzes across EASY, MEDIUM and HARD, with 7 published and 3 draft examples, each containing 5 questions (delivered in quiz-service)
- 60 attempts across the 7 published quizzes and 30 students, with realistic score distributions (delivered in attempt-service)

Seeders are idempotent and gated by `app.seed.enabled` (`SEED_ENABLED`). The auth seed uses deterministic UUIDs:

```text
UUID.nameUUIDFromBytes(("revisia:" + entity + ":" + index).getBytes(UTF_8))
```

Examples: `revisia:teacher:1`, `revisia:student:1`, `revisia:course:1`, `revisia:quiz:1` and `revisia:attempt:1`. Later services reproduce the same ids for cross-service references without shared database access.

## Security notes

- Stateless JWT, BCrypt passwords, gateway signature/expiry validation, downstream role checks.
- Internal endpoints are not exposed by the gateway and require an internal secret.
- PDF uploads are validated by content type, PDF magic bytes and size, stored outside the web root with generated filenames.
- OpenAI prompts delimit course text and AI output is schema-validated before persistence.
- AI providers never receive a student's answer key or quiz edit rights. Explanation context is limited to the owning student and failed questions, and audit rows store no prompts or answers.
- Internal gRPC is not exposed by Compose; it is reachable only on the Docker network.
- Angular uses `localStorage` for the JWT. This is acceptable for the academic scope because it keeps the API stateless, but any XSS can read the token. Mitigations: Angular output sanitization, no third-party scripts, strict nginx CSP, and short token lifetime. CSRF is not applicable while the token is sent explicitly in the `Authorization` header rather than as an automatic cookie. If cookie storage is introduced later, CSRF protection must be added.
- WebSocket tokens are passed in the query string because browser APIs cannot set WS headers. Keep the token lifetime short and use TLS in deployment.
- Change `JWT_SECRET` and `INTERNAL_SECRET` outside local development.

## Report

The project report is at `docs/BELKACEM_Salim_G3_Pjt_IW.pdf` (architecture, protocols, flows, security, seed data, tests and run instructions).

## Troubleshooting

- If a service cannot reach the config server, check `http://localhost:8888/actuator/health` and the `CONFIG_SERVER_URL` environment variable.
- If the gateway returns 503, the target service is not registered in Eureka yet.
- If the gateway returns 401 on a public endpoint, verify the auth route whitelist in `gateway-service.yml`.
- If `/api/auth/me` returns 401 through the gateway while login works, ensure `JWT_SECRET` and `INTERNAL_SECRET` are identical for gateway-service and auth-service, and that the auth-service is registered in Eureka.
- If auth-service fails at startup with a Flyway or schema error, verify that the PostgreSQL user can create the `auth` schema and run the `V1__create_users.sql` migration.
- If course-service fails at startup with a Flyway or schema error, verify that the PostgreSQL user can create the `course` schema and run the `V1__create_courses.sql` migration.
- If course upload returns 413, check the 10 MB limit in `app.course.max-file-size` and `spring.servlet.multipart.max-file-size`.
- If course upload returns 400 for a valid PDF, ensure the text layer is extractable and the PDF is not password-protected.
- If quiz generation returns 503, RabbitMQ publishing and the gRPC `GenerateQuiz` fallback both failed. Verify RabbitMQ, ai-service registration in Eureka, `AI_GRPC_HOST`/`AI_GRPC_PORT` and the ai-service log.
- If AI generation falls back unexpectedly, check `ai.ai_audits` for status `FALLBACK` and the sanitized provider error. Set `AI_PROVIDER=mock` for a deterministic offline demo.
- If ai-service is DOWN because RabbitMQ is unavailable while only explanations are needed, set `RABBIT_LISTENERS_ENABLED=false` and `MANAGEMENT_HEALTH_RABBIT_ENABLED=false` locally.
- If quiz-service is DOWN because RabbitMQ is unavailable while only quiz editing is needed, set `MANAGEMENT_HEALTH_RABBIT_ENABLED=false` locally.
- If a quiz cannot be published, ensure the question count matches the generated job count and every question has one correct answer.
- If attempt submission returns `503`, verify that quiz-service is registered in Eureka and that its internal answer-key endpoint is healthy.
- If attempt-service fails during seed startup, start quiz-service first; the seeder retries the internal answer-key reads for about one minute, then fails startup rather than persist incomplete attempts.
- If the internal explanation context returns `409`, the selected answer was correct; explanations are available only for failed questions.
- If the Angular app loads but API calls fail, check that the backend stack is running and that the dev proxy target `http://localhost:8080` (or nginx `gateway-service:8080` in Docker) is reachable.
- If streamed explanations hang in Docker, verify nginx has buffering disabled for `/api/` (already configured in `frontend/revisia-frontend/nginx.conf`).
- If OpenAI calls fail, check the API key and set `AI_PROVIDER=mock` for an offline demo.
- If the explanation stream returns `502`, the provider failed after retries. Check the ai-service log and the latest `ai.ai_audits` row.
- If the explanation stream ends with an SSE `error` event, the gateway/proxy may have closed the connection or the provider failed mid-stream; clients should let the user retry.
- If gRPC port `9090` is already in use locally, set `AI_GRPC_PORT` consistently for ai-service and quiz-service (or disable the fallback with `AI_GRPC_ENABLED=false`).
