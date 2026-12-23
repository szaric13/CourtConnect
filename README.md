# CourtConnect

[![CI](https://github.com/szaric13/CourtConnect/actions/workflows/ci.yml/badge.svg)](https://github.com/szaric13/CourtConnect/actions/workflows/ci.yml)

Organize pickup basketball games and follow the score live. Players create a match, fill the
lobby, pick teams, and everyone watching sees each basket as it happens.

**[Live demo](https://courtconnect-rwn8.onrender.com)** · [API documentation](https://courtconnect-rwn8.onrender.com/swagger-ui/index.html)

The demo runs on a free plan and sleeps when idle, so the first visit can take a few minutes.

![Live match with score, teams, play by play and chat](docs/images/match-live.png)

## Features

- **Lobby:** join, pick a team and get ready. The match starts when it is full and everyone is ready.
- **Live score:** the creator records who scored and can undo the last basket.
- **Match chat** for participants, with history.
- **Statistics and ranking** computed from finished matches and recorded baskets.
- **Reconnects:** the page catches up after a lost connection.

## Architecture

```mermaid
flowchart LR
    Browser["React app"] -->|REST and STOMP over WebSocket| Nginx
    Nginx --> S1["Spring Boot instance 1"]
    Nginx -.-> S2["Spring Boot instance 2"]
    S1 & S2 --> PG[(PostgreSQL)]
    S1 <-->|Pub/Sub| R[(Redis)]
    S2 <-->|Pub/Sub| R
```

The backend is a modular monolith: `auth`, `user`, `match`, `chat` and `realtime`. The Compose
setup runs one instance; an integration test runs two against the same database and Redis.

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security, JPA, Flyway |
| Data | PostgreSQL 16, Redis 7 |
| Frontend | React 19, TypeScript, Vite, STOMP.js |
| Tests | JUnit 5, Testcontainers, Vitest, Playwright |
| Delivery | Docker Compose, GitHub Actions |

## Design decisions

**Concurrent scoring.** Read-modify-write on the score lost updates: 100 simultaneous baskets left
only 9 points, and a match with 2 free places accepted 12 players. Every change now locks the match
row first. [`MatchConcurrencyTest`](src/test/java/com/courtconnect/match/MatchConcurrencyTest.java)
fails without the lock.

**Events after commit.** Realtime events are sent only once the transaction commits, so clients never
see a change that was rolled back. Redis Pub/Sub passes them to every server instance. If Redis goes
down, each instance still serves its own clients.

**Out-of-order messages.** Each match has a revision number. Clients ignore older versions and reload
when a basket is missing.

**WebSocket security.** The token is checked on connect. Subscriptions are matched against a list of
allowed destinations, and clients cannot publish straight to a topic.

**Trade-offs.** The token is kept in `localStorage`, which is simple but readable by injected scripts;
a content security policy reduces that risk. Tokens cannot be revoked before they expire. A player who
leaves a match keeps receiving its chat until their connection closes.

## Run it

You need Docker. Copy the settings and put a random value in `JWT_SECRET`; the file explains how to
generate one.

```bash
cp .env.example .env
docker compose up --build
```

Open http://localhost:3000. API documentation is at http://localhost:3000/swagger-ui/index.html.

### Development

Requires Java 21 and Node 22. On Windows use `.\mvnw.cmd` instead of `./mvnw`.

```bash
docker compose up -d postgres redis
./mvnw spring-boot:run          # http://localhost:8081
cd frontend && npm install && npm run dev   # http://localhost:3000
```

### Tests

```bash
./mvnw verify                   # unit and integration tests, needs Docker
cd frontend && npm test         # unit tests
cd frontend && npm run e2e      # plays a match in two browsers, needs the running app
```

### Free demo on Render

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/szaric13/CourtConnect)

[`render.yaml`](render.yaml) creates Redis and one container that serves both the frontend and the
API. The database is a free [Neon](https://neon.com) project, because free Render databases expire
after 30 days; Render asks for its URL, user and password. The app sleeps after 15 minutes without
visitors, so the next visit waits while it starts.

### Deploy to your own server

On a server with Docker and a domain pointing to it, set `JWT_SECRET`, `DB_PASSWORD` and `DOMAIN` in
`.env`. Caddy obtains the HTTPS certificate.

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

## More screenshots

| Lobby | Mobile |
|---|---|
| ![Lobby with teams and ready players](docs/images/match-lobby.png) | <img src="docs/images/match-mobile.png" alt="Live match on a phone" width="220"> |
