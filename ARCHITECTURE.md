# Krikbuzz Live Architecture

This document describes the current project boundaries and the intended
direction of the application. Planned components below are not yet implemented.

## Current foundation

- The **frontend** is a JavaScript React application scaffolded with Vite. It
  currently contains the starter UI and has Axios, React Router DOM, and Lucide
  React available as dependencies.
- The **backend** is a Java 21 Spring Boot application scaffolded with Maven.
  Spring Web MVC, Spring Data JPA, Spring Security, validation, and WebSocket
  dependencies are present.
- The backend is configured to connect to the local MySQL database
  `krikbuzz_live` on port `3306`. JPA schema management is configured as
  `update`; actual application entities and tables have not been defined.

## Responsibilities

### Frontend

The frontend will be responsible for rendering the match-centre experience,
navigating between views, collecting user input, and presenting match and AI
responses. It will consume backend endpoints rather than connect directly to
MySQL.

These feature screens and integrations are planned; the current frontend is
still the Vite starter.

### Backend

The backend will own application rules, request validation, data access, and
server-side integrations. It will expose APIs and live-update channels to the
frontend. Although supporting dependencies are installed, controllers,
services, repositories, authentication flows, and WebSocket handlers have not
been implemented.

### Database

MySQL is intended to persist match, team, innings, ball-by-ball, and related
application data. The database name and datasource connection are configured,
but no entities, repositories, or application tables have been created by this
project yet.

## Planned communication

### REST APIs

The frontend is planned to use Axios to make HTTP requests to the Spring Boot
backend at `http://localhost:8080` during local development. REST endpoints
will provide operations such as listing matches and retrieving match details
and scorecards. Endpoint paths, request/response contracts, and any development
proxy configuration are not defined yet.

### WebSocket live-ball delivery

For live matches, the backend is planned to publish each new ball update over a
WebSocket connection. The frontend can subscribe to the relevant match and
update the score display without repeatedly requesting the full scorecard.
Message schemas, broker configuration, subscriptions, reconnection behavior,
and WebSocket handlers have not been implemented.

### AI integration

AI-powered commentary and match Q&A are planned backend capabilities. The
backend will be responsible for preparing relevant match context, integrating
with a future AI provider, and returning responses to the frontend. Provider
selection, prompts, data access, safety controls, and API contracts remain
undecided and unimplemented. No provider credentials or API keys are part of
this project setup.

## Security boundary

Spring Security is included as a dependency for future server-side security.
Authentication and authorization behavior is not configured or implemented.
