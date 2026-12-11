import { api, json } from "./client";
import type {
  AuthResponse,
  EvaluationView,
  HintView,
  Phase,
  ProblemAdminSummary,
  ReplayView,
  SessionOptions,
  SessionSummary,
  SessionView,
  StartSessionRequest,
  SubmissionView,
  UserView,
  WeakTopicView,
} from "./types";

const base = "/api/coding-sessions";

export const Api = {
  // Auth
  login: (email: string, password: string) =>
    api<AuthResponse>("/api/auth/login", { method: "POST", body: json({ email, password }) }),
  register: (name: string, email: string, password: string) =>
    api<AuthResponse>("/api/auth/register", { method: "POST", body: json({ name, email, password }) }),
  me: () => api<UserView>("/api/auth/me"),

  // Setup + history
  options: () => api<SessionOptions>(`${base}/options`),
  sessions: () => api<SessionSummary[]>(base),
  /** 204 when there is no active session. */
  active: () => api<SessionSummary | undefined>(`${base}/active`).then((s) => s ?? null),
  start: (request: StartSessionRequest) => api<SessionView>(base, { method: "POST", body: json(request) }),
  weakTopics: () => api<WeakTopicView[]>("/api/me/weak-topics"),

  // Interview room
  session: (id: string) => api<SessionView>(`${base}/${id}`),
  changePhase: (id: string, targetPhase: Phase) =>
    api<SessionView>(`${base}/${id}/phase`, { method: "POST", body: json({ targetPhase }) }),
  sendMessage: (id: string, content: string) =>
    api<void>(`${base}/${id}/messages`, { method: "POST", body: json({ content }) }),
  snapshot: (id: string, code: string) => api<void>(`${base}/${id}/snapshots`, { method: "POST", body: json({ code }) }),
  run: (id: string, code: string) => api<SubmissionView>(`${base}/${id}/run`, { method: "POST", body: json({ code }) }),
  submit: (id: string, code: string) => api<SubmissionView>(`${base}/${id}/submit`, { method: "POST", body: json({ code }) }),
  submissions: (id: string) => api<SubmissionView[]>(`${base}/${id}/submissions`),
  submission: (id: string, submissionId: string) => api<SubmissionView>(`${base}/${id}/submissions/${submissionId}`),
  retry: (id: string, submissionId: string) =>
    api<SubmissionView>(`${base}/${id}/submissions/${submissionId}/retry`, { method: "POST" }),
  hint: (id: string) => api<HintView>(`${base}/${id}/hint`, { method: "POST" }),
  end: (id: string) => api<SessionView>(`${base}/${id}/end`, { method: "POST" }),

  // Report + replay
  evaluation: (id: string) => api<EvaluationView>(`${base}/${id}/evaluation`),
  replay: (id: string) => api<ReplayView>(`${base}/${id}/replay`),

  // Admin
  adminProblems: () => api<ProblemAdminSummary[]>("/api/admin/problems"),
  validateProblem: (id: string) =>
    api<{ submissionId: string }>(`/api/admin/problems/${id}/validate`, { method: "POST" }),
};
