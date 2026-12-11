import type { HireVerdict, Language, Verdict } from "../api/types";

/** "TIME_LIMIT_EXCEEDED" -> "Time limit exceeded" */
export function label(value: string): string {
  const lower = value.replace(/[_-]/g, " ").toLowerCase();
  return lower.charAt(0).toUpperCase() + lower.slice(1);
}

export function formatDate(iso: string | null | undefined): string {
  if (!iso) {
    return "-";
  }
  return new Date(iso).toLocaleString(undefined, { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" });
}

export function formatTime(iso: string): string {
  return new Date(iso).toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit", second: "2-digit" });
}

export function formatDuration(totalSeconds: number): string {
  const s = Math.max(0, Math.floor(totalSeconds));
  const m = Math.floor(s / 60);
  return `${String(m).padStart(2, "0")}:${String(s % 60).padStart(2, "0")}`;
}

export function formatMemory(kb: number | null): string {
  if (kb == null) {
    return "-";
  }
  return kb >= 1024 ? `${(kb / 1024).toFixed(1)} MB` : `${kb} KB`;
}

export const VERDICT_SHORT: Record<Verdict, string> = {
  ACCEPTED: "AC",
  WRONG_ANSWER: "WA",
  TIME_LIMIT_EXCEEDED: "TLE",
  MEMORY_LIMIT_EXCEEDED: "MLE",
  RUNTIME_ERROR: "RE",
  COMPILATION_ERROR: "CE",
  INTERNAL_ERROR: "IE",
  SKIPPED: "Skipped",
};

export const HIRE_LABEL: Record<HireVerdict, string> = {
  STRONG_HIRE: "Strong hire",
  HIRE: "Hire",
  LEAN_NO: "Lean no hire",
  NO_HIRE: "No hire",
};

export const MONACO_LANGUAGE: Record<Language, string> = {
  JAVA: "java",
  PYTHON: "python",
};

/** Epoch millis of an ISO instant. Never compare ISO strings directly: fractional-second precision varies. */
export function ms(iso: string): number {
  return new Date(iso).getTime();
}
