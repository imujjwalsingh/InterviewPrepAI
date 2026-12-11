// Mirrors docs/LLD.md §7 (REST) and §8 (STOMP). Keep in sync with the backend DTOs.

export type Role = "USER" | "ADMIN";
export type Difficulty = "EASY" | "MEDIUM" | "HARD";
export type Language = "JAVA" | "PYTHON";
export type Phase = "INTRO" | "APPROACH" | "CODING" | "REVIEW" | "COMPLETED" | "ABANDONED";
export type Verdict =
  | "ACCEPTED"
  | "WRONG_ANSWER"
  | "TIME_LIMIT_EXCEEDED"
  | "MEMORY_LIMIT_EXCEEDED"
  | "RUNTIME_ERROR"
  | "COMPILATION_ERROR"
  | "INTERNAL_ERROR"
  | "SKIPPED";
export type HireVerdict = "STRONG_HIRE" | "HIRE" | "LEAN_NO" | "NO_HIRE";
export type EvaluationStatus = "NONE" | "PENDING" | "READY" | "FAILED";
export type EndReason = "USER_ENDED" | "TIME_UP" | "ABANDONED" | "REPLACED";
export type SubmissionType = "RUN" | "SUBMIT";
export type SubmissionStatus = "QUEUED" | "RUNNING" | "DONE" | "FAILED";
export type MessageRole = "AI" | "USER" | "SYSTEM";

// ---------- Auth ----------
export interface UserView {
  id: string;
  email: string;
  name: string;
  role: Role;
}

export interface AuthResponse {
  accessToken: string;
  expiresAt: string;
  user: UserView;
}

// ---------- Setup ----------
export interface SessionOptions {
  difficulties: Difficulty[];
  topics: { topic: string; count: number }[];
  languages: { id: Language; label: string; enabled: boolean }[];
  defaultDurationMin: number;
}

export interface StartSessionRequest {
  difficulty: Difficulty;
  topic: string | null;
  language: Language;
  targetCompany?: string;
}

// ---------- Sessions ----------
export interface SampleTest {
  id: string;
  orderNo: number;
  input: string;
  expectedOutput: string;
}

export interface ProblemView {
  id: string;
  slug: string;
  title: string;
  statement: string;
  constraints: string;
  difficulty: string;
  tags: string[];
  timeLimitMs: number;
  memoryLimitMb: number;
  sampleTests: SampleTest[];
  starterCode: string;
}

export interface MessageView {
  id: string;
  role: MessageRole;
  content: string;
  phase: Phase;
  createdAt: string;
}

export interface TestResultView {
  testCaseId: string;
  orderNo: number;
  hidden: boolean;
  verdict: Verdict;
  runtimeMs: number | null;
  memoryKb: number | null;
  input: string | null;
  expectedOutput: string | null;
  stdout: string | null;
  stderr: string | null;
  /** Short judge note for sample tests, e.g. "Output limit exceeded" or "Exit code 3". */
  message: string | null;
}

export interface SubmissionView {
  id: string;
  type: SubmissionType;
  status: SubmissionStatus;
  overallVerdict: Verdict | null;
  passedCount: number | null;
  totalCount: number | null;
  compileOutput: string | null;
  createdAt: string;
  completedAt: string | null;
  results: TestResultView[];
}

export interface SessionView {
  id: string;
  phase: Phase;
  language: Language;
  difficulty: Difficulty;
  requestedTopic: string | null;
  targetCompany: string | null;
  startedAt: string;
  endsAt: string;
  endedAt: string | null;
  endReason: EndReason | null;
  durationLimitMin: number;
  hintsUsed: number;
  maxHints: number;
  runCount: number;
  submitCount: number;
  evaluationStatus: EvaluationStatus;
  finalVerdict: HireVerdict | null;
  problem: ProblemView;
  messages: MessageView[];
  latestCode: string | null;
  latestSubmission: SubmissionView | null;
}

export interface SessionSummary {
  id: string;
  problemTitle: string;
  difficulty: string;
  tags: string[];
  language: string;
  phase: Phase;
  startedAt: string;
  endsAt: string;
  endedAt: string | null;
  evaluationStatus: EvaluationStatus;
  finalVerdict: HireVerdict | null;
}

export interface HintView {
  level: 1 | 2 | 3;
  content: string;
  hintsUsed: number;
  remaining: number;
}

// ---------- Evaluation ----------
export type RubricDimension =
  | "PROBLEM_UNDERSTANDING"
  | "APPROACH"
  | "CORRECTNESS"
  | "CODE_QUALITY"
  | "COMPLEXITY_ANALYSIS"
  | "COMMUNICATION";

export interface EvaluationView {
  sessionId: string;
  status: "PENDING" | "READY" | "FAILED";
  verdict: HireVerdict | null;
  overallScore: number | null;
  scores: { dimension: RubricDimension; label: string; score: number; justification: string }[];
  stats: {
    testsPassed: number;
    testsTotal: number;
    accepted: boolean;
    hintsUsed: number;
    maxHintLevel: number;
    timeTakenMin: number;
    runs: number;
    submits: number;
    expectedComplexity: string | null;
  } | null;
  strengths: string[];
  improvements: string[];
  weakTopics: string[];
  summary: string | null;
  generatedBy: string | null;
  createdAt: string | null;
}

export interface ReplayEvent {
  at: string;
  kind: "MESSAGE" | "SNAPSHOT" | "SUBMISSION" | "HINT";
  role?: MessageRole;
  phase?: Phase;
  content?: string;
  trigger?: "RUN" | "SUBMIT" | "IDLE";
  submissionType?: SubmissionType;
  verdict?: Verdict | null;
  passedCount?: number | null;
  totalCount?: number | null;
  level?: number;
}

export interface ReplayView {
  sessionId: string;
  problemTitle: string;
  startedAt: string;
  endedAt: string | null;
  events: ReplayEvent[];
}

export interface WeakTopicView {
  topic: string;
  attempts: number;
  struggles: number;
  masteryScore: number;
  lastPracticedAt: string | null;
  nextReviewAt: string | null;
  due: boolean;
}

// ---------- Admin ----------
export type ValidationStatus = "NOT_VALIDATED" | "PENDING" | "PASSED" | "FAILED";
export type ProblemStatus = "DRAFT" | "PUBLISHED" | "ARCHIVED";

export interface ProblemAdminSummary {
  id: string;
  slug: string;
  title: string;
  difficulty: Difficulty;
  tags: string[];
  status: ProblemStatus;
  validationStatus: ValidationStatus;
  testCount: number;
  sampleCount: number;
}

// ---------- STOMP events (server → client on /topic/session/{id}) ----------
export type SessionEvent =
  | { type: "AI_MESSAGE_START"; payload: { messageId: string }; at: string }
  | { type: "AI_MESSAGE_CHUNK"; payload: { messageId: string; delta: string }; at: string }
  | { type: "AI_MESSAGE_DONE"; payload: { messageId: string; content: string; phase: Phase; createdAt: string }; at: string }
  | { type: "USER_MESSAGE"; payload: MessageView; at: string }
  | { type: "PHASE_CHANGED"; payload: { phase: Phase; previousPhase: Phase }; at: string }
  | { type: "SUBMISSION_STATUS"; payload: { submissionId: string; type: SubmissionType; status: SubmissionStatus }; at: string }
  | { type: "SUBMISSION_RESULT"; payload: SubmissionView; at: string }
  | { type: "HINT_USED"; payload: { level: number; hintsUsed: number; remaining: number }; at: string }
  | { type: "TIMER_WARNING"; payload: { minutesLeft: number; endsAt: string }; at: string }
  | { type: "SESSION_ENDED"; payload: { phase: Phase; reason: EndReason }; at: string }
  | { type: "EVALUATION_READY"; payload: { verdict: HireVerdict; overallScore: number }; at: string }
  | { type: "ERROR"; payload: { code: string; message: string }; at: string };

export interface SocketError {
  code: string;
  message: string;
}
