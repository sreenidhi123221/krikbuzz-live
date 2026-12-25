# Krikbuzz Live

Krikbuzz Live is a live cricket match centre planned to provide match updates,
AI-powered commentary, and match Q&A. This repository currently contains the
initial backend and frontend project setup; the cricket and AI features are
planned, not implemented.

## Technology stack

- **Backend:** Java 21, Spring Boot 4.2.1, Maven, Spring Data JPA, MySQL,
  Spring Security, Spring WebSocket
- **Frontend:** React, JavaScript, Vite, Axios, React Router DOM, Lucide React
- **Database:** MySQL, database `krikbuzz_live`

The backend includes MySQL persistence, match APIs, JWT authentication,
Spring Security, and WebSocket support. The React frontend is unchanged for
this authentication implementation.

## Current project structure

```text
krikbuzz-live/
├── backend/
│   ├── .mvn/wrapper/
│   ├── src/
│   │   ├── main/java/com/krikbuzz/KrikbuzzBackendApplication.java
│   │   └── main/resources/application.properties
│   ├── mvnw
│   ├── mvnw.cmd
│   └── pom.xml
├── frontend/
│   ├── public/
│   ├── src/
│   ├── index.html
│   ├── package.json
│   └── vite.config.js
├── .env.example
├── .gitignore
├── ARCHITECTURE.md
└── README.md
```

## Prerequisites

- JDK 21
- Node.js and npm (Vite 8 requires a current supported Node.js release)
- MySQL server, with the `krikbuzz_live` database available for local backend
  development

## Local setup

1. Clone the repository and open its root directory.
2. Copy `.env.example` to `.env` if you want a local reference for the database
   variables. Keep real credentials out of version control.
3. Spring Boot does not load a `.env` file automatically. Set `DB_USERNAME` and
   `DB_PASSWORD` in the environment of the terminal that will run Maven. For
   example, in PowerShell:

   ```powershell
   $env:DB_USERNAME = "your_mysql_username"
   $env:DB_PASSWORD = "your_local_mysql_password"
   $env:JWT_SECRET = "replace-with-a-long-random-secret-of-at-least-32-characters"
   $env:JWT_EXPIRATION_MS = "3600000"
   ```

   The backend defaults to the MySQL username `root` and an empty password when
   these variables are not set. Its configured JDBC URL targets
   `localhost:3306/krikbuzz_live`.

4. Install frontend dependencies:

   ```powershell
   cd frontend
   npm install
   ```

## Run locally

Run the backend from the `backend` directory, with MySQL running and the
environment variables set in that terminal:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

The configured backend port is `8080`.

Run the frontend in a separate terminal:

```powershell
cd frontend
npm run dev
```

Vite prints the local development URL when it starts.

To create a production frontend build:

```powershell
cd frontend
npm run build
```

## Implementation status

### Implemented setup

- Spring Boot application scaffold and Maven wrapper
- MySQL driver, JPA, Spring Security, and WebSocket dependencies
- Local MySQL datasource and JPA properties
- Vite JavaScript React scaffold with Axios, React Router DOM, and Lucide React
- Persistent users with BCrypt password hashing and FAN/ADMIN roles
- JWT signup and login endpoints
- Stateless Spring Security authentication and public match/health routes
- Live match WebSocket support

## Authentication API

The backend requires `JWT_SECRET` to start. It must contain at least 32 bytes.
`JWT_EXPIRATION_MS` is optional and defaults to `3600000` (1 hour). This is a
reasonable development default; use a deliberate, shorter or longer production
value based on session requirements.

An optional, environment-only administrator bootstrap is available. Set
`ADMIN_BOOTSTRAP_EMAIL`, `ADMIN_BOOTSTRAP_PASSWORD`, and optionally
`ADMIN_BOOTSTRAP_NAME`. The password must contain at least 12 characters.
The bootstrap creates `ADMIN` only when that email does not already exist and
never exposes administrator registration through the public signup API.

### Sign up

`POST /api/auth/signup`

```json
{
  "email": "fan@example.com",
  "password": "securePassword",
  "name": "Cricket Fan"
}
```

The first response status is `201 Created`. Duplicate emails return `409 Conflict`.
The returned role is always `FAN`; signup requests cannot select `ADMIN`.

### Log in

`POST /api/auth/login`

```json
{
  "email": "fan@example.com",
  "password": "securePassword"
}
```

Both endpoints return:

```json
{
  "token": "JWT_TOKEN",
  "user": {
    "id": 1,
    "name": "Cricket Fan",
    "email": "fan@example.com",
    "role": "FAN"
  }
}
```

Send the token to protected endpoints as:

```text
Authorization: Bearer JWT_TOKEN
```

The public routes remain `GET /api/health`, `GET /api/matches`, and public
match detail/ball routes under `GET /api/matches/**`; however,
`GET /api/matches/{id}/leaderboard` requires authentication. The WebSocket
endpoint remains `/ws`.

## Match predictions

Authenticated FAN and ADMIN users can submit one prediction per match, innings,
and over:

`POST /api/matches/{id}/predictions`

```json
{
  "innings": 1,
  "over": 1,
  "bucket": "6-10"
}
```

The bucket must be `0-5`, `6-10`, or `11+`. Overs use 1-based numbering and
are limited to 1-20. Predictions for a past or already-started over are rejected.
An over is locked as soon as any ball for that innings and over is persisted,
including a wide or no-ball.
Successful submissions return `201`; duplicates return `409`, invalid or locked
predictions return `400`, unknown matches return `404`, and unauthenticated
requests return `401`.

### Match leaderboard

Authenticated users can retrieve a match leaderboard:

`GET /api/matches/{id}/leaderboard`

Send the JWT as:

```text
Authorization: Bearer JWT_TOKEN
```

The response is an array ordered by total points descending. Equal points receive
the same rank and are ordered by display name, then user ID. A missing match
returns `404` with `{"error":"Match not found"}`. Users with pending, unscored
predictions are included with `0` points and `0` scored predictions.

Example:

```json
[
  {
    "rank": 1,
    "displayName": "Cricket Fan",
    "totalPoints": 20,
    "scoredPredictions": 2
  },
  {
    "rank": 2,
    "displayName": "Second Fan",
    "totalPoints": 10,
    "scoredPredictions": 1
  }
]
```

### Planned roadmap

1. Define match, team, innings, and ball data models and persistence.
2. Build REST APIs for match listings, scorecards, and match details.
3. Add live score updates and WebSocket delivery for new balls.
4. Add AI-powered commentary and match Q&A.
5. Add predictions and other match-centre experiences.

These are roadmap items only. Authentication, live scoring, predictions, chat,
AI functionality, and WebSocket behavior are not implemented yet.
