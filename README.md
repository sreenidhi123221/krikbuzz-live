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

The backend includes dependencies and local datasource settings for future
development. It does not yet include application APIs, entities, repositories,
authentication flows, or WebSocket handlers. The frontend is the Vite React
starter and does not yet implement match-centre features.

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

### Planned roadmap

1. Define match, team, innings, and ball data models and persistence.
2. Build REST APIs for match listings, scorecards, and match details.
3. Add live score updates and WebSocket delivery for new balls.
4. Implement authentication and authorization.
5. Add AI-powered commentary and match Q&A.
6. Add predictions and other match-centre experiences.

These are roadmap items only. Authentication, live scoring, predictions, chat,
AI functionality, and WebSocket behavior are not implemented yet.
