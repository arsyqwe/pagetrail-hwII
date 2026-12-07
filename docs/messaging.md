# Messaging layer (RabbitMQ)

## Exchanges

| Exchange | Type | Purpose |
|---|---|---|
| `library.events` | topic | All domain events (`loan.*`, `reservation.*`, `copy.*`, `member.*`) |
| `library.timers` | direct | Receives expired timers from the delay queues |
| `library.dlx` | direct | Dead-letter exchange for messages that failed 3 times |

## Queues

| Queue | Bound to | Consumer | What it does |
|---|---|---|---|
| `q.notifications` | `loan.*`, `reservation.*`, `member.tier-changed` | NotificationListener | Writes a notification for the member |
| `q.trust-score` | `loan.returned`, `loan.overdue` | TrustScoreListener | Updates the trust score, may publish `member.tier-changed` |
| `q.waitlist` | `loan.returned`, `copy.added`, `reservation.expired`, `reservation.cancelled` | WaitlistListener | Holds the copy for the next member or puts it back on the shelf |
| `q.audit` | `#` | AuditListener | Stores every event and streams it to the UI (SSE) |
| `q.delay.due-soon` | – (TTL) | none | Waits until the due-soon reminder time |
| `q.delay.due` | – (TTL) | none | Waits until the due date |
| `q.delay.hold` | – (TTL) | none | Waits until a hold expires |
| `q.timers` | `timer` on `library.timers` | TimerListener | Runs the timer (reminder, overdue, hold expiry) |
| `q.dead-letters` | `dead` on `library.dlx` | none | Keeps messages that failed 3 times for inspection |

## Why three delay queues?

RabbitMQ only expires a message when it reaches the **head** of its queue. With one shared delay queue,
a 14-day loan timer at the head would block a 2-day hold timer behind it. With one queue per timer kind,
all messages in a queue have about the same TTL, so they expire in the order they were added.

## Reliability

- Events are published **after** the database transaction commits.
- Consumers are idempotent: they check the `eventId` and ignore duplicates.
- A failing message is retried 3 times (500 ms, 1 s, 2 s), then routed to `q.dead-letters`.
