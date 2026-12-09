# RévisIA — Live-test readiness

Everything needed to demo, extend or debug RévisIA live, in one page.

## Run it

```bash
docker compose up --build        # full stack, frontend on http://localhost:4200
# or, services already running locally:
cd frontend/revisia-frontend && npm start   # dev server + proxy to gateway :8080
```

Seeded accounts: `teacher1@revisia.local` / `Teacher123!`, `student1@revisia.local` / `Student123!` (30 students, 3 teachers, 10 courses, 10 quizzes, 60 attempts seeded).

Offline demo without any cloud key: the in-stack Ollama service with an operator-pulled model (teachers select it under **Moteur IA**), or `AI_PROVIDER=mock` for the fully deterministic generator. Operators pre-pull models with `docker compose exec ollama ollama pull qwen2.5:3b-instruct`; teachers can only select already-downloaded local models, or paste their own cloud API key (encrypted server-side, never shown back). With RabbitMQ down, generation automatically uses the synchronous gRPC fallback and still returns `202 COMPLETED`.

## Demo script (5 minutes)

1. Login as teacher → **Cours** → import `docs/e2e/sample-course.pdf`.
2. Open the course → **Générer un quiz** (difficulty + count) → watch the job complete / WebSocket snackbar. The panel labels the current engine; change it anytime under **Moteur IA**.
3. **Relire** the draft in the quiz editor → tweak a question → **Publier**.
4. Logout, login as student → catalogue → answer the new quiz (or a seeded one) → submit.
5. On a wrong answer, **Expliquer avec l’IA** → tokens stream word by word; the `done` event names the provider/model.
6. Back as teacher → quiz **Statistiques**: attempts, average, most-failed questions.

## Extension points (where to add features live)

| Want to add… | Touch exactly these files |
|---|---|
| A new AI provider/model | `backend/ai-service/.../provider/` (implement `AiProvider`, register in `AiProviderRouter`); config only via `AI_PROVIDER`/`AI_MODEL` |
| A new quiz-generation rule | `QuizQuestionValidator` + `QuestionOutputValidator` (backend) and the editor validators in `question-editor-dialog.component.ts` — keep both sides aligned |
| A new read query/screen | GraphQL schema + resolver in the owning service, contract copy in `docs/contracts/`, typed call in `frontend/.../core/api/*-api.service.ts`, page under `features/` |
| A new notification type | `QuizNotification` factory + publish point in quiz-service; consume in `websocket.service.ts` + `shell.component.ts` |
| A new role-restricted page | Route in `app.routes.ts` with `roleGuard(...)`, nav item in `shell.component.ts`, `@PreAuthorize` on the backend endpoint |
| Audit/traceability | `ai.ai_audits` via `AiAuditService` (no prompts/answers stored); add columns with a new Flyway migration |

## Easiest features to add under pressure

1. **Quiz favourites / bookmarks (student)** — frontend-only signal + `localStorage`, no backend change.
2. **Copy-link / share a published quiz** — frontend-only (`navigator.clipboard` on `/student/quizzes/:id`).
3. **Print/export attempt result** — frontend-only button (`window.print()`) on `AttemptResultComponent`.
4. **Extra difficulty label / colour** — one entry in `difficultyLabel()` + a CSS pill class.
5. **Manual “regenerate this question”** — reuse the existing editor dialog inside `QuizEditorComponent`; backend `PUT` already supports it.

## Documented patterns (copy these)

- **Errors:** `ProblemDetails` (RFC 7807) everywhere; frontend shows `detail`/`title` via `NotificationService`. GraphQL errors throw `GraphqlRequestError`.
- **Pagination:** `{ content, page, size, totalElements, totalPages }` on GraphQL lists; Angular Material paginator bound to `pageIndex/pageSize` signals.
- **Security:** gateway validates JWT and propagates `X-User-*` + `X-Gateway-Secret`; services never trust client headers; `/internal/**` requires `X-Internal-Secret` and is not gateway-routed.
- **Async generation:** `202` + job polling; RabbitMQ primary, typed gRPC `GenerateQuiz` fallback when the broker is unavailable; WebSocket push is a bonus, polling is the guarantee.
- **Streaming:** SSE via `fetch` (keeps the `Authorization` header); parser in `core/api/explanation.service.ts`; abort on unmount.
- **Theming:** token layer in `src/styles.scss` (`[data-theme="dark"]` overrides); theme preference (`revisia.theme`) is stored separately from the auth token (`revisia.session`) — a lost UI preference is harmless, a stolen session is not; pre-paint init in `public/assets/theme-init.js` avoids a theme flash; all text/surface token pairs pass WCAG 4.5:1 in both themes.
- **Seeding:** idempotent `DataSeeder`s gated by `SEED_ENABLED`, deterministic UUIDs (`nameUUIDFromBytes("revisia:<entity>:<index>")`) so services can reference each other without shared DB access.

## Known environment limits (documented, not hidden)

- Local verification ran without a Docker daemon and without RabbitMQ: the RabbitMQ path is unit-tested and configured, and the gRPC fallback was exercised end-to-end live. Run `docker compose up --build` where Docker is available for the full primary path.
- No paid cloud key is required: the default engine is the in-stack Ollama service (operator-pulled `qwen2.5:3b-instruct`); the cloud/OpenAI-compatible client is unit-tested against a local HTTP server, teachers may paste their own key in **Moteur IA**, and the mock generator remains the automatic fallback (also runnable standalone with `AI_PROVIDER=mock`).
- `ExplainQuestion` is exposed over gRPC by ai-service but the UI uses SSE (the specified streaming path); the generated quiz fallback is the gRPC path exercised by the UI.
