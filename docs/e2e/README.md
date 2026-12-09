# RévisIA — End-to-end checks

## Bruno collection

Collection: `revisia-bruno/` (Bruno format). It covers, in order:

1. `01-health` — gateway health.
2. `02-auth` — register a fresh student, login teacher/student (tokens stored as runtime variables), `GET /api/auth/me`.
3. `03-course` — multipart PDF upload (`sample-course.pdf`), course metadata, GraphQL `myCourses`/`courses`.
4. `04-quiz` — generate quiz (RabbitMQ primary path; gRPC fallback accepted), generation job, draft read/update, add/update question, publish, GraphQL `publishedQuizzes`/`myQuizzes`.
5. `05-attempt` — submit an attempt on the seeded published quiz, read it back, GraphQL history, teacher statistics (REST + GraphQL).
6. `06-ai` — SSE streamed explanation (`event:token` then `event:done`).
7. `08-ai-settings` — teacher reads/selects provider settings (local model must be pre-pulled by an operator: `docker compose exec ollama ollama pull qwen2.5:3b-instruct`), lists downloaded local models, tests the connection, and the student-403 check.
8. `07-security` — negative checks: no token `401`, teacher explanation `403`, correct question `409`, student upload `403`, malformed UUID `400`.

Run it against a running stack (Docker Compose or the locally started services):

```bash
# Bruno desktop app: open docs/e2e/revisia-bruno and select the "local" environment, then Run All.
# Or with the Bruno CLI:
npx -y @usebruno/cli@latest run docs/e2e/revisia-bruno --env local
```

Notes:

- Environment `samplePdf` is relative to the collection folder (`../../sample-course.pdf`). If Bruno resolves it differently, set `samplePdf` to the absolute path of `docs/e2e/sample-course.pdf`.
- With RabbitMQ enabled, generation is asynchronous: `generate-quiz` returns `PENDING` first. Publishing immediately afterwards can legitimately answer `409`; the collection accepts that race and the poll/UI flow proves completion. With RabbitMQ unavailable, the gRPC fallback returns `COMPLETED` synchronously.
- Tokens and generated ids are kept only as Bruno runtime variables; nothing secret is committed (seeded demo passwords are public project data).

## WebSocket check (manual)

Bruno HTTP requests do not cover the teacher WebSocket push. Verify it live while generating a quiz from a course:

1. Log in as a teacher in the Angular app (or keep a WebSocket client connected):

   ```bash
   # TOKEN = a fresh teacher JWT from POST /api/auth/login
   npx -y wscat -c "ws://localhost:8080/ws/notifications?token=$TOKEN"
   ```

2. Generate a quiz from the UI (`/teacher/courses/:id`) or with Bruno request `04-quiz/generate-quiz`.
3. Expect a `QUIZ_GENERATION_COMPLETED` (or `FAILED`) JSON notification and the Angular snackbar linking to the draft.

## SSE check (manual alternative)

```bash
curl -N http://localhost:8080/api/ai/attempts/$ATTEMPT_ID/questions/$QUESTION_ID/explanation \
  -H "Authorization: Bearer $STUDENT_TOKEN"
# Expect: event:token frames, then event:done with provider/model/tokenCount.
```
