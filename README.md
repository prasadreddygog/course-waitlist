# Course Waitlist Service

Focused Java 17 / Spring Boot 3.4.1 service implementing single-offering course enrollment, dropping, and FIFO waitlist promotion with an in-memory store.

## Prerequisites
- Java 17+
- Maven 3.9+

## Setup & Run Tests
From the `course-waitlist` directory:

```bash
mvn test
```

*(If running in an offline environment after initial dependency caching, use `mvn -o test`.)*

## Run the Application
```bash
mvn spring-boot:run
```

Default offering configuration ([src/main/resources/application.properties](./src/main/resources/application.properties)):
- `course.offering.id=CS-201`
- `course.offering.capacity=2`
- `course.offering.required-prerequisites=CS-101`

## REST Endpoints
- `GET /api/offering` — Returns offering config, enrolled learners, and current FIFO waitlist.
- `POST /api/offering/enroll` — Enrolls an eligible learner or adds them to the waitlist when full.
- `POST /api/offering/drop/{learnerId}` — Drops an enrolled learner and promotes the earliest eligible waitlisted learner (**Skip & Retain** + **Enrolled-only Drop**).

Example requests:
```bash
curl -s http://localhost:8080/api/offering

curl -s -X POST http://localhost:8080/api/offering/enroll \
  -H "Content-Type: application/json" \
  -d '{"learnerId":"alice","completedPrerequisites":["CS-101"]}'

curl -s -X POST http://localhost:8080/api/offering/drop/alice
```

## Documentation & Deliverables
- [DESIGN.md](./DESIGN.md) — Service boundary, API/data design, invariants, Skip & Retain / Enrolled-only Drop rules, and concurrency notes.
- [AI_LOG.md](./AI_LOG.md) — Prompts used, AI output summaries, accept/edit/reject decisions, and verification evidence.

## Known Limitations & Follow-Up Risks
- **In-memory single-JVM state:** Enrollment and waitlist data live only in memory and reset on restart; horizontal scaling would require database persistence with row locking or optimistic versioning.
- **Single course offering:** Configuration and locking assume one offering (`OfferingProperties`); multi-offering support would require keyed storage and per-offering locks.
- **No self-service waitlist withdrawal:** Under the **Enrolled-only Drop** rule, `drop` returns `NOT_ENROLLED` for waitlisted learners; adding a separate `leave-waitlist` endpoint would be a straightforward follow-up.
- **Caller-supplied prerequisites:** `EnrollRequest` supplies `completedPrerequisites` directly rather than querying an authoritative student transcript/identity service.
- **Retained ineligible waitlist entries:** Under **Skip & Retain**, learners who remain ineligible stay in the queue until promoted or cleared out-of-band, which could accumulate stale entries over time.
- **Case-sensitive IDs & no auth:** Learner IDs and course codes are trimmed of whitespace but compared case-sensitively, and HTTP endpoints omit authentication/authorization per assessment scope boundaries.

## Deliverables Checklist
- [x] Core service & concurrency-safe state transitions implemented (`InMemoryCourseRegistrationService`, `InMemoryPrerequisiteEvaluator`)
- [x] Automated tests (capacity, full/waitlist, duplicates, FIFO promotion, prerequisites + Skip & Retain, invalid/repeated drops, concurrency, REST endpoints)
- [x] [DESIGN.md](./DESIGN.md) completed
- [x] [AI_LOG.md](./AI_LOG.md) completed with prompts, accept/edit/reject decisions, and verification evidence
- [x] Setup/run instructions and limitations documented
