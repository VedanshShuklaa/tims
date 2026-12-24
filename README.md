# CREMAS: College Resource Management System

A web app for running a college timetable.

- **Admins** manage teachers, students and classrooms, import students from a CSV, and read the history of booking changes.
- **Teachers** book a room every week or for one week, cancel their own bookings, check a room's week, and find a free room by date, time and size.
- **Students** look up the timetable of a room or a teacher.

Built with Java 17, Spring Boot 3.1, Spring Security with JWT, Spring Data JPA, Flyway and MySQL 8. The pages are plain HTML and JavaScript.

## Run it

With Docker:

```bash
cp .env.example .env      # then fill in the values
docker compose up --build
```

Open http://localhost:8080 and log in with the `ADMIN_USERNAME` and `ADMIN_PASSWORD` from `.env`.

Without Docker, set the same variables and point `DB_URL` at your own MySQL:

```bash
export DB_PASSWORD=... JWT_SECRET=... ADMIN_USERNAME=... ADMIN_PASSWORD=...
mvn spring-boot:run
```

| Variable | Needed | Meaning |
| --- | --- | --- |
| `DB_PASSWORD` | yes | database password |
| `JWT_SECRET` | yes | signs login tokens, at least 32 characters |
| `DB_URL`, `DB_USERNAME` | no | default to `cremas_db` on localhost as `root` |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | first run | create the first admin if there is none; ignored afterwards |
| `JWT_EXPIRATION_MINUTES` | no | default 120 |

**Upgrading a database made by the original version:** back it up, then start the app. Flyway adds the new column, indexes and audit table and keeps your rows. An admin made by the old `/setup-admin` endpoint has a publicly known password. Delete that row from `users` and restart with `ADMIN_USERNAME` and `ADMIN_PASSWORD` set.

## How it works

- **No double bookings.** A booking locks the room row and then the teacher row, checks both for overlaps, and inserts, all in one transaction. Requests for the same room or teacher wait their turn; the rest run in parallel. See `ScheduleService.book`.
- **Roles.** Login returns a signed token. Each `/api/admin`, `/api/teacher` and `/api/student` path accepts one role only, and teachers can only change their own bookings. See `SecurityConfig`.
- **One query per timetable.** Each timetable is read with one joined query straight into the response object, using an index on room or teacher, status and date.
- **Lists are paged**, 20 rows at a time, with search by the start of a name or ID.

## Test it

The tests start the real app against a real, disposable MySQL:

```bash
bench/run.sh db     # MySQL in Docker on port 3307
mvn verify
bench/run.sh clean  # removes that container and its data
```

They cover every endpoint against every role, the overlap rules, 50 simultaneous bookings for one slot, forged and expired tokens, CSV import, and upgrading an original database. GitHub Actions runs the same tests (`.github/workflows/ci.yml`).

## Measurements

Before and after numbers, how they were taken and what they do not show are in [docs/RESULTS.md](docs/RESULTS.md). They come from simulated users on one laptop. `bench/run.sh all` repeats them.

## Known limits

- A token stays valid until it expires (two hours by default), even if the account is deleted in the meantime.
- Login attempts are not rate limited. Put a proxy with rate limiting and HTTPS in front before exposing this to the internet.
- Cancelling a weekly booking cancels it for good, not for a single week.
- Spring Boot 3.1 was kept so the before and after comparison is fair. It no longer gets free security updates, so upgrade it before any real deployment.
