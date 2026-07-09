# Stack Exams — Online Examination System

An online MCQ examination system for **Stack ICT Academy**, built as a completely
standalone service (own backend, frontend, database, and login) separate from the LMS.

## Stack

- **Backend:** Spring Boot 3 (Java 17, Maven) · Spring Security + JWT · Spring Data JPA
- **Frontend:** React + Vite · Recharts
- **Database:** PostgreSQL (Supabase)

## Features

- **Teacher:** create/publish MCQ papers; import 40-question papers from `.docx` +
  a separate answer-key CSV (or add questions manually); manage student and teacher
  logins; view analytics (paper performance, question difficulty, student ranking).
- **Student:** take timed exams (countdown, autosave, flag/review, auto-submit on
  timeout), automatic marking, result pages with per-question review, result history,
  and a personal analytics dashboard (trend, marks-by-unit, subject-wise, radar).

## Project layout

```
Stack_exams/
  backend/    Spring Boot API (also serves the built frontend in production)
  frontend/   React + Vite single-page app
  Dockerfile  multi-stage build (Vite build -> embedded in the Spring Boot jar)
  render.yaml Render deployment blueprint
```

## Running locally

**Backend** (needs Java 17 + Maven):

```bash
cd backend
cp src/main/resources/application-secret.properties.example \
   src/main/resources/application-secret.properties
# fill in your Supabase pooler URL, DB password, and a JWT secret
mvn spring-boot:run        # http://localhost:8081
```

**Frontend** (needs Node 18+):

```bash
cd frontend
npm install
npm run dev                # http://localhost:5173 (proxies /api to :8081)
```

A teacher account is seeded on first startup from the `app.seed.teacher.*` values
in `application-secret.properties`.

## Configuration & secrets

Real secrets live in `backend/src/main/resources/application-secret.properties`,
which is **git-ignored**. Copy the `.example` template and fill in your own values.
In production these are supplied as environment variables (`SPRING_DATASOURCE_*`,
`APP_JWT_SECRET`, `APP_SEED_TEACHER_*`) — see `render.yaml`.
