# AI Prompt and Use Record

This log records how AI was used across the assessment, what was accepted, edited, or rejected, and how each change was independently verified. (No credentials, secrets, or sensitive data are included.)

---

### 1. Assessment Breakdown & Java Spring Boot Starter Scaffolding
* **Prompt Summary:** Read `requirements.md`, summarize the assessment scope, and scaffold a minimal Java Spring Boot starter project (since no starter repository was provided).
* **AI Response Summary:** Proposed an in-memory Spring Boot 3.4.1 / Java 17 Maven project (`pom.xml`, `OfferingProperties`, `CourseRegistrationService` interface, stub `InMemoryCourseRegistrationService`, `CourseRegistrationController`, DTOs, and a `CourseWaitlistApplicationTests` smoke test).
* **Decision & Rationale:** **Accepted** the minimal in-memory structure and kept out databases, frontends, and policy engines to stay strictly within scope boundaries.
* **Files / Decisions Informed:** `pom.xml`, `CourseWaitlistApplication.java`, `OfferingProperties.java`, `CourseRegistrationService.java`, `CourseRegistrationController.java`, `model/*`, `application.properties`, `CourseWaitlistApplicationTests.java`.
* **Verification Evidence:** Ran `mvn -o test`; compiled cleanly on Java 17 and passed `CourseWaitlistApplicationTests` (1 test run, 0 failures, 0 errors).

### 2. Waitlist & Drop Policy Alignment
* **Prompt Summary:** Explain the policy tradeoffs around an ineligible learner reaching the front of the waitlist ("skip vs. retain") and calling `drop` for a waitlisted learner ("waitlist drop").
* **AI Response Summary:** Contrasted *Skip & Retain* vs. *Skip & Remove* (and *Enrolled-only Drop* vs. *Unified Drop*), recommending *Skip & Retain* and *Enrolled-only Drop*.
* **Decision & Rationale:** **Accepted** both recommendations. *Skip & Retain* preserves FIFO fairness when eligibility is temporarily unmet without blocking seats behind them, and *Enrolled-only Drop* keeps `drop` strictly tied to freeing an enrolled seat.
* **Files / Decisions Informed:** `DESIGN.md` (Sections 3 & 6), `InMemoryCourseRegistrationService.java`.
* **Verification Evidence:** Cross-checked policy consistency against Acceptance Criteria #3, #4, and #5 in `requirements.md`.

### 3. Design Specification Authoring & Simplification
* **Prompt Summary:** Draft `DESIGN.md` covering service boundary, data/API design, invariants, waitlist promotion, concurrency, and tradeoffs before coding—then simplify it so anyone can follow it visually without AI-style jargon.
* **AI Response Summary:** First draft used formal notation, dense tables, and heavy technical phrasing. Second draft rewrote it in plain language with ASCII flow diagrams for `enroll` and `drop` plus an Alice/Bob/Carol/Dave walkthrough.
* **Decision & Rationale:** **Rejected** the first overly formal draft; **Edited/Accepted** the plain-language version with flow diagrams so the rules and edge cases are immediately clear before writing code.
* **Files / Decisions Informed:** `DESIGN.md`.
* **Verification Evidence:** Reviewed `DESIGN.md` against all required specification topics in `requirements.md` and confirmed flow diagrams match the planned implementation order.

### 4. Incremental Implementation (`PrerequisiteEvaluator` → `enroll` → `drop`)
* **Prompt Summary:** Implement in small reviewable steps rather than all at once: (1) `PrerequisiteEvaluator`, (2) `enroll` + waitlist snapshot, (3) `drop` + Skip & Retain promotion.
* **AI Response Summary:**
  * Step 1 added `PrerequisiteEvaluator` and `InMemoryPrerequisiteEvaluator` using `ConcurrentHashMap`, trimming IDs/course codes and storing unmodifiable sets.
  * Step 2 implemented `enroll` under `ReentrantLock` with duplicate checks before prerequisite checks and `LinkedHashSet` FIFO waitlist storage.
  * Step 3 implemented `drop` (Enrolled-only Drop) and `promoteNextEligibleLearner()` scanning the waitlist via `Iterator` and retaining ineligible entries in place.
* **Decision & Rationale:** **Accepted with review** at each step. Verified that `lock.unlock()` is in `finally`, `capacity == 0` routes eligible learners to the waitlist, and duplicate checks run before `updateCompletedCourses` so duplicate calls never mutate stored prerequisite state.
* **Files / Decisions Informed:** `PrerequisiteEvaluator.java`, `InMemoryPrerequisiteEvaluator.java`, `InMemoryCourseRegistrationService.java`.
* **Verification Evidence:** Ran `mvn -o test` after each step (`1/1` passing after Steps 1, 2, and 3) and reviewed each method before advancing.

### 5. Unit, Concurrency & HTTP Controller Tests
* **Prompt Summary:** Build focused unit tests (`InMemoryCourseRegistrationServiceTest`), a concurrency test (`CourseRegistrationConcurrencyTest`), and HTTP endpoint tests (`CourseRegistrationControllerTest`).
* **AI Response Summary:** Added 11 unit tests covering all acceptance criteria, 2 multi-threaded tests using `ExecutorService` and `CountDownLatch`, and 3 `MockMvc` tests covering `200`/`400`/`404`/`409`/`422` HTTP mappings.
* **Decision & Rationale:** **Edited** `CourseRegistrationConcurrencyTest` after the first run failed with a 5-second timeout: the initial fixed thread pool (`12` / `10` threads) was smaller than `readyLatch` (`25` / `20` tasks), causing thread-pool starvation where queued tasks could never start until `startLatch` opened. Sized each pool to match the task count so all threads genuinely contend at `startLatch`.
* **Files / Decisions Informed:** `InMemoryCourseRegistrationServiceTest.java`, `CourseRegistrationConcurrencyTest.java`, `CourseRegistrationControllerTest.java`.
* **Verification Evidence:** Re-ran `mvn -o test` across all test classes: **17 tests run, 0 failures, 0 errors, 0 skipped** (`CourseWaitlistApplicationTests`: 1, `CourseRegistrationControllerTest`: 3, `CourseRegistrationConcurrencyTest`: 2, `InMemoryCourseRegistrationServiceTest`: 11).
