import type { AuthResponse } from "./types";

/** RFC 9457 problem body returned by the backend for every error. */
export interface Problem {
  status: number;
  code?: string;
  detail?: string;
  errors?: { field: string; message: string }[];
  requestId?: string;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;
  readonly fieldErrors: { field: string; message: string }[];

  constructor(problem: Problem) {
    super(problem.detail ?? `Request failed (${problem.status})`);
    this.status = problem.status;
    this.code = problem.code;
    this.fieldErrors = problem.errors ?? [];
  }
}

const STORAGE_KEY = "interviewprep.auth";

// The backend issues a single access token (no refresh cookie), so it is kept in localStorage to survive reloads
// and to let an interview resume after the tab is closed. It is dropped as soon as it expires or a request gets 401.
let session: AuthResponse | null = readStoredSession();
let onSessionLost: () => void = () => {};

function readStoredSession(): AuthResponse | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return null;
    }
    const parsed = JSON.parse(raw) as AuthResponse;
    if (!parsed.accessToken || new Date(parsed.expiresAt).getTime() <= Date.now()) {
      localStorage.removeItem(STORAGE_KEY);
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function getStoredSession(): AuthResponse | null {
  if (session && new Date(session.expiresAt).getTime() <= Date.now()) {
    storeSession(null);
  }
  return session;
}

export function getAccessToken(): string | null {
  return getStoredSession()?.accessToken ?? null;
}

export function storeSession(next: AuthResponse | null) {
  session = next;
  try {
    if (next) {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
    } else {
      localStorage.removeItem(STORAGE_KEY);
    }
  } catch {
    // Storage unavailable (private mode): the session just won't survive a reload.
  }
}

export function setSessionLostHandler(handler: () => void) {
  onSessionLost = handler;
}

async function toError(res: Response): Promise<ApiError> {
  try {
    const body = (await res.json()) as Problem;
    return new ApiError({ ...body, status: res.status });
  } catch {
    return new ApiError({ status: res.status, detail: res.statusText || "Request failed" });
  }
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  const token = getAccessToken();
  if (token && !path.startsWith("/api/auth/login") && !path.startsWith("/api/auth/register")) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  if (init.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  const res = await fetch(path, { ...init, headers });
  if (res.status === 401 && token) {
    storeSession(null);
    onSessionLost();
  }
  if (!res.ok) {
    throw await toError(res);
  }
  if (res.status === 202 || res.status === 204) {
    // 202 bodies are optional in the contract (e.g. POST /messages); parse when present.
    const text = await res.text();
    return (text ? JSON.parse(text) : undefined) as T;
  }
  return (await res.json()) as T;
}

export const json = (body: unknown): RequestInit["body"] => JSON.stringify(body);
