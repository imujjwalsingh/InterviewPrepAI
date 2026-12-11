# InterviewPrep AI: Live Coding Round, Low-Level Design

Companion to [HLD.md](HLD.md). This document is the contract between the backend, the worker and the frontend.

## 1. Repository layout

```
InterviewPrepAI/
├── backend/                         Maven multi-module (Spring Boot 4.2, Java 21)
│   ├── pom.xml                      parent: versions, plugin config, modules
│   ├── Dockerfile                   one image recipe, ARG MODULE selects the service
│   ├── execution-contract/          Kafka records + enums shared by both services (no Spring)
│   ├── interview-service/           REST + STOMP + AI interviewer + evaluation   (:8080)
│   └── execution-worker/            Kafka consumer + Docker sandbox + judge      (:8081)
├── sandbox/
│   ├── java/Dockerfile              interviewprep/sandbox-java:21
│   ├── python/Dockerfile            interviewprep/sandbox-python:3.12
│   ├── run.sh                       per-test runner copied into every sandbox image
│   └── hold.sh                      PID 1 of every sandbox: dead-man switch + zombie reaper
├── frontend/                        React 19 + Vite + TypeScript + Tailwind + Monaco + STOMP
├── scripts/                         build-sandbox-images.(sh|ps1), verify-problem-bank.sh, smoke-test.mjs,
│                                    problem-bank-generator/ (deterministic big-input generator)
├── docs/                            HLD.md, LLD.md
└── docker-compose.yml               postgres, redis, kafka, interview-service, execution-worker, frontend
```

## 2. Package structure

### 2.1 execution-contract: `com.interviewprep.contract`
```
contract
├── ExecutionTopics          topic names + partition counts (single source of truth)
├── ExecutionRequest         record: one job
├── TestCasePayload          record: one test inside a job
├── ExecutionEvent           record: RUNNING / COMPLETED event
├── TestResultPayload        record: verdict of one test
├── ExecutionPurpose         RUN | SUBMIT | VALIDATION
├── ExecutionEventType       RUNNING | COMPLETED
├── Verdict                  ACCEPTED, WRONG_ANSWER, TIME_LIMIT_EXCEEDED, MEMORY_LIMIT_EXCEEDED,
│                            RUNTIME_ERROR, COMPILATION_ERROR, INTERNAL_ERROR, SKIPPED
├── Language                 JAVA, PYTHON
└── ComparatorType           EXACT, TOKENS, UNORDERED_LINES, FLOAT_1E6
```

### 2.2 execution-worker: `com.interviewprep.worker`
```
worker
├── ExecutionWorkerApplication
├── config/        WorkerProperties (@ConfigurationProperties "worker"), KafkaConfig (topics, DLT error handler)
├── messaging/     ExecutionRequestListener (@KafkaListener), ExecutionEventPublisher
├── execution/     ExecutionService (orchestration), ExecutionSlots (Semaphore), RecentExecutions (dedupe LRU)
├── sandbox/       ContainerRuntime (port), DockerCliRuntime (ProcessBuilder impl), SandboxSpec,
│                  DockerCommands (builds argv; unit-tested for every security flag), ProcessRunner,
│                  ProcessResult, BoundedOutput, RunMeta (parses run.sh meta line), SandboxReaper,
│                  SandboxHealthIndicator
├── language/      LanguageProfile (port), JavaProfile, PythonProfile, LanguageProfiles (registry)
└── judge/         Judge (meta + output → Verdict), OutputComparator, OutputNormalizer
```

### 2.3 interview-service: `com.interviewprep.interview`
```
interview
├── InterviewServiceApplication
├── common/
│   ├── config/       ClockConfig (+JPA auditing), WebConfig (resolvers, interceptors), OpenApiConfig, AsyncConfig
│   ├── error/        ApiException + subclasses, GlobalExceptionHandler, ProblemDetails (RFC 9457)
│   ├── persistence/  BaseEntity (UUIDv7 + createdAt)
│   ├── ratelimit/    @RateLimited, RateLimitInterceptor, RedisRateLimiter (Lua), RateLimitProperties
│   └── security/     @CurrentUserId + resolver
├── auth/             domain(User, Role) · repository · security(SecurityConfig, SecurityProperties,
│                     JwtTokenService, ProblemSecurityHandlers) · service(AuthService, AdminBootstrap) · web(+dto)
├── problem/          domain(Problem, TestCase, StarterCode, Difficulty, ProblemStatus, ValidationStatus)
│                     · repository · service(ProblemCatalogService, ProblemAdminService, ProblemPicker,
│                     ProblemSeeder, StarterTemplates) · web(CatalogController, ProblemAdminController, dto)
├── realtime/         WebSocketConfig, StompAuthChannelInterceptor, SessionAccessChecker (port),
│                     SessionEventPublisher, SessionEvent, SessionEventType
├── session/          domain(CodingSession, Phase, EndReason, SessionMessage, MessageRole, CodeSnapshot,
│                     SnapshotTrigger, HintUsage, EvaluationStatus) · repository
│                     · service(SessionService, PhaseStateMachine, SessionTimerJob, SessionViewAssembler,
│                     events: PhaseChangedEvent, UserMessagePostedEvent, CodeSnapshotTakenEvent,
│                     TimeMilestoneEvent, SessionEndedEvent, SessionStartedEvent)
│                     · web(CodingSessionController, SessionSocketController, dto)
├── submission/       domain(Submission, SubmissionResult, SubmissionType, SubmissionStatus) · repository
│                     · service(SubmissionService, ExecutionRequestFactory, SubmissionSweeper,
│                     SubmissionCompletedEvent) · messaging(ExecutionRequestPublisher, ExecutionResultListener,
│                     KafkaConfig) · web(SubmissionController, dto)
├── interviewer/      InterviewerService (event handlers → AI turns), SessionTaskQueue (per-session serial executor),
│                     InterviewerHeartbeat (idle checks)
│                     llm/      InterviewerLlm (port), SpringAiInterviewerLlm, ScriptedInterviewerLlm, LlmConfig,
│                               LlmPrompt, DirectionAssessment, EvaluationDraft
│                     prompt/   InterviewContext, InterviewContextBuilder, Prompts, InterviewerAction
│                     trigger/  InterventionPolicy (pure), TriggerState, TriggerStateStore (Redis), Intervention
│                     hint/     HintService, HintPolicy
│                     guard/    SolutionLeakGuard
└── evaluation/       domain(Evaluation, HireVerdict, RubricDimension, TopicMastery) · repository
                      · service(EvaluationService, ScoringPolicy, EvaluationFacts, HeuristicEvaluator,
                      WeakTopicTracker, ReplayService) · web(EvaluationController, MeController, dto)
```

**Module dependency rules** (enforced by `ArchitectureTest`):
`common` ← everything; `realtime` → common, auth (JWT decoding only); `problem` → common; `session` → problem, realtime;
`submission` → session, problem, realtime; `interviewer` → session, submission, problem, realtime;
`evaluation` → everything above. No cycles. Cross-module calls go through `<module>.service` only.
Upstream modules notify downstream ones via Spring application events (e.g. `SubmissionCompletedEvent` is consumed
by `interviewer`; `SessionEndedEvent` by `evaluation`), so there are no back-references. `realtime` needs to know
who owns a session but must not depend on `session`, so it defines the `SessionAccessChecker` port, which `session` implements.

## 3. Data model (PostgreSQL, Flyway `V1__init.sql`)

```mermaid
erDiagram
    users ||--o{ coding_sessions : runs
    problems ||--o{ test_cases : has
    problems ||--o{ starter_code : has
    problems ||--o{ coding_sessions : "asked in"
    coding_sessions ||--o{ session_messages : transcript
    coding_sessions ||--o{ code_snapshots : timeline
    coding_sessions ||--o{ submissions : runs
    coding_sessions ||--o{ hint_usages : hints
    coding_sessions ||--o| evaluations : report
    submissions ||--o{ submission_results : "per test"
    users ||--o{ topic_mastery : tracks
```

| Table | Key columns / constraints |
|---|---|
| `users` | email unique, password_hash (bcrypt, `{bcrypt}` prefix), role `USER|ADMIN` |
| `problems` | slug unique; statement, constraints (markdown); difficulty; tags `jsonb` (GIN index); time_limit_ms; memory_limit_mb; comparator_type; reference_solution; reference_approach; expected_time/space_complexity; hints `jsonb` [L1,L2,L3]; follow_ups `jsonb`; status `DRAFT|PUBLISHED|ARCHIVED`; validation_status `NOT_VALIDATED|PENDING|PASSED|FAILED`; `version` (optimistic lock) |
| `test_cases` | problem_id FK cascade; input; expected_output; is_sample; order_no; `unique(problem_id, order_no)` |
| `starter_code` | `unique(problem_id, language)`; code; driver_code (phase 2 harness) |
| `coding_sessions` | user_id, problem_id, language, difficulty, requested_topic, target_company; phase; started_at, **ends_at**, ended_at, end_reason; counters hints_used, max_hint_level, run_count, submit_count; approach_summary; conversation_summary + summarized_message_count; latest_code; warned_15, warned_5; evaluation_status `NONE|PENDING|READY|FAILED`; final_verdict. **Partial unique index `(user_id) WHERE phase IN (active phases)`** = one active session per user. |
| `session_messages` | session_id, role `AI|USER|SYSTEM`, content, phase, created_at |
| `code_snapshots` | session_id, code, code_hash (sha-256), trigger `RUN|SUBMIT|IDLE`, created_at |
| `submissions` | session_id (nullable for VALIDATION), problem_id, user_id, type `RUN|SUBMIT|VALIDATION`, language, code, status `QUEUED|RUNNING|DONE|FAILED`, overall_verdict, passed_count, total_count, compile_output, attempts, created/started/completed_at. **Partial unique index `(session_id) WHERE status IN ('QUEUED','RUNNING')`** = one in-flight run per session, race-free. |
| `submission_results` | submission_id FK cascade, test_case_id, order_no, is_hidden, verdict, runtime_ms, memory_kb, stdout, stderr (sample tests only); `unique(submission_id, test_case_id)` |
| `hint_usages` | `unique(session_id, level)` |
| `evaluations` | session_id unique; status; scores_json, stats_json; overall_score; verdict `STRONG_HIRE|HIRE|LEAN_NO|NO_HIRE`; strengths/improvements/weak_topics jsonb; summary; generated_by |
| `topic_mastery` | `unique(user_id, topic)`; attempts, struggles, streak, mastery_score (EMA 0–100), last_practiced_at, next_review_at |

All ids are UUIDv7 (time-ordered, non-guessable). Timestamps are `timestamptz` (UTC).

## 4. Session state machine

```mermaid
stateDiagram-v2
    [*] --> INTRO : start
    INTRO --> APPROACH : user "Ready to discuss approach"
    APPROACH --> CODING : user "Start coding"
    INTRO --> CODING : user skips ahead
    CODING --> REVIEW : user "Done coding" / Submit ACCEPTED (auto)
    REVIEW --> CODING : user "Back to code"
    INTRO --> COMPLETED : end / time up
    APPROACH --> COMPLETED : end / time up
    CODING --> COMPLETED : end / time up
    REVIEW --> COMPLETED : end / time up
    INTRO --> ABANDONED : time up, no code ever run
    APPROACH --> ABANDONED : time up, no code ever run
    CODING --> ABANDONED : time up, no code ever run
    COMPLETED --> [*]
    ABANDONED --> [*]
```

- `PhaseStateMachine.canTransition(from, to)` is a pure function with an explicit allowed-transition table.
- Persisting a transition is a SQL **compare-and-set**: `UPDATE coding_sessions SET phase=:to, phase_changed_at=:now WHERE id=:id AND phase=:from`.
  0 rows updated means someone else won, so concurrent transitions can't both apply.
- Run is allowed in APPROACH (scratch testing), CODING and REVIEW. Submit is allowed in CODING and REVIEW.
- `SessionTimerJob` (every 10 s): sends `TIMER_WARNING` at 15 and 5 minutes left (CAS on `warned_15`/`warned_5` flags, so it runs
  exactly once across instances) and expires sessions past `ends_at` + 30 s grace.

## 5. Execution worker design

### 5.1 Lifecycle of one execution
```
ExecutionRequestListener.onMessage(json)
  └─ ExecutionService.execute(request)
       ├─ RecentExecutions.firstTime(executionId)?  else skip (duplicate delivery to this instance)
       ├─ publish ExecutionEvent RUNNING
       ├─ ExecutionSlots.acquire()                   Semaphore(worker.max-parallel-executions)
       ├─ profile = LanguageProfiles.of(request.language)
       ├─ container = runtime.start(SandboxSpec)     docker run -d … /opt/sandbox/hold.sh <ttl>
       ├─ runtime.writeFile(container, profile.sourcePath(code), code)
       ├─ if profile.compileCommand present: runtime.exec(compile) → COMPILATION_ERROR on non-zero
       ├─ for test in tests sorted by (hidden, orderNo):      samples first
       │     if aborted → SKIPPED
       │     r = runtime.exec(run.sh <limitMs> <runCommand…>, stdin = test.input, deadline)
       │     verdict = Judge.judge(r, test, limits, profile)
       │     abort after `stop-after-timeouts` TLEs (Submit only)
       ├─ overall = first non-ACCEPTED verdict in order, else ACCEPTED
       └─ finally: runtime.remove(container); slots.release()
  └─ publish ExecutionEvent COMPLETED; then the listener's offset is committed (ack mode RECORD)
```

### 5.2 The container (Java example)
```
docker run -d --rm
  --name sbx-<executionId>  --label interviewprep.sandbox=true  --label interviewprep.expires-at=<epochSec>
  --network none
  --memory 512m --memory-swap 512m          (problem memoryLimitMb + language overhead, min 384m)
  --cpus 1  --pids-limit 64
  --read-only
  --tmpfs /sandbox:rw,nosuid,nodev,noexec,size=64m,uid=1000,gid=1000,mode=0700
  --tmpfs /tmp:rw,nosuid,nodev,noexec,size=16m,uid=1000,gid=1000,mode=1777
  --user 1000:1000  --cap-drop ALL  --security-opt no-new-privileges
  --ulimit nofile=256:256 --ulimit fsize=33554432:33554432 --ulimit core=0
  --log-driver none
  --workdir /sandbox
  interviewprep/sandbox-java:21  /opt/sandbox/hold.sh <ttl>
```
`ttl = 20 s + Σ(timeLimit + startupAllowance + 2 s)` capped at 300 s. PID 1 is `hold.sh`, a shell loop that sleeps
second by second until the TTL is reached:
- **Dead-man switch:** if the worker dies, the loop ends, and `--rm` deletes the container.
- **Purge-proof:** the kernel never delivers `kill(-1)` (or an in-namespace SIGKILL) to a PID namespace's init, so the
  between-test purge can't take the container down.
- **Reaps orphans:** the shell waits for any child, so orphaned processes don't pile up as zombies.

> Lesson from the integration tests: the first design used `--init` + `sleep <ttl>`. There tini is PID 1 and `sleep` is
> only its child, so `kill -9 -1` killed `sleep`, tini exited, and every container died during its first test.
> `DockerCommandsTest` now fails if `--init` comes back.

`--ulimit nproc` is deliberately not used: RLIMIT_NPROC counts processes per UID *across the host*, and every sandbox
runs as UID 1000. Concurrent sandboxes would exhaust it with ordinary JVM threads. `--pids-limit` is per container.

### 5.3 Upload, compile, run
| Step | Command (argv, no shell interpolation of user data) | Worker deadline |
|---|---|---|
| upload | `docker exec -i <c> sh -c 'mkdir -p /sandbox/src /sandbox/out && cat > "/sandbox/src/$1"' sh Main.java` (code on stdin) | 10 s |
| compile (Java) | `docker exec <c> timeout -s KILL 15s javac -J-Xmx256m -J-XX:+UseSerialGC -J-XX:TieredStopAtLevel=1 -encoding UTF-8 -nowarn -d /sandbox/out /sandbox/src/Main.java` | 20 s |
| compile (Python) | `docker exec <c> timeout -s KILL 10s python3 -m py_compile /sandbox/src/main.py` | 15 s |
| run test | `docker exec -i <c> /opt/sandbox/run.sh <limitMs> java -XX:+UseSerialGC -XX:-UsePerfData -Xss64m -Xms16m -Xmx<mem>m -cp /sandbox/out <MainClass>` (test input on stdin) | limit + allowance + 2 s |

The file name and main class come from the code (`public class X`, optional `package p;`) and are validated against
`[A-Za-z_$][A-Za-z0-9_$]*`. javac output is cleaned with `^/sandbox/src/X.java:(\d+): ` → `Line N: `.

`run.sh` (in every sandbox image):
```sh
#!/bin/sh
# usage: run.sh <timeLimitMs> <command...>   stdin/stdout pass through to the program.
LIMIT_MS="$1"; shift
kill -9 -1 2>/dev/null                       # purge processes left behind by previous tests (not PID 1, not us)
LIMIT_S="$((LIMIT_MS / 1000)).$(printf '%03d' $((LIMIT_MS % 1000)))"
START=$(date +%s%N)
/usr/bin/time -f '%M' -o /tmp/.rss timeout -s KILL "${LIMIT_S}s" "$@"
CODE=$?
END=$(date +%s%N)
RSS=$(tail -n 1 /tmp/.rss 2>/dev/null)
printf '\n__SANDBOX_META__ exit=%s timeMs=%s memKb=%s\n' "$CODE" "$(((END - START) / 1000000))" "${RSS:-0}" >&2
```

### 5.4 Judge: from raw result to verdict
`effectiveLimit = timeLimitMs + profile.startupAllowanceMs` (Java 400 ms, Python 100 ms).

| Condition (evaluated in order) | Verdict |
|---|---|
| worker deadline hit (exec didn't return) | TIME_LIMIT_EXCEEDED |
| stdout over capture cap | RUNTIME_ERROR "Output limit exceeded" |
| meta missing | RUNTIME_ERROR (container-level kill) |
| exit 137/124 and timeMs ≥ effectiveLimit | TIME_LIMIT_EXCEEDED |
| exit 137 and timeMs < effectiveLimit | MEMORY_LIMIT_EXCEEDED (cgroup OOM killer) |
| exit ≠ 0 and `profile.isOutOfMemory(stderr)` (`OutOfMemoryError: Java heap space` / `Requested array size` / Python `MemoryError`) | MEMORY_LIMIT_EXCEEDED |
| exit ≠ 0 | RUNTIME_ERROR |
| comparator(expected, actual) | ACCEPTED / WRONG_ANSWER |

Comparators (after `\r\n → \n`, trailing whitespace stripped per line, trailing blank lines dropped):
`EXACT` line-by-line equality; `TOKENS` whitespace-insensitive token equality; `UNORDERED_LINES` multiset of lines;
`FLOAT_1E6` token-wise, numeric tokens equal within abs/rel 1e-6.

Capture caps: stdout = `min(4 MB, max(64 KB, 2 × expected + 1 KB))`, stderr = 64 KB. Only **sample** tests return
stdout/stderr to interview-service, truncated to 8 KB each. Hidden tests return verdict, runtime and memory only.

### 5.5 Concurrency, idempotency, cleanup
- Kafka listener concurrency = `worker.consumer-concurrency` (default 2). `max.poll.records=1`, `max.poll.interval.ms=600000`.
  Each listener thread blocks on its job, so Kafka holds the backlog (back-pressure, no unbounded queue).
- `ExecutionSlots` caps concurrent containers per host independently of consumer count.
- `RecentExecutions`: bounded LRU of executionIds already completed on this instance → skip duplicate deliveries.
  Cross-instance duplicates are harmless because results are applied idempotently by interview-service.
- `SandboxReaper` (startup + every 60 s): `docker ps -a --filter label=interviewprep.sandbox=true` and remove the expired ones.

## 6. Kafka contracts

Topics (`ExecutionTopics`): `code-execution-requests` (6 partitions, `max.message.bytes=8388608`),
`code-execution-results` (3 partitions), DLTs `<topic>.DLT`. JSON, UTF-8, string keys. Producers: `acks=all`,
idempotence on, `compression.type=zstd`, `max.request.size=8388608`.

**ExecutionRequest** (key = executionId)
```json
{
  "executionId": "0193f0c4-…",          // = submissions.id
  "purpose": "RUN",                      // RUN | SUBMIT | VALIDATION
  "sessionId": "0193f0c1-…",            // null for VALIDATION
  "problemId": "0193e…",
  "language": "JAVA",
  "sourceCode": "public class Main { … }",
  "timeLimitMs": 2000,
  "memoryLimitMb": 256,
  "comparator": "EXACT",
  "testCases": [
    {"testCaseId": "…", "orderNo": 1, "input": "4\n1 2 3 4\n", "expectedOutput": "10\n", "hidden": false}
  ],
  "requestedAt": "2026-11-25T10:00:00Z"
}
```

**ExecutionEvent** (key = executionId)
```json
{
  "executionId": "…", "purpose": "SUBMIT", "sessionId": "…", "type": "COMPLETED",   // or RUNNING
  "overallVerdict": "WRONG_ANSWER",
  "compileOutput": null,                 // cleaned compiler output when COMPILATION_ERROR
  "results": [
    {"testCaseId": "…", "orderNo": 1, "hidden": false, "verdict": "ACCEPTED", "runtimeMs": 212,
     "memoryKb": 41234, "stdout": "10\n", "stderr": "", "message": null},
    {"testCaseId": "…", "orderNo": 3, "hidden": true, "verdict": "WRONG_ANSWER", "runtimeMs": 230,
     "memoryKb": 40112, "stdout": null, "stderr": null, "message": null}
  ],
  "workerId": "worker-7f9c", "occurredAt": "…"
}
```

## 7. REST API (interview-service, base `/api`, JSON, JWT `Authorization: Bearer`)

Errors are RFC 9457 `application/problem+json`: `{status, title, detail, code, requestId, timestamp, errors?}`.
Stable `code`s: `VALIDATION_FAILED, UNAUTHENTICATED, FORBIDDEN, NOT_FOUND, EMAIL_TAKEN, INVALID_CREDENTIALS,
RATE_LIMITED, SESSION_NOT_ACTIVE, INVALID_PHASE_TRANSITION, PHASE_NOT_ALLOWED, SUBMISSION_IN_PROGRESS,
NO_PROBLEM_AVAILABLE, HINTS_EXHAUSTED, LANGUAGE_NOT_SUPPORTED, CODE_TOO_LARGE`.

### Auth
| Method | Path | Body → Response |
|---|---|---|
| POST | `/auth/register` | `{email, password (8-100), name}` → 201 `AuthResponse` |
| POST | `/auth/login` | `{email, password}` → 200 `AuthResponse` |
| GET | `/auth/me` | → `UserView` |

`AuthResponse = {accessToken, expiresAt, user: UserView}`, `UserView = {id, email, name, role: "USER"|"ADMIN"}`.

### Catalog and setup
| GET | `/coding-sessions/options` | → `{difficulties: ["EASY","MEDIUM","HARD"], topics: [{topic, count}], languages: [{id:"JAVA", label:"Java 21", enabled:true}], defaultDurationMin: 45}` |

### Sessions
| Method | Path | Body → Response |
|---|---|---|
| POST | `/coding-sessions` | `{difficulty, topic?: string|null, language, targetCompany?: string}` → 201 `SessionView` |
| GET | `/coding-sessions` | → `SessionSummary[]` (newest first, max 50) |
| GET | `/coding-sessions/active` | → 200 `SessionSummary` or 204 |
| GET | `/coding-sessions/{id}` | → `SessionView` |
| POST | `/coding-sessions/{id}/phase` | `{targetPhase}` → `SessionView` (REST twin of WS `PHASE_ACK`) |
| POST | `/coding-sessions/{id}/messages` | `{content}` → 202 (REST twin of WS `USER_MESSAGE`) |
| POST | `/coding-sessions/{id}/snapshots` | `{code}` → 202 (REST twin of WS `CODE_SNAPSHOT`) |
| POST | `/coding-sessions/{id}/run` | `{code}` → 202 `SubmissionView` (status QUEUED) |
| POST | `/coding-sessions/{id}/submit` | `{code}` → 202 `SubmissionView` |
| GET | `/coding-sessions/{id}/submissions` | → `SubmissionView[]` (newest first) |
| GET | `/coding-sessions/{id}/submissions/{submissionId}` | → `SubmissionView` (polling fallback) |
| POST | `/coding-sessions/{id}/submissions/{submissionId}/retry` | → 202 `SubmissionView` (only when FAILED) |
| POST | `/coding-sessions/{id}/hint` | → 200 `HintView` |
| POST | `/coding-sessions/{id}/end` | → 202 `SessionView` (phase COMPLETED, evaluationStatus PENDING) |
| GET | `/coding-sessions/{id}/evaluation` | → `EvaluationView` (status PENDING until ready) |
| GET | `/coding-sessions/{id}/replay` | → `ReplayView` |
| GET | `/me/weak-topics` | → `WeakTopicView[]` |

```ts
type Phase = "INTRO" | "APPROACH" | "CODING" | "REVIEW" | "COMPLETED" | "ABANDONED";
type Verdict = "ACCEPTED" | "WRONG_ANSWER" | "TIME_LIMIT_EXCEEDED" | "MEMORY_LIMIT_EXCEEDED"
             | "RUNTIME_ERROR" | "COMPILATION_ERROR" | "INTERNAL_ERROR" | "SKIPPED";

interface SessionView {
  id: string; phase: Phase; language: "JAVA" | "PYTHON"; difficulty: "EASY" | "MEDIUM" | "HARD";
  requestedTopic: string | null; targetCompany: string | null;
  startedAt: string; endsAt: string; endedAt: string | null; endReason: "USER_ENDED" | "TIME_UP" | "ABANDONED" | "REPLACED" | null;
  durationLimitMin: number; hintsUsed: number; maxHints: 3;
  runCount: number; submitCount: number;
  evaluationStatus: "NONE" | "PENDING" | "READY" | "FAILED"; finalVerdict: HireVerdict | null;
  problem: ProblemView;
  messages: MessageView[];            // full transcript, oldest first
  latestCode: string | null;          // last snapshot; client falls back to problem.starterCode
  latestSubmission: SubmissionView | null;
}
interface ProblemView {
  id: string; slug: string; title: string; statement: string /*markdown*/; constraints: string /*markdown*/;
  difficulty: string; tags: string[]; timeLimitMs: number; memoryLimitMb: number;
  sampleTests: { id: string; orderNo: number; input: string; expectedOutput: string }[];
  starterCode: string;                // for the session language
}
interface MessageView { id: string; role: "AI" | "USER" | "SYSTEM"; content: string; phase: Phase; createdAt: string }
interface SessionSummary { id: string; problemTitle: string; difficulty: string; tags: string[]; language: string;
  phase: Phase; startedAt: string; endsAt: string; endedAt: string | null; evaluationStatus: string; finalVerdict: HireVerdict | null }

interface SubmissionView {
  id: string; type: "RUN" | "SUBMIT"; status: "QUEUED" | "RUNNING" | "DONE" | "FAILED";
  overallVerdict: Verdict | null; passedCount: number | null; totalCount: number | null;
  compileOutput: string | null; createdAt: string; completedAt: string | null;
  results: TestResultView[];          // ordered by orderNo
}
interface TestResultView {
  testCaseId: string; orderNo: number; hidden: boolean; verdict: Verdict;
  runtimeMs: number | null; memoryKb: number | null;
  input: string | null; expectedOutput: string | null;   // only for sample tests
  stdout: string | null; stderr: string | null;          // only for sample tests
  message: string | null;                                // sample tests only, e.g. "Output limit exceeded", "Exit code 3"
}
interface HintView { level: 1 | 2 | 3; content: string; hintsUsed: number; remaining: number }

type HireVerdict = "STRONG_HIRE" | "HIRE" | "LEAN_NO" | "NO_HIRE";
interface EvaluationView {
  sessionId: string; status: "PENDING" | "READY" | "FAILED";
  verdict: HireVerdict | null; overallScore: number | null;   // 1.0 - 5.0
  scores: { dimension: "PROBLEM_UNDERSTANDING" | "APPROACH" | "CORRECTNESS" | "CODE_QUALITY" | "COMPLEXITY_ANALYSIS" | "COMMUNICATION";
            label: string; score: number; justification: string }[];
  stats: { testsPassed: number; testsTotal: number; accepted: boolean; hintsUsed: number; maxHintLevel: number;
           timeTakenMin: number; runs: number; submits: number;
           expectedComplexity: string | null } | null;
  strengths: string[]; improvements: string[]; weakTopics: string[]; summary: string | null;
  generatedBy: string | null; createdAt: string | null;
}
interface ReplayView {
  sessionId: string; problemTitle: string; startedAt: string; endedAt: string | null;
  events: ReplayEvent[];              // sorted by at
}
interface ReplayEvent {
  at: string; kind: "MESSAGE" | "SNAPSHOT" | "SUBMISSION" | "HINT";
  role?: "AI" | "USER" | "SYSTEM"; phase?: Phase; content?: string;          // MESSAGE, HINT (content), SNAPSHOT (code)
  trigger?: "RUN" | "SUBMIT" | "IDLE";                                         // SNAPSHOT
  submissionType?: "RUN" | "SUBMIT"; verdict?: Verdict | null; passedCount?: number | null; totalCount?: number | null;
  level?: number;                                                              // HINT
}
interface WeakTopicView { topic: string; attempts: number; struggles: number; masteryScore: number;
  lastPracticedAt: string | null; nextReviewAt: string | null; due: boolean }
```

### Admin (role ADMIN)
| Method | Path | Body → Response |
|---|---|---|
| GET | `/admin/problems` | → `ProblemAdminSummary[]` `{id, slug, title, difficulty, tags, status, validationStatus, testCount, sampleCount}` |
| GET | `/admin/problems/{id}` | → `ProblemAdminView` (everything incl. reference solution and starter code) |
| POST | `/admin/problems` | `ProblemUpsertRequest` → 201 `ProblemAdminView` |
| PUT | `/admin/problems/{id}` | `ProblemUpsertRequest` → `ProblemAdminView` |
| DELETE | `/admin/problems/{id}` | → 204 (archives) |
| GET | `/admin/problems/{id}/testcases` | → `TestCaseView[]` `{id, orderNo, input, expectedOutput, sample}` |
| POST | `/admin/problems/{id}/testcases` | `{input, expectedOutput, sample, orderNo?}` → 201 `TestCaseView` |
| PUT | `/admin/problems/{id}/testcases/{tcId}` | same body → `TestCaseView` |
| DELETE | `/admin/problems/{id}/testcases/{tcId}` | → 204 |
| POST | `/admin/problems/{id}/validate` | → 202 `{submissionId}`: runs the reference solution on all tests in the sandbox |

`ProblemUpsertRequest = {slug, title, statement, constraints, difficulty, tags[], timeLimitMs, memoryLimitMb,
comparatorType, referenceSolution, referenceApproach, expectedTimeComplexity, expectedSpaceComplexity,
hints[3], followUps[], starterCode: {JAVA?: string, PYTHON?: string}, status}`.

## 8. WebSocket (STOMP) contract

- Endpoint: `ws(s)://<host>/ws` (native WebSocket, no SockJS). CONNECT frame header `Authorization: Bearer <jwt>`.
- `StompAuthChannelInterceptor` validates the JWT on CONNECT (same `JwtDecoder` as REST) and sets the principal.
  On SUBSCRIBE to `/topic/session/{id}` it checks ownership via `SessionAccessChecker`. A foreign session → ERROR frame.
- Heartbeats 10 s / 10 s. Max inbound message 128 KB.

Client → server (`SEND`):
| Destination | Body | Meaning |
|---|---|---|
| `/app/session/{id}/message` | `{content}` | `USER_MESSAGE` |
| `/app/session/{id}/snapshot` | `{code}` | `CODE_SNAPSHOT` (client debounces: 20 s after the last edit, only if changed) |
| `/app/session/{id}/phase` | `{targetPhase}` | `PHASE_ACK` |

Server → client on `/topic/session/{id}`. Every frame is `{type, payload, at}`:
| type | payload |
|---|---|
| `AI_MESSAGE_START` | `{messageId}` (show typing indicator) |
| `AI_MESSAGE_CHUNK` | `{messageId, delta}` |
| `AI_MESSAGE_DONE` | `{messageId, content, phase, createdAt}`: authoritative text; replaces streamed text |
| `USER_MESSAGE` | `MessageView` (echo, so other tabs stay in sync) |
| `PHASE_CHANGED` | `{phase, previousPhase}` |
| `SUBMISSION_STATUS` | `{submissionId, type, status}` |
| `SUBMISSION_RESULT` | `SubmissionView` |
| `HINT_USED` | `{level, hintsUsed, remaining}` |
| `TIMER_WARNING` | `{minutesLeft, endsAt}` |
| `SESSION_ENDED` | `{phase, reason}` |
| `EVALUATION_READY` | `{verdict, overallScore}` |
| `ERROR` | `{code, message}` (e.g. RATE_LIMITED on chat) |

User-scoped errors for a SEND go to `/user/queue/errors` as `{code, message}`.

## 9. AI interviewer

### 9.1 Actions and when they fire
| Action | Trigger |
|---|---|
| `INTRO` | session started |
| `ANSWER` | user message (any phase) |
| `ASK_APPROACH` | phase → APPROACH |
| `START_CODING` | phase → CODING (acknowledges the stated approach; approach text is saved to `approach_summary`) |
| `IDLE_NUDGE` | CODING and no meaningful code change for 5 min (heartbeat every 30 s) |
| `FAILURE_STREAK` | ≥ 3 consecutive failed runs with the same verdict type |
| `WRONG_DIRECTION` | LLM direction check says off-track (checked when ≥ 10 new code lines and ≥ 3 min since last check) |
| `TIME_CHECK` | 15 and 5 minutes left |
| `ACCEPTED` | Submit ACCEPTED in CODING → auto phase REVIEW; asks for dry run of an edge case + complexity |
| `START_REVIEW` | user moved to REVIEW manually |
| `HINT` | user requested hint level L |
| `WRAP_UP` | session ended (one closing line) |

A **cooldown** (4 min) applies to unsolicited interventions (IDLE_NUDGE, FAILURE_STREAK, WRONG_DIRECTION). User-initiated
actions (ANSWER, HINT) and phase/time actions always respond. `InterventionPolicy` is a pure function
`(TriggerState, signal, now) → Optional<InterviewerAction>`, unit-tested without Spring.

Trigger state (Redis hash `ip:trigger:{sessionId}`, TTL 3 h): `lastProgressAt`, `lastCodeHash`, `lastCodeLines`,
`failureStreak`, `failureVerdict`, `lastInterventionAt`, `lastDirectionCheckAt`, `linesAtDirectionCheck`.
"Meaningful progress" = the normalised code (comments and whitespace stripped) hash changed.

### 9.2 Prompt
- **System prompt** (stable per session): persona and hard rules (never write code for the candidate, never reveal the
  optimal approach, ask one question at a time, ≤ 120 words, no code blocks), the problem, the hidden reference approach and
  expected complexity (marked "for your judgement only"), follow-up questions, and the target company if given.
- **User prompt** (per turn): phase + minutes elapsed/left + hints used; conversation summary + last 12 messages as a
  transcript; latest code (≤ 6 KB, tail-truncated with a marker) + diff summary since the last AI turn
  (`+N/-M lines`); last run/submit verdicts; then the action instruction.
- Summarisation: once more than 24 messages remain unsummarised, older ones are folded into `conversation_summary`
  (LLM summary, or a truncated digest when no LLM is configured).

### 9.3 Hints
`POST /hint` → next level (1..3). The content is the problem's authored ladder entry, which the LLM rephrases in context
(it must stay at that level: L1 = guiding question, L2 = approach direction, L3 = pseudo-steps without code).
`hint_usages` is unique per (session, level). The approach score cap is 5 / 4 / 3 / 2 for max level 0 / 1 / 2 / 3.

### 9.4 Solution-leak guard
`SolutionLeakGuard.looksLikeCode(text)` is true when the text has a fenced code block, or ≥ 3 lines that look like code
statements (`;`/`{`/`}` endings, `for (`, `while (`, `def `, `return `, `public `, assignments with operators).
While streaming, the guard runs on the accumulated text. On a hit, the stream is cancelled, the reply is regenerated once
non-streaming with a stricter instruction, re-checked, and if it still fails it is replaced by a safe canned line.
`AI_MESSAGE_DONE.content` always carries the final text.

### 9.5 Evaluation
```
EvaluationFacts (deterministic)  ──┐
LLM EvaluationDraft (structured)  ─┼─► ScoringPolicy ──► Evaluation (+ final verdict) ──► WeakTopicTracker
HeuristicEvaluator (no LLM)  ──────┘
```
- correctness = from the best Submit pass rate: 100% → 5, ≥ 80% → 4, ≥ 50% → 3, > 0 → 2, else 1. With no Submit but
  all samples passing on Run → 2.
- approach = min(LLM score, hint cap). All scores are clamped to 1..5.
- overall = 0.15·understanding + 0.25·approach + 0.25·correctness + 0.15·codeQuality + 0.10·complexity + 0.10·communication.
- verdict: STRONG_HIRE if overall ≥ 4.2 and correctness = 5; HIRE if overall ≥ 3.4 and correctness ≥ 4;
  LEAN_NO if overall ≥ 2.6; else NO_HIRE.
- weak topics = the problem's tags when correctness ≤ 3, max hint level ≥ 2, or approach ≤ 2.
- `topic_mastery` per tag: struggled → streak 0, review in 1 day; otherwise streak+1, review in 1/3/7/14/30 days.
  mastery_score = 0.6·old + 0.4·(overall × 20).

## 10. Problem bank format (seeded from the classpath)

```
interview-service/src/main/resources/problems/<slug>/
  problem.json          metadata (below)
  statement.md          story + task + "Input format" + "Output format" (samples are rendered from tests)
  reference/Main.java   reference solution (stdin → stdout)
  starter/Main.java     Java starter: input parsing done, `solve(...)` stub with TODO (optional)
  starter/main.py       Python starter (optional)
  tests/001.in 001.out 002.in 002.out …   the first `sampleCount` tests are samples
```
```json
{
  "slug": "pair-with-target-sum",
  "title": "Pair With Target Sum",
  "difficulty": "EASY",
  "tags": ["arrays", "hashing"],
  "timeLimitMs": 2000,
  "memoryLimitMb": 256,
  "comparator": "EXACT",
  "sampleCount": 2,
  "constraints": "- 2 ≤ n ≤ 10^5\n- -10^9 ≤ a[i] ≤ 10^9",
  "referenceApproach": "Single pass with a hash map from value to index …",
  "expectedTimeComplexity": "O(n)",
  "expectedSpaceComplexity": "O(n)",
  "hints": ["L1 guiding question", "L2 approach direction", "L3 pseudo-steps, no code"],
  "followUps": ["What if the array were sorted?", "What if the numbers arrive as a stream?"]
}
```
Topic vocabulary: `arrays, strings, hashing, two-pointers, sliding-window, stack, binary-search, sorting, greedy, heap,
intervals, trees, graphs, dynamic-programming, prefix-sum, backtracking, math`.
`ProblemSeeder` inserts any slug that isn't in the DB yet (status PUBLISHED). `scripts/verify-problem-bank.sh`
compiles every reference solution with the local JDK and checks (or, with `--write`, generates) the `.out` files.

## 11. Configuration (selected)

| Property | Default | Notes |
|---|---|---|
| `interviewprep.session.duration-min` | 45 | |
| `interviewprep.session.max-code-bytes` | 65536 | |
| `interviewprep.interviewer.idle-nudge-after` | 5m | |
| `interviewprep.interviewer.intervention-cooldown` | 4m | |
| `interviewprep.interviewer.failure-streak` | 3 | |
| `interviewprep.submission.stuck-after` | 3m | sweeper threshold |
| `interviewprep.rate-limit.policies.execution` | 10 / 1m | Run+Submit per user |
| `spring.ai.model.chat` (`INTERVIEWPREP_CHAT_PROVIDER`) | `none` | `anthropic` or `openai` to enable the LLM |
| `worker.max-parallel-executions` | 2 | containers per worker host |
| `worker.consumer-concurrency` | 2 | |
| `worker.images.java` / `.python` | `interviewprep/sandbox-java:21` / `interviewprep/sandbox-python:3.12` | |
| `worker.docker-binary` | `docker` | |

## 12. Testing strategy
| Layer | Tests |
|---|---|
| Pure units | `OutputComparatorTest`, `JudgeTest` (exit/meta → verdict table), `DockerCommandsTest` (fails if any security flag disappears), `JavaProfileTest` (main class detection, compiler output cleaning), `ExecutionServiceTest` (fake runtime: CE path, samples first, TLE abort → SKIPPED), `PhaseStateMachineTest`, `InterventionPolicyTest`, `ScoringPolicyTest`, `SolutionLeakGuardTest`, `HintPolicyTest` |
| Sandbox ITs (real Docker + images; skipped if absent) | AC/WA, infinite loop → TLE, `new int[Integer.MAX_VALUE]` → MLE, heap hog → MLE, fork/thread bomb contained, network blocked, write outside tmpfs blocked, `System.exit(3)` → RE, output flood → RE, huge stdin OK, compile error line numbers, leftover processes don't leak into the next test, Python AC / syntax error → CE / MemoryError → MLE |
| Service ITs (Testcontainers Postgres/Kafka/Redis, scripted LLM) | auth, admin CRUD + RBAC, full session flow (start → run → fake worker replies via Kafka → result persisted → hint → end → evaluation READY), duplicate result idempotency, one-active-session rule, `ArchitectureTest` |
