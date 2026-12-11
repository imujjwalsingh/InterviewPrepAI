# InterviewPrep AI: Live Coding Round, High-Level Design

Companion: [LLD.md](LLD.md) (packages, schemas, contracts, algorithms).

## 1. What we are building

A simulated technical coding interview. The candidate gets a DSA problem, talks it through with an
**AI interviewer**, writes code in an in-browser editor, runs it against tests in a **secure sandbox**,
and receives a **rubric-based evaluation** at the end. The differentiators are the interviewer behaviour,
the phased interview flow and the evaluation. The execution engine is the riskiest engineering piece,
because it runs untrusted code.

### Goals
- A realistic ~45-minute interview: INTRO → APPROACH → CODING → REVIEW → evaluation.
- Run/Submit with judge-quality verdicts (AC, WA, TLE, MLE, RE, CE) and per-test runtime and memory.
- An AI interviewer that stays quiet unless a real interviewer would speak (triggers), gives graded hints,
  and never hands out the solution.
- Deterministic correctness: scores that depend on test results come from the judge, not from the LLM.
- Works with **no LLM key** (scripted interviewer fallback), so the whole flow can be demoed and tested offline.

### Non-goals (for now)
- Function-signature (LeetCode-style) harnesses, C++/JS runners, warm container pools, gVisor (phase 6).
- Voice input; collaborative/multi-interviewer sessions.
- Horizontal scale-out of the WebSocket layer (designed for, not implemented; see §8).

## 2. Requirements

| Type | Requirement |
|---|---|
| Functional | Start a session by difficulty/topic/language; problem intro and clarifications; approach discussion; coding with Run (samples) and Submit (all tests, hidden inputs never revealed); 3-level hints that cost score; time warnings; end → evaluation report; replay timeline; weak-topic tracking; admin problem CRUD + reference-solution validation. |
| Security | User code is hostile. No network, no host FS access, bounded CPU, memory, PIDs, output and wall time, non-root, no capabilities. The execution host holds **no database credentials**. Hidden test data never reaches the browser. WebSocket topics are authorised per session owner. |
| Latency | Run feedback in ~2–6 s for Java (container start + javac dominate). AI first token < 2 s with a real provider. |
| Reliability | A worker crash must not lose a submission silently (redelivery + sweeper). Duplicate Kafka messages are harmless. LLM failure never blocks the interview or the judge. |
| Scale target | Hundreds of concurrent interviews; executions scale by adding workers (Kafka partitions = upper bound of parallel consumers). |

## 3. Architecture

```mermaid
flowchart LR
    subgraph Browser
        UI[React + Monaco<br/>chat · timer · results]
    end
    subgraph IS[interview-service :8080]
        REST[REST controllers]
        WS[STOMP /ws]
        SES[SessionService<br/>phase state machine + timer]
        AI[InterviewerService<br/>prompts · triggers · hints · guard]
        SUB[SubmissionService]
        RES[ExecutionResultListener]
        EVAL[EvaluationService<br/>+ WeakTopicTracker]
    end
    subgraph W[execution-worker :8081 ×N]
        L[ExecutionRequestListener]
        EX[ExecutionService<br/>slots · dedupe]
        SB[DockerSandbox]
        J[Judge]
    end
    PG[(PostgreSQL)]
    RD[(Redis)]
    K{{Kafka}}
    D[[Docker daemon<br/>sandbox-java / sandbox-python]]
    LLM[(Claude via Spring AI)]

    UI -- REST + JWT --> REST
    UI <-- STOMP over WebSocket --> WS
    REST --> SES & SUB & EVAL
    WS --> SES & AI
    SUB -- code-execution-requests --> K
    K --> L --> EX --> SB --> D
    EX --> J
    EX -- code-execution-results --> K
    K --> RES --> SUB
    RES -. domain event .-> AI
    AI --> LLM
    EVAL --> LLM
    SES & SUB & EVAL --> PG
    AI & SUB --> RD
```

Three deployables, plus one shared library:

| Component | Responsibility | State |
|---|---|---|
| **interview-service** (Spring Boot) | Auth (JWT), problem bank and admin, session lifecycle and timer, submissions, AI interviewer, evaluation, WebSocket push | PostgreSQL (system of record), Redis (rate limits, trigger state, locks) |
| **execution-worker** (Spring Boot, N replicas) | Consumes execution requests, runs code in ephemeral Docker containers, judges output, publishes results | **Stateless**. Needs only Kafka and the Docker socket. |
| **sandbox images** | `interviewprep/sandbox-java:21`, `interviewprep/sandbox-python:3.12`: runtime + `run.sh`, nothing else | n/a |
| **execution-contract** (jar) | Kafka message records + enums (`Verdict`, `Language`, …) shared by both services | n/a |

## 4. Key flows

### 4.1 Start a session
1. `POST /api/coding-sessions {difficulty, topic, language}`. The picker chooses a published problem matching
   difficulty and topic, preferring ones the user has not attempted. The dashboard lists weak topics that are due for
   review, and each has a "Practice" button that starts a session on that topic.
2. A partial unique index guarantees **one active session per user**. Starting a new one abandons the old.
3. The response contains the problem **without hidden data** (sample tests only, no reference solution).
4. The client connects STOMP and subscribes to `/topic/session/{id}`. The interviewer streams its intro.

### 4.2 Run / Submit (the async execution pipeline)

```mermaid
sequenceDiagram
    participant C as Client
    participant IS as interview-service
    participant DB as Postgres
    participant K as Kafka
    participant W as execution-worker
    participant D as Docker

    C->>IS: POST /run {code}
    IS->>IS: rate limit (Redis), phase check
    IS->>DB: insert submission QUEUED (partial unique index: one in-flight per session)
    IS-->>C: 202 {submissionId}
    IS->>K: ExecutionRequest (after commit; tests inline)
    K->>W: deliver (key = submissionId)
    W->>K: ExecutionEvent RUNNING
    K->>IS: RUNNING → status update → WS SUBMISSION_STATUS
    W->>D: docker run (locked-down; PID 1 = hold.sh dead-man switch)
    W->>D: docker exec: upload source, javac
    loop each test (samples first)
        W->>D: docker exec -i run.sh (stdin = test input)
        D-->>W: stdout, stderr, meta(exit, timeMs, memKb)
        W->>W: judge → verdict
    end
    W->>D: docker rm -f
    W->>K: ExecutionEvent COMPLETED {verdicts}
    K->>IS: persist results idempotently → WS SUBMISSION_RESULT
    IS->>IS: domain event → interviewer triggers (failure streak, accepted → REVIEW)
```

### 4.3 AI interviewer turn
Every AI turn is a **stateless function of (session state, event)**. The prompt is rebuilt from Postgres
each time: problem, hidden reference approach, phase, time left, hints used, a rolling conversation summary
plus the last 12 messages, the latest code (with a diff summary) and the latest results. This means any
instance can serve any session and nothing is lost on restart. Turns for one session run **serially** on a
per-session task queue, so the AI never talks over itself.

Tokens stream to `/topic/session/{id}` as `AI_MESSAGE_CHUNK`. A **solution-leak guard** inspects the
accumulated text while it streams. If it starts to look like code, streaming stops, the reply is regenerated
non-streaming under a stricter instruction (or replaced with a safe fallback), and `AI_MESSAGE_DONE` carries
the authoritative final text, which the client renders in place of the partial stream.

### 4.4 End and evaluation
`POST /end`, or the timer expiring, moves the session to `COMPLETED` (or `ABANDONED` if the user never ran any code).
Evaluation runs asynchronously:
1. **Facts** (deterministic): pass rate of the best Submit, accepted?, hints used and max level, time taken, run/submit counts.
2. **LLM draft** (structured output): scores 1–5 with one-line justifications for understanding, approach,
   code quality, complexity analysis and communication; strengths; improvement areas.
3. **Scoring policy** (deterministic): correctness is computed from the pass rate; the approach score is capped by
   hint level; the weighted overall score and the hire verdict are computed by rules.
4. Weak topics feed a spaced-repetition table (`topic_mastery`) shown on the dashboard, with due topics first.

## 5. Sandbox security model

Threat: the candidate's program is arbitrary code. It may try to reach the network, read secrets, fork-bomb,
fill memory or disk, flood output, run forever, escape the container, tamper with the judge, or exfiltrate hidden tests.

| Threat | Control |
|---|---|
| Network access / SSRF to internal services | `--network none` (only loopback exists) |
| Host or other users' files | No bind mounts at all; code arrives over `docker exec` stdin. `--read-only` root FS; writable `tmpfs` only for `/sandbox` (64 MB) and `/tmp` (16 MB, `noexec`) |
| Privilege escalation | `--user 1000:1000`, `--cap-drop ALL`, `--security-opt no-new-privileges`, default seccomp/AppArmor profiles |
| Fork bomb / thread bomb | `--pids-limit 64` (per container cgroup; *not* `--ulimit nproc`, which counts per UID across the whole host, so concurrent sandboxes would starve each other's JVM threads); `kill -9 -1` before every test purges leftovers |
| Memory exhaustion | `--memory` = problem limit + JVM headroom, `--memory-swap` equal (no swap); JVM `-Xmx` = problem limit, so heap overflows surface as a clean MLE |
| CPU hogging | `--cpus 1`; in-container `timeout -s KILL`; worker-side wall-clock deadline |
| Infinite run after worker crash | PID 1 is `hold.sh <ttl>` and the container runs with `--rm`, so it dies by itself (dead-man switch). As PID 1 it is immune to the between-test `kill -9 -1` and reaps orphans. A reaper removes expired labelled containers. |
| Output flooding (memory/log DoS) | Capture capped per stream (stdout cap scales with expected output size, stderr 64 KB); overflow kills the run → RE "Output limit exceeded". `--log-driver none`. |
| Disk filling | tmpfs size caps; `--ulimit fsize` |
| Hidden test exfiltration | Tests are streamed one at a time over exec stdin. Hidden inputs never sit on the container FS while other tests run. Samples run first, so no visible channel exists after hidden tests start. The API never returns hidden input, expected output or stdout. |
| Judge tampering | Output comparison and verdicts happen **in the worker JVM**, outside the container. The in-container meta line (timing/memory) is advisory. Authoritative limits are the kernel cgroup, `timeout` and the worker deadline. |
| Worker compromise blast radius | Worker has no DB or Redis credentials. Recommended production setup: dedicated sandbox hosts, a docker-socket-proxy limited to the container/exec APIs, and gVisor (`--runtime=runsc`). |

## 6. Data and messaging

| Store | Used for | Why |
|---|---|---|
| PostgreSQL | Users, problems, tests, sessions, messages, snapshots, submissions, results, hints, evaluations, topic mastery | Relational, transactional, partial unique indexes enforce invariants (one active session per user, one in-flight run per session) |
| Redis | Fixed-window rate limits (Lua), interviewer trigger state (hash per session, TTL), cross-instance intervention lock | High-churn, ephemeral, TTL-native |
| Kafka `code-execution-requests` (6 partitions) | Execution jobs | Decouples API threads from slow runs; natural back-pressure; horizontal worker scaling; redelivery on worker crash |
| Kafka `code-execution-results` (3 partitions) | RUNNING/COMPLETED events | Async result delivery to any interview-service instance |

Execution requests carry the test cases **inline** (zstd-compressed, topic `max.message.bytes` 8 MB). That keeps
the worker a pure function (request → result) with no DB access. The cost is larger messages, which are bounded
by per-problem test size limits.

## 7. Reliability and failure handling

| Failure | Behaviour |
|---|---|
| Worker crashes mid-run | Offset not committed → Kafka redelivers to another worker (at-least-once). The orphan container self-destructs. |
| Request lost before Kafka (publish failed after DB commit) | Publish failure marks the submission FAILED immediately. If the process died in between, the **sweeper** fails submissions stuck in QUEUED/RUNNING for > 3 min. The user can `retry` (same submissionId). |
| Duplicate request / result | Worker de-dupes recent ids. The result consumer applies a COMPLETED event only if the submission is not already DONE (conditional update) + `unique(submission_id, test_case_id)`. |
| Docker daemon down on a worker | Result = INTERNAL_ERROR (user can retry); health indicator goes DOWN. |
| LLM timeout or error | That turn falls back to the scripted interviewer; evaluation falls back to heuristic scores. Verdicts and correctness are never LLM-dependent. |
| Redis down | Rate limiter fails open; triggers are skipped (the AI stays quiet). |
| User closes the tab | Session continues server-side. Reloading resumes it (REST snapshot + WS resubscribe) until `ends_at`. On expiry, the session is COMPLETED and evaluated if any code was run, otherwise ABANDONED. |

## 8. Scalability notes
- **Workers:** throughput ≈ `workers × slots / avg_execution_time`. A Java Submit with 12 tests takes ~4–7 s, so one
  worker with 2 slots handles ~20 submits/min. Scale with more worker replicas (≤ partition count) on dedicated hosts.
- **interview-service:** stateless except the in-memory STOMP broker. To run several instances, either switch to a
  STOMP broker relay (RabbitMQ) or fan out events through Redis pub/sub. The result consumer would use a
  per-instance consumer group for the push path. Timer/heartbeat jobs are already multi-instance safe
  (compare-and-set updates + Redis lock).
- **LLM cost/latency:** the interviewer speaks only on triggers. The prompt is bounded (summary + last 12 messages +
  latest code ≤ 6 KB). Wrong-direction checks are rate-limited (≥ 3 min apart and ≥ 10 new lines of code).

## 9. Design decisions (and how to defend them)

| Decision | Alternatives | Why this one |
|---|---|---|
| Async execution via Kafka | Synchronous HTTP to a runner; in-process thread pool | Runs take seconds and are CPU-heavy. Kafka gives back-pressure, horizontal scaling, crash redelivery, and keeps API threads free. A thread pool would put untrusted execution on the API host. |
| One container per submission, `docker exec` per test | One container per test; one `docker run` with a loop script | Compile once (javac is the slowest step) and reuse the JVM image's warm page cache, while still capturing each test's stdout/stderr as a separate, unforgeable stream. A loop script would have to multiplex outputs through a channel the user's process can write to, and would put all hidden inputs on disk where the code can read them. |
| Docker CLI via `ProcessBuilder` behind a `ContainerRuntime` interface | docker-java | The exact security flags are visible, testable (unit test asserts every flag) and reproducible by hand. Streaming stdin for `exec` is trivial with a process and fiddly with docker-java's hijacked streams. The interface allows swapping in docker-java/gVisor/Firecracker later. |
| Tests inline in the Kafka message | Worker reads Postgres; worker calls an internal API | The sandbox host holds no DB credentials (least privilege) and the worker stays a pure function. Message size is bounded and compressed. |
| Judge inside the worker, not inside the container | Judge script inside the container | Anything inside the container shares a UID with the hostile process and can be tampered with. |
| Publish-after-commit + sweeper instead of an outbox | Transactional outbox | A code run is cheap to retry and not a financial event. An outbox would store MBs of test data per run. A lost publish shows up as FAILED within minutes, and the user can retry. |
| Interviewer as a stateless prompt rebuilt per turn | Provider-side conversation state | Any instance can serve any session, restarts are free, and context size is controlled (summary + window). |
| Deterministic scoring policy wrapping the LLM | Let the LLM grade everything | Reproducible and explainable verdicts. The LLM interprets; the judge and rules decide. |
| STOMP over WebSocket | SSE + REST; raw WebSocket | Bidirectional (chat, snapshots, phase acks), topic semantics, heartbeats and a mature client. SSE would need a second channel for client→server messages. |
| Scripted LLM fallback | Hard dependency on an API key | The product demos and its tests run offline. Production degrades gracefully on provider outages. |

## 10. Roadmap
Phase 6: function-signature harness (starter code + hidden driver per language), C++/JS runners, warm container pool
(pre-created locked-down containers, one per submission, never reused across users), gVisor, k6 load test with
recorded throughput, STOMP broker relay for multi-instance WebSockets, voice input for the approach phase.
