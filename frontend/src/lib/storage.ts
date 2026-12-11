// Per-viewer conveniences only (editor drafts). Every access is guarded: storage may be unavailable.
export function loadDraft(sessionId: string): string | null {
  try {
    return localStorage.getItem(`interviewprep.draft.${sessionId}`);
  } catch {
    return null;
  }
}

export function saveDraft(sessionId: string, code: string) {
  try {
    localStorage.setItem(`interviewprep.draft.${sessionId}`, code);
  } catch {
    // ignore quota / private mode
  }
}
