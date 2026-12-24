# Results: original version against the new one

Every number comes from **simulated users on one laptop**. No real people used this system. "Old" is commit `4e4f127`. "New" is that commit plus the changes on `feat/scale`.

## Summary

| What | Old | New | File in `bench/results/` |
| --- | --- | --- | --- |
| Bookings accepted when 50 requests race for one slot (correct answer: 1) | 50 | 1 | `old-race.json`, `new-race.json` |
| Double bookings in 2,000 racing requests | 1,960 | 0 | same |
| SQL statements to show one room's timetable | 115.7 | 1 | `old-queries.json`, `new-queries.json` |
| SQL statements to show one room's week | 30.6 | 1 | same |
| p95 time for a room's timetable, 20 busy clients | 106.2 ms | 9.1 ms | `old-endpoints.json`, `new-endpoints.json` |
| Most simulated users with p95 under 300 ms and under 1% errors | 500 | 2,000 | `*-mixed-core.json`, `*-ceiling-core.json` |
| Highest throughput seen in that test | 486 requests/s | 2,218 requests/s | same |
| API endpoints that check who is calling | 0 | 17 of 18 (login must stay open) | `AccessTest.java`, not a results file |

## Double bookings

20 rounds of 50 simultaneous requests for the same room, then 20 rounds for the same teacher. Each round should accept one.

| Version | Accepted | Should be | Double bookings |
| --- | --- | --- | --- |
| Old | 2,000 | 40 | 1,960 |
| New code with the row locks removed | 349 | 40 | 309 |
| New | 40 | 40 | 0 |

The old version had no clash check at all, so it would double-book without any race. The middle row (`nolock-race.json`) shows that a check alone is not enough and what the locks add.

## Each endpoint

20 clients sending without a pause (2 for the student list). Median of 3 runs of 8 seconds after a 5 second warm-up. p95 range shows the lowest and highest of the 3 runs.

| Endpoint | SQL per request | p95 old (range) | p95 new (range) | Requests/s old | Requests/s new |
| --- | --- | --- | --- | --- | --- |
| Room's week (availability) | 30.6 → 1 | 49.9 ms (32.9 to 59.4) | 6.5 ms (6.4 to 8.3) | 578 | 4,689 |
| Teacher's week | 13.4 → 1 | 14.9 ms (14.8 to 15.7) | 5.9 ms (5.8 to 6.4) | 1,682 | 5,172 |
| Room timetable | 115.7 → 1 | 106.2 ms (85.3 to 184.8) | 9.1 ms (9.1 to 9.2) | 253 | 3,169 |
| Teacher list * | 1 → 2 | 24.8 ms (24.4 to 25.5) | 17.3 ms (16.6 to 17.6) | 1,082 | 1,606 |
| Student list * | 1 → 2 | 109.4 ms (108.3 to 113.1) | 27.6 ms (27.2 to 27.7) | 21 | 115 |
| Book a slot | 3 → 7 | 41.2 ms (38.7 to 43.1) | 39.1 ms (36.0 to 39.4) | 627 | 651 |
| Log in | 1 → 1 | 243.0 ms (241.7 to 244.0) | 221.3 ms (218.1 to 226.1) | 90 | 132 |

\* Not the same work. The old page loads every row; the new one loads a page of 20. The student list response went from 4.4 MB to 2.6 KB.

## Mixed load

Each simulated user sends a request, waits about one second and repeats. The core mix is 40% room weeks, 30% teacher weeks, 20% room timetables, 8% bookings and 2% logins. Median of 3 runs of 15 seconds after a 10 second warm-up. There were no errors at any level in either version.

| Users | Old p50 / p95 / p99 | New p50 / p95 / p99 | Old requests/s | New requests/s |
| --- | --- | --- | --- | --- |
| 50 | 16 / 46 / 104 ms | 4 / 25 / 104 ms | 46 | 46 |
| 100 | 14 / 45 / 104 ms | 3 / 16 / 104 ms | 90 | 91 |
| 200 | 13 / 43 / 104 ms | 3 / 15 / 104 ms | 181 | 181 |
| **500** | 19 / 65 / 113 ms | 3 / 17 / 104 ms | 444 | 455 |
| 600 | 238 / 323 / 450 ms | not run | 448 | |
| 700 | 344 / 480 / 754 ms | not run | 471 | |
| 800 | 506 / 681 / 942 ms | not run | 478 | |
| 1,000 | 878 / 1,067 / 1,287 ms | 3 / 16 / 105 ms | 484 | 907 |
| **2,000** | 2,787 / 2,994 / 3,272 ms | 3 / 21 / 111 ms | 486 | 1,812 |
| 3,000 | not run | 253 / 532 / 715 ms | | 2,122 |
| 4,000 | not run | 609 / 860 / 995 ms | | 2,218 |
| 5,000 | not run | 1,439 / 1,858 / 2,058 ms | | 1,807 |

The target (p95 under 300 ms, errors under 1%) was met up to 500 users by the old version and 2,000 by the new one. The true limits lie between 500 and 600, and between 2,000 and 3,000.

A second mix adds the teacher and student list pages (`*-mixed-pages.json`, `*-ceiling-pages.json`). The limits are the same: 500 users at 202 ms for the old version, 2,000 at 82 ms for the new one. The core mix is the headline because both versions answer the same questions there.

## What did not improve

- **Booking is no faster.** It runs 7 SQL statements instead of 3, for the locks, checks and audit line. Its speed is about the same as before.
- **p99 under light load is unchanged** at about 104 ms. That is the password hash during login, which is slow on purpose. BCrypt strength is still 10.
- **Login got faster, but hashing did not.** The likely reason is that the old version held one of its 10 database connections while hashing the password, so only 10 logins could run at once. This was not isolated in its own test.
- **The indexes are a small part of the gain.** MySQL had already made single-column indexes for the foreign keys. The new one cuts the estimated rows read for a room's week from 108 to 27 (`explain.txt`). Most of the gain comes from sending one query instead of many.
- **The student list slows down on late pages**, because MySQL still walks past the skipped rows. The test picks random pages, so this is included.
- **No cache was added.** Timetable reads already take a few milliseconds.
- **The cost of checking tokens was not measured separately.** It is included in all the new numbers.

## How it was measured

- Laptop: Intel i7-12650H (16 threads), 15 GB RAM, Linux, Java 21. The app, MySQL 8.0 and the load tool shared it, along with the owner's other programs.
- Data: 20,000 students, 1,000 teachers, 500 classrooms, 60,000 bookings, random seed 42, the same rows for both versions.
- Both versions: `-Xmx512m`, 10 database connections, 200 Tomcat threads, SQL and debug logging off. MySQL had a 256 MB buffer pool.
- SQL statements were counted by MySQL itself, over 50 requests sent one at a time (5 for the student list).
- Login tokens for the new version were fetched before timing started.

Repeat everything with:

```bash
bench/run.sh all     # about 50 minutes
bench/run.sh clean
```

## Limits

- The load tool competes with the server for the same CPU and there is no real network, so trust the comparison and not the absolute numbers.
- Simulated users wait for a reply before sending again. When a server slows down they send less, which makes a slow server look better than it is.
- Runs last seconds, not hours. They would not reveal a slow memory leak.
- Old and new were measured one after the other, not alternating. The old ceiling runs came after the main new runs and agree with the earlier old ones.
- The old room timetable also returned cancelled bookings and password hashes. The new one leaves both out, so part of that gain is a smaller response (63 KB to 34 KB).
- Both versions used the default pool of 10 connections. A larger pool was not tried.
