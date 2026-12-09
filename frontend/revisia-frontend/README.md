# RévisIA Frontend

Angular 22 application for RévisIA: teacher course upload and quiz review, student quiz taking, immediate scoring and streamed AI explanations.

## Run locally

Start the backend stack first (or run the services locally on their usual ports), then:

```bash
npm install
npm start
```

The dev server listens on `http://localhost:4200` and proxies `/api`, `/graphql` and `/ws` to the gateway at `http://localhost:8080` (see `proxy.conf.json`).

Seeded demo accounts:

| Role | Email | Password |
|---|---|---|
| Teacher | `teacher1@revisia.local` | `Teacher123!` |
| Student | `student1@revisia.local` | `Student123!` |

## Scripts

```bash
npm start     # dev server with gateway proxy
npm run build # production build
npm test      # Vitest unit tests (single run)
```

## Implementation notes

- Standalone components, signals, lazy-loaded role-guarded routes.
- Required screens: `LoginComponent`, `TeacherCourseUploadComponent`, `QuizEditorComponent`, `QuizPlayerComponent`, `AttemptResultComponent`, `TeacherDashboardComponent`, `StudentQuizListComponent`.
- REST for commands, GraphQL for lists/details/aggregates, SSE (`fetch` streaming) for explanations, WebSocket for teacher draft-ready notifications.
- JWT is stored in `localStorage`; see the root README security notes for the XSS/CSRF trade-off.
- Design system: single token layer in `src/styles.scss` (light + `[data-theme="dark"]`), Source Sans 3/Fraunces, theme service with system/light/dark persistence (`revisia.theme`, separate from the auth session). No decorative hero imagery inside the app; `public/assets/revisia-hero.svg` is the favicon.
