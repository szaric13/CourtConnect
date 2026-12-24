# CourtConnect

[![CI](https://github.com/szaric13/CourtConnect/actions/workflows/ci.yml/badge.svg)](https://github.com/szaric13/CourtConnect/actions/workflows/ci.yml)

A web app for organizing pickup basketball. Someone posts a match, players join and split into two
teams, and the score can be followed live while the game is on.

[Live demo](https://courtconnect-rwn8.onrender.com) |
[API docs](https://courtconnect-rwn8.onrender.com/swagger-ui/index.html)

The demo is on a free server that sleeps when nobody uses it, so the first load can take a minute or
two.

![Match page with the score, both teams, play by play and chat](docs/images/match-live.png)

## What it does

- Matches with a lobby: join, pick a team, mark yourself ready. The match starts once it is full and
  everyone is ready.
- Live score. The match creator records who scored and can undo the last basket.
- Chat for the players in a match.
- Player statistics and a ranking, calculated from finished matches.

<p>
  <img src="docs/images/match-lobby.png" alt="Lobby with teams and ready players" width="560">
  <img src="docs/images/match-mobile.png" alt="Live match on a phone" width="150">
</p>

## Stack

Java 21, Spring Boot 3.5, PostgreSQL 16 and Redis 7 on the backend. React 19, TypeScript and Vite on
the frontend. Live updates go over WebSocket (STOMP).

```mermaid
flowchart LR
    Browser["React app"] -->|REST, WebSocket| Nginx
    Nginx --> App["Spring Boot"]
    App --> PG[(PostgreSQL)]
    App <-->|Pub/Sub| Redis[(Redis)]
```

The backend is one application split into `auth`, `user`, `match`, `chat` and `realtime` packages.

## Running it

With Docker:

```bash
cp .env.example .env    # then set JWT_SECRET, the file shows how to generate one
docker compose up --build
```

The app is at http://localhost:3000 and Swagger UI at http://localhost:3000/swagger-ui/index.html.

For development you need Java 21 and Node 22 (on Windows use `.\mvnw.cmd`):

```bash
docker compose up -d postgres redis
./mvnw spring-boot:run      # port 8081
```

```bash
cd frontend
npm install
npm run dev                 # port 3000
```

Tests:

```bash
./mvnw verify               # needs Docker, starts its own PostgreSQL and Redis
cd frontend
npm test
npm run e2e                 # plays a match in two browsers, needs the app running
```

## How some of it works

**Scoring at the same time.** The first version read the score, added points and saved it, so requests
overwrote each other. Every change to a match now locks its row first.
[`MatchConcurrencyTest`](src/test/java/com/courtconnect/match/MatchConcurrencyTest.java) shows the
difference: without the lock, 100 parallel baskets leave 9 points and 12 players get into a match with 2
free spots.

**Live updates.** An event is sent only after its transaction commits. It goes through Redis Pub/Sub, so
clients get it no matter which server instance they are connected to. Each match also has a revision
number: the page ignores updates older than what it shows and reloads if it missed one.

**WebSocket access.** The token is checked on connect, clients can subscribe only to known destinations,
and nobody can publish directly to a topic.

**Database changes.** Flyway runs the scripts in
[`db/migration`](src/main/resources/db/migration) on startup and Hibernate only validates the result.
To change the schema, add the next `V<number>__<description>.sql`; don't edit one that has already run.

## Known limitations

- The login token is kept in `localStorage` and cannot be revoked before it expires.
- A player who leaves a match keeps getting its chat until their connection closes.
- If Redis is down the app keeps working, but logins and score updates take a few seconds longer, and
  failed logins are not limited.

## Deployment

`docker-compose.prod.yml` puts Caddy in front of the app for HTTPS. Set `JWT_SECRET`, `DB_PASSWORD` and
`DOMAIN` in `.env`, then:

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

The demo runs on Render from [`render.yaml`](render.yaml), with the frontend and backend in one container
(`Dockerfile.render`) and the database on Neon.

## License

[MIT](LICENSE)
