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

## Fan chat

Fan chat messages are persisted and require JWT authentication.

### Send a message

`POST /api/matches/{id}/chat`

```json
{
  "text": "What a shot!"
}
```

Example response (`201 Created`):

```json
{
  "id": 42,
  "matchId": 1,
  "displayName": "Cricket Fan",
  "text": "What a shot!",
  "timestamp": "2026-12-25T09:30:00"
}
```

Empty or blank text returns `400`, text longer than 1000 characters returns
`400`, unknown matches return `404`, and unauthenticated requests return `401`.

### Retrieve chat history

`GET /api/matches/{id}/chat?limit=50&beforeId=42`

The `limit` parameter is optional and defaults to 50; it is capped at 100.
`beforeId` is optional and uses the message ID as a stable cursor for retrieving
older messages. Pages contain no duplicates or skipped rows even when creation
timestamps are equal. The returned array is in chronological order (oldest to newest).

```json
[
  {
    "id": 40,
    "matchId": 1,
    "displayName": "Cricket Fan",
    "text": "Great over!",
    "timestamp": "2026-12-25T09:29:00"
  }
]
```

Users are limited to 5 successfully accepted messages in any 10-second window,
across all match IDs. A sixth message within that window returns `429`.

Saved messages are broadcast to match-specific WebSocket clients subscribed to
`/ws?matchId={id}` as:

```json
{
  "type": "chat",
  "matchId": 1,
  "message": {
    "id": 42,
    "matchId": 1,
    "displayName": "Cricket Fan",
    "text": "What a shot!",
    "timestamp": "2026-12-25T09:30:00"
  }
}
```

AI moderation is mandatory and fail-closed. Chat sending returns `503` until a
valid OpenAI-compatible moderation provider is configured. Set:

- `CHAT_MODERATION_PROVIDER=openai` or `CHAT_MODERATION_PROVIDER=openai-compatible`
- `CHAT_MODERATION_API_KEY` containing the provider credential
- Optional `CHAT_MODERATION_ENDPOINT` (defaults to `https://api.openai.com/v1/moderations`)
- Optional `CHAT_MODERATION_MODEL`
- Optional `CHAT_MODERATION_TIMEOUT_MS` (defaults to `3000`)

No real API key or secret is stored in source or documentation. A provider that
flags a message returns `422`. Missing configuration, credentials, unsupported
providers, timeouts, non-2xx responses, or invalid provider responses return
`503`; rejected or unavailable messages are never persisted or broadcast.
The backend does not use keyword-based moderation substitutes.

The rate limiter is in-memory and therefore single-instance only. Deployments
with multiple backend instances require Redis or another shared rate-limit store.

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
