# InterviewPrep AI: Live Coding Round

A simulated technical coding interview. The candidate solves a DSA problem in an in-browser editor, runs code against
tests in a **secure Docker sandbox**, and an **AI interviewer** watches, asks questions, gives graded hints and writes a
**rubric-based evaluation**, the way a human interviewer at a product company would.

- Design: [docs/HLD.md](docs/HLD.md) (architecture, security model, trade-offs) and [docs/LLD.md](docs/LLD.md)
  (packages, schema, Kafka/REST/STOMP contracts, algorithms).

## Features

- **Phased interview** (≈45 min): INTRO (clarifying questions) → APPROACH (brute force, complexity, "can you do better?")
  → CODING → REVIEW (dry run, complexity, follow-up) → evaluation. Timer with 15- and 5-minute warnings.
- **AI interviewer** (Claude via Spring AI, or a scripted interviewer with no API key):
  - Replies stream token by token over WebSocket/STOMP.
  - Stays quiet unless triggered: idle for 5 min, 3 identical failures in a row, code heading in the wrong direction,
    time milestones, or a question from the candidate.
  - A solution-leak guard stops and regenerates any reply that starts writing code.
- **3-level hints**: guiding question → approach direction → plain-English steps. Each level lowers the problem-solving score.
- **Run / Submit**:
  - Run uses the sample tests; Submit uses all tests, and hidden inputs and outputs are never revealed.
  - Verdicts: `ACCEPTED`, `WRONG_ANSWER`, `TIME_LIMIT_EXCEEDED`, `MEMORY_LIMIT_EXCEEDED`, `RUNTIME_ERROR`, `COMPILATION_ERROR`.
  - Runtime and memory are reported per test.
  - Languages: Java 21 and Python 3.12.
- **Sandbox**:
  - Each submission runs in its own container with no network and a read-only root filesystem.
  - Runs as UID 1000 with every capability dropped.
  - Capped memory, CPU, PIDs, output, file size and wall time.
  - A dead-man-switch TTL removes the container even if the worker dies.
- **Async execution pipeline**: REST → Postgres → Kafka → horizontally scalable workers → Kafka → WebSocket push.
  Idempotent end to end; a sweeper and retry cover lost work.
- **Evaluation report**: six rubric scores with justifications, a hire verdict, strengths and top-3 improvements.
  Correctness comes from the judge, not the LLM, and rules cap the scores.
- **Progress tracking**: weak topics feed a spaced-repetition schedule; a session replay timeline shows code snapshots,
  messages, runs and hints.
- **Problem bank**: 16 original problems (5 easy, 7 medium, 4 hard, 157 tests) with reference solutions.
  Admin API to create and edit problems, and to **validate** a problem by running its reference solution through the
  sandbox.

## Architecture

```
 Browser (React + Monaco + STOMP)
    │  REST (JWT)            ▲ STOMP /topic/session/{id}: AI_MESSAGE_CHUNK, SUBMISSION_RESULT, TIMER_WARNING …
    ▼                        │
 interview-service :8080 ─── Postgres (system of record) · Redis (rate limits, interviewer trigger state)
    │  code-execution-requests (Kafka, tests inline)          ▲ code-execution-results (Kafka)
    ▼                                                          │
 execution-worker :8081 ×N ── Docker daemon ── sandbox-java:21 / sandbox-python:3.12 (one container per submission)
```

| Module | What it is |
|---|---|
| `backend/interview-service` | Spring Boot 4.2: auth, problem bank, sessions + phase state machine, submissions, AI interviewer, evaluation, STOMP |
| `backend/execution-worker` | Spring Boot 4.2: Kafka consumer, Docker sandbox, judge. Stateless; no database credentials. |
| `backend/execution-contract` | Kafka message records shared by both services |
| `sandbox/` | Sandbox images: runtime + `run.sh` (per-test runner) + `hold.sh` (PID 1) |
| `frontend/` | React 19 + Vite + TypeScript + Tailwind + Monaco + @stomp/stompjs |

## Tech stack

Java 21 · Spring Boot 4.2 (Web MVC, WebSocket/STOMP, Security OAuth2 resource server, Data JPA, Kafka, Data Redis) ·
Spring AI 2.1 (Anthropic) · PostgreSQL 16 + Flyway · Apache Kafka 4 (KRaft) · Redis 7 · Docker · React 19 · Vite ·
TypeScript · Tailwind 4 · Monaco · JUnit 5 · Testcontainers · ArchUnit · Awaitility.

## Quick start (everything in Docker)

Prerequisites: **Docker Desktop** (or Docker Engine) running. Nothing else is needed for this path.

```bash
# 1. Build the sandbox images candidate code runs in (once; ~1 GB download the first time)
./scripts/build-sandbox-images.sh            # Windows PowerShell: .\scripts\build-sandbox-images.ps1

# 2. Start infrastructure + both services + the web app
docker compose up --build -d

# 3. Open the app
#    http://localhost:3000         register an account and start an interview
#    http://localhost:8080/swagger-ui.html   API docs
```

- Admin login, for the problem bank page at `/admin`: `admin@interviewprep.local` / `admin12345`
  (override with `ADMIN_EMAIL` / `ADMIN_PASSWORD`).
- The first start of `interview-service` takes ~30 s: Flyway migrations and seeding of the 16 problems.
- To stop: `docker compose down` (add `-v` to also delete the database).

### End-to-end smoke test

With the stack running:

```bash
node scripts/smoke-test.mjs                          # against the API on :8080
API=http://localhost:3000 node scripts/smoke-test.mjs   # through the nginx front door
```

It registers a user and walks a whole interview:
- an infinite loop gets TLE;
- the reference solution gets ACCEPTED in the real sandbox;
- the starter code submitted as-is gets WRONG_ANSWER, with hidden test details not revealed;
- it takes a hint;
- an accepted Submit moves the session to REVIEW automatically;
- it ends the session and prints the evaluation report.

## Enabling the real AI interviewer (Claude)

Without configuration the **scripted interviewer** runs. It follows the same phase script, needs no key and makes no
network calls, so the full product works offline. To use Claude, create a `.env` next to `docker-compose.yml`:

```env
INTERVIEWPREP_CHAT_PROVIDER=anthropic
ANTHROPIC_API_KEY=sk-ant-...
ANTHROPIC_MODEL=claude-opus-5-5
```

Then `docker compose up -d interview-service`. If the model errors or times out, that turn falls back to the scripted
interviewer, and the evaluation falls back to a heuristic. The interview never stalls.

## Running for development (services on your machine)

Prerequisites: JDK 21, Node 20+, Docker (for infrastructure and sandboxes).

```bash
# Infrastructure only
docker compose up -d postgres redis kafka
./scripts/build-sandbox-images.sh

# Backend (two terminals). The local defaults in application.yml point at the compose infrastructure.
cd backend
./mvnw -q install -DskipTests
./mvnw -pl interview-service spring-boot:run      # :8080
./mvnw -pl execution-worker spring-boot:run       # :8081, uses the `docker` CLI on your PATH

# Frontend (dev server proxies /api and /ws to :8080)
cd frontend
npm install
npm run dev                                       # http://localhost:5173
```

Useful URLs: Swagger UI `http://localhost:8080/swagger-ui.html` · health `http://localhost:8080/actuator/health` ·
worker health, which shows Docker and free slots: `http://localhost:8081/actuator/health`.

## Tests

```bash
cd backend
./mvnw test        # unit tests: judge, comparators, docker flags, phase machine, triggers, scoring, leak guard, ArchUnit
./mvnw verify      # + integration tests (needs Docker):
                   #   - SandboxSecurityIT: real hostile programs in real containers (needs the sandbox images)
                   #   - interview-service ITs with Testcontainers (Postgres, Kafka, Redis) and a fake worker on Kafka
```

| Suite | Covers |
|---|---|
| `SandboxSecurityIT` (16) | - Correct and wrong answers<br>- Infinite loop → TLE<br>- `new int[Integer.MAX_VALUE]` → MLE<br>- Heap hog → MLE<br>- Thread bomb and fork bomb contained<br>- Network blocked<br>- Read-only filesystem<br>- Runs as UID 1000<br>- `System.exit(3)` → RE<br>- Output flood cut off<br>- 200k-number input<br>- Compile errors with editor line numbers<br>- No cross-test process leaks<br>- Python AC / CE / MLE |
| `CodingSessionFlowIT` | - Full interview via the REST API<br>- Hidden data never leaks<br>- Phase rules<br>- One active session per user<br>- Session privacy<br>- Duplicate Kafka results are idempotent<br>- Compile errors |
| `RealtimeIT` | - STOMP over a real WebSocket: JWT on CONNECT<br>- Subscribing to someone else's session gets disconnected<br>- Streamed AI replies |
| `ProblemBankIT`, `AuthIT` | - Seeding<br>- Admin CRUD + RBAC<br>- Reference-solution validation round trip |

The problem bank has its own checker, which compiles every reference solution with the local JDK and compares the
expected outputs: `./scripts/verify-problem-bank.sh` (`--write` regenerates `.out` files).

## Project structure

```
backend/
  execution-contract/   ExecutionRequest / ExecutionEvent / Verdict … (Kafka contract)
  execution-worker/     config · messaging · execution (orchestration, slots, dedupe) · sandbox (Docker CLI, limits,
                        reaper) · language (Java, Python) · judge (verdicts, comparators)
  interview-service/    auth · problem · session · submission · interviewer (llm, prompt, trigger, hint, guard) ·
                        evaluation · realtime · common
sandbox/                Dockerfiles + run.sh + hold.sh
frontend/               React app (pages: dashboard, interview room, report, replay, admin)
scripts/                sandbox image build, smoke test, problem-bank verifier and generator
docs/                   HLD.md, LLD.md
```

## Design decisions worth knowing (details in the HLD)

1. **Async execution through Kafka, not HTTP.** Runs take seconds and are CPU-heavy. Kafka gives back-pressure,
   horizontal worker scaling and redelivery if a worker crashes, and keeps API threads free.
2. **One container per submission, one `docker exec` per test.** The code is compiled once and each test's
   stdout/stderr is captured as its own stream, which the program can't forge. Hidden inputs are streamed one at a
   time and never sit on the container's disk.
3. **The judge runs in the worker JVM, outside the container.** Anything inside the container shares a UID with the
   hostile program.
4. **The worker holds no database credentials.** Requests carry the tests inline, so the host running untrusted code
   can't reach your data.
5. **Invariants live in the database.** Partial unique indexes enforce "one active session per user" and "one
   in-flight run per session". Compare-and-set UPDATEs handle phase changes, hints and result application.
6. **The interviewer is stateless.** Each turn is rebuilt from Postgres (rolling summary + last 12 messages + latest
   code and a diff), serialised per session on a task queue, and streamed under the message id it will be saved with.
7. **The LLM interprets; rules decide.** Correctness comes from the judge's pass rate, the approach score is capped by
   hint level, and the verdict comes from deterministic thresholds.

## Troubleshooting

- **Port already in use** (e.g. another project's Postgres on 5432): set `POSTGRES_HOST_PORT=5433` (and similar for
  the other ports) in `.env`; see `.env.example`.
- **Every run returns INTERNAL_ERROR**: the worker can't reach Docker or the images are missing. Check
  `http://localhost:8081/actuator/health` and the worker log ("Sandbox image ready: …"), then run
  `./scripts/build-sandbox-images.sh`.
- **Running the worker in Docker on Linux**: it mounts `/var/run/docker.sock` and runs as root to use it.
  In production, put a docker-socket-proxy (container and exec APIs only) or rootless Docker in front of it, on
  dedicated sandbox hosts.
- **Windows line endings**: `.gitattributes` keeps `*.sh`, `*.in` and `*.out` as LF, and the sandbox images strip CR
  from their scripts as a safety net.

## Roadmap (phase 6)

- Function-signature (LeetCode-style) harness via `starter_code.driver_code`.
- C++ and JavaScript runners: one `LanguageProfile` plus an image each.
- A warm container pool.
- gVisor (`--runtime=runsc`).
- A k6 load test with recorded throughput numbers.
- A STOMP broker relay for multi-instance WebSockets.
- Voice input for the approach phase.
