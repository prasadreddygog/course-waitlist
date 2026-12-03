# Course Waitlist - Design Document

This service manages registration for **one course offering** (for example, `CS-201` with 2 seats and prerequisite `CS-101`). Everything is kept in memory so the service is easy to run and test without a database.

## 1. How the Pieces Fit Together

```
  Client / Tests
        |
        v
  CourseRegistrationController      (REST endpoints: /enroll, /drop, /api/offering)
        |
        v
  InMemoryCourseRegistrationService (locks state, enforces rules, manages waitlist)
        |
        +---> enrolledLearners      (Set of enrolled student IDs)
        +---> waitlistedLearners    (FIFO queue of waiting student IDs)
        +---> PrerequisiteEvaluator (checks if a student completed CS-101)
```

### Endpoints
- `GET /api/offering` - returns capacity, enrolled students, and current waitlist
- `POST /api/offering/enroll` - enrolls a student or puts them on the waitlist
- `POST /api/offering/drop/{learnerId}` - drops an enrolled student and promotes the next eligible student

## 2. How Enroll Works

```
  enroll(student, completedCourses)
        |
        +--> blank ID? -------------------> INVALID_REQUEST
        |
        +--> already enrolled? -----------> ALREADY_ENROLLED (no change)
        |
        +--> already on waitlist? --------> ALREADY_WAITLISTED (no change)
        |
        +--> missing prerequisite? -------> PREREQUISITE_NOT_MET (no change)
        |
        +--> seat available? -- YES ------> add to enrolled (ENROLLED)
                     |
                    NO
                     v
             add to end of waitlist (WAITLISTED)
```

## 3. How Drop & Waitlist Promotion Work

Two key rules apply here:
1. **Enrolled-only drop:** `drop` only works for students who are currently **enrolled**. If someone is only on the waitlist (or not registered at all), `drop` returns `NOT_ENROLLED` and changes nothing.
2. **Skip & Retain:** When a seat opens, we check the waitlist from front to back. If the first person is no longer eligible, we **skip them for now but keep their spot in line**, and promote the next eligible person behind them.

```
  drop(student)
        |
        +--> blank ID? -------------------> INVALID_REQUEST
        |
        +--> not in enrolled list? -------> NOT_ENROLLED (no change)
        |
        +--> remove student from enrolled
                    |
                    v
        scan waitlist from front to back:
          - eligible? ---- YES --> move to enrolled (DROPPED_AND_PROMOTED)
          - not eligible? -------> leave in waitlist, check next person
          - reached end? --------> seat stays open (DROPPED)
```

### Quick Example (Capacity = 2)
- `Alice` and `Bob` are enrolled.
- Waitlist is `[Carol, Dave]` (`Carol` joined first, `Dave` second).
- Suppose `Carol` loses her prerequisite before a seat opens, and `Alice` drops:
  1. `Alice` is removed from enrolled.
  2. We check `Carol` -> ineligible -> **skip and keep `Carol` at the front**.
  3. We check `Dave` -> eligible -> **promote `Dave`** into the course.
  4. Final state: Enrolled = `[Bob, Dave]`, Waitlist = `[Carol]`.
  5. If `Carol` regains her prerequisite later and `Bob` drops, `Carol` is still at the front and gets promoted next.

## 4. Rules We Always Keep True

- Enrolled students never exceed the course capacity.
- A student cannot be enrolled and on the waitlist at the same time.
- A student cannot appear twice in the enrolled list or twice in the waitlist.
- Waitlist order stays first-in, first-out (FIFO).
- Failed, duplicate, or invalid requests never change the course state.

## 5. Thread Safety & Storage

- **In-memory only:** All data lives in memory (`LinkedHashSet` keeps insertion order and blocks duplicates). Restarting the app clears the state.
- **Locking:** One `ReentrantLock` wraps `enroll`, `drop`, and `getSnapshot`. If 20 requests arrive at the same time for 2 seats, they run one by one cleanly without overbooking or promoting the same student twice.

## 6. Assumptions & Limitations

- Only handles **one course offering** in a single running app (no database or multi-server sync).
- Waitlisted students cannot remove themselves using `drop` (that would need a separate `leave-waitlist` action later).
- Completed prerequisites are passed in the enroll request (and updated in memory) rather than pulled from an external student record system.
- Waitlist entries for students who stay ineligible remain in the queue unless cleared manually.
