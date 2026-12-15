# PageTrail — Event-Driven Library Lending Service

SENG315 / SENG451 · Homework II · **Group 6** — REST · RabbitMQ · Hibernate · Java (Spring Boot)

PageTrail is a library lending service where **the API only records decisions and RabbitMQ consumers carry out what follows them.**
A returned book does not go straight back to the shelf: it enters a `SHELVING` state, and a consumer decides whether
it goes to the first person in the waitlist (`ON_HOLD`) or back to the shelf (`AVAILABLE`).

## What makes it different

| Feature | How it works |
|---|---|
| **Trust score & dynamic tiers** | Every member has a 0–100 trust score. On-time return +5, late −3/day (max −20), overdue −10. The tier (BRONZE 1 book / SILVER 3 / GOLD 5) sets the loan limit. The score is updated **asynchronously** by the `q.trust-score` consumer. |
| **Smart waitlist with holds** | When no copy is free, members join a FIFO waitlist. A returned or newly added copy is held for the first person in line for 2 library days. If they don't pick it up, the hold expires and the copy moves on to the next person. |
| **Timers without a plugin** | Due-soon reminders, overdue detection and hold expiry use **RabbitMQ TTL + dead-lettering**: a message waits in a delay queue (`q.delay.due-soon`, `q.delay.due` or `q.delay.hold`, one per timer kind so a long timer never blocks a short one) and, when its TTL expires, is dead-lettered to `q.timers`. Renewals need no new timer: the timer re-checks the new due date and reschedules itself. |
| **Compressed time for live demos** | `demo` profile: 1 library day = 10 seconds, so a 14-day loan becomes overdue in about 2.5 minutes, live in class. |
| **Book Passport** | Every physical copy has a timeline of its own: who read it, for how long, and every event it went through. |
| **Live event stream** | The `q.audit` consumer (bound with `#`) stores every event and pushes it to the browser via Server-Sent Events. |
| **Reliable messaging** | Events are published only **after the DB transaction commits**. Consumers are idempotent (eventId), failed messages are retried 3×, then routed to `q.dead-letters`. |
| **Optimistic locking** | `@Version` on `BookCopy` and `Member`: two parallel borrows of the same copy → `409 CONCURRENT_UPDATE`. |
| **RFC 7807 errors** | Every error is a `ProblemDetail` with a stable `code` (e.g. `LOAN_LIMIT_REACHED`) and `fieldErrors` for validation. |

## Architecture

```
 Browser UI (Netlify)                 Spring Boot (Render)                                 
 ─────────────────────  REST/JSON   ┌───────────────────────── API layer ──────────────┐
 shelf, members, loans ───────────► │ Controllers → Services (validation, rules)       │
 live feed  ◄──── SSE ───────────── │ GlobalExceptionHandler (RFC 7807)                 │
                                    └──────┬───────────────────────────┬───────────────┘
                                           │ JPA / Hibernate           │ publish after commit
                                  ┌────────▼────────┐       ┌──────────▼──────────────────────────┐
                                  │  Data layer     │       │ Messaging layer (RabbitMQ/CloudAMQP)│
                                  │  PostgreSQL     │◄──────│ library.events (topic)              │
                                  │  books, copies, │ consumers ├► q.notifications              │
                                  │  members, loans,│ write │   ├► q.trust-score                  │
                                  │  reservations,  │       │   ├► q.waitlist                     │
                                  │  notifications, │       │   └► q.audit (#) → SSE              │
                                  │  event_records  │       │ q.delay.* --TTL--> library.timers → q.timers│
                                  └─────────────────┘       │ library.dlx → q.dead-letters        │
                                                            └─────────────────────────────────────┘
```

## Project structure and layer ownership

```
src/main/java/com/group6/pagetrail
├── api/                ← API layer          (@arsyqwe)        controllers, DTOs, error handler
├── messaging/          ← Messaging layer    (@Cembaytas2334)  RabbitConfig, EventPublisher, listeners, SSE
├── data/               ← Data layer         (@theUmutAlagoz)  entities, repositories (Hibernate / Spring Data JPA)
├── service/            ← business rules (shared; each member owns the services of their flow)
└── config/             ← properties, CORS, seed data
frontend/               ← UI (vanilla HTML/CSS/JS), served by Spring Boot and deployable to Netlify
postman/                ← Postman collection (happy path + error cases)
```

The API layer, the services, the frontend and the API validation tests were written by [@arsyqwe](https://github.com/arsyqwe).

## Running locally

Requirements: JDK 21, Maven, Docker.

```bash
docker compose up -d postgres rabbitmq          # PostgreSQL + RabbitMQ (UI: http://localhost:15672 guest/guest)
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

- UI: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Tests (H2, no broker needed): `mvn test`

Or everything in containers: `docker compose --profile full up --build`

## Deployment (free)

1. **Database** – create a free PostgreSQL at [Neon](https://neon.tech) (or Render Postgres). Copy the JDBC URL: `jdbc:postgresql://<host>/<db>?sslmode=require`.
2. **RabbitMQ** – create a free *Little Lemur* instance at [CloudAMQP](https://www.cloudamqp.com). Copy the `amqps://...` URL.
3. **Backend** – push the repo to GitHub, create a *Web Service* on [Render](https://render.com) (Docker). Env vars:
   `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `RABBITMQ_URL`, `SPRING_PROFILES_ACTIVE=demo`.
   The UI is also served at the Render URL.
4. **Frontend (optional, Netlify)** – set `window.PAGETRAIL_API = "https://<your-app>.onrender.com"` in `frontend/config.js`; Netlify picks up `netlify.toml` and publishes the `frontend` folder.

⚠ The free Render instance sleeps after 15 minutes of inactivity. Open the site ~2 minutes before the presentation.
The site has to stay up for at least one week after the presentation.

## Main endpoints (`/api/v1`)

| Method | Path | Description |
|---|---|---|
| GET/POST | `/books`, `/books/{id}` | search / catalogue (PUT, DELETE too) |
| POST | `/books/{id}/copies` | add copies → handed to the waitlist asynchronously |
| GET | `/books/{id}/waitlist` | waitlist of a book |
| GET/POST | `/members`, `/members/{id}` | members with trust score & tier |
| GET | `/members/{id}/loans`, `/members/{id}/notifications` | history / notifications |
| POST | `/loans` | borrow `{memberId, bookId}` |
| POST | `/loans/{id}/return`, `/loans/{id}/renew` | return (fine) / renew |
| GET/POST/DELETE | `/reservations` | join / leave the waitlist |
| GET | `/copies/{id}/passport` | Book Passport |
| GET | `/events`, `/events/stream` | event log / SSE stream |
| GET | `/messaging/queues` | live queue depth & consumers |
| POST | `/messaging/poison` | error-handling demo → dead-letter queue |

## Example request and response

Borrow a book:

```http
POST /api/v1/loans
Content-Type: application/json

{ "memberId": 1, "bookId": 2 }
```

```http
HTTP/1.1 201 Created
Location: /api/v1/loans/1

{ "id": 1, "memberName": "Ayşe Yılmaz", "bookTitle": "Tutunamayanlar",
  "barcode": "PT-0002-01", "status": "ACTIVE", "renewCount": 0, "fine": 0 }
```

Same request for a book that does not exist:

```http
HTTP/1.1 404 Not Found

{ "status": 404, "code": "BOOK_NOT_FOUND", "detail": "Book #999999 was not found",
  "instance": "/api/v1/loans" }
```

| Status | Meaning | Example codes |
|---|---|---|
| 400 | Request is malformed or a field is invalid | `VALIDATION_FAILED`, `MALFORMED_JSON` |
| 404 | Record does not exist | `BOOK_NOT_FOUND`, `MEMBER_NOT_FOUND` |
| 409 | Conflict with the current state | `NO_COPY_AVAILABLE`, `ALREADY_RETURNED`, `CONCURRENT_UPDATE` |
| 422 | Valid request, but a business rule forbids it | `LOAN_LIMIT_REACHED`, `HAS_OVERDUE_LOANS`, `BOOK_IN_DEMAND` |

## Suggested 8-minute live demo flow

1. **UI** – shelf (spine dots = copy states), members (trust gauges).
2. **End-to-end** – Ayşe borrows the only copy of *Tutunamayanlar* → Mehmet's borrow fails (`409 NO_COPY_AVAILABLE`) → Mehmet joins the waitlist → Ayşe returns → watch the live feed: `loan.returned` → copy `SHELVING` → `reservation.ready` → Mehmet's notification toast.
3. **Postman** – run folder *1 · Happy path* and one request from *2 · Error handling* (400 with `fieldErrors`).
4. **Messaging** – Message Pipeline tab + RabbitMQ management UI; press *Send poison message* → `q.dead-letters` grows.
5. **Timers** – a loan becomes `OVERDUE` on its own after ~2.5 min (demo profile) → trust drops → tier change notification.
6. **Data** – Book Passport of a copy; show the tables in the DB (Neon SQL editor / psql).
