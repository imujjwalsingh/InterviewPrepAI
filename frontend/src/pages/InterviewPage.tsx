import { useCallback, useEffect, useReducer, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Api } from "../api/endpoints";
import type { Phase, SessionEvent, SessionView, SubmissionView } from "../api/types";
import { CodeEditor } from "../components/CodeEditor";
import { ChatPanel } from "../components/interview/ChatPanel";
import { Countdown } from "../components/interview/Countdown";
import { PhaseStepper } from "../components/interview/PhaseStepper";
import { ProblemPanel } from "../components/interview/ProblemPanel";
import { ResultsPanel, SubmissionHistory } from "../components/interview/ResultsPanel";
import { useToast } from "../components/Toasts";
import { Button, ConfirmDialog, ErrorBanner, errorMessage, PageLoader } from "../components/ui";
import { chatReducer, toChat } from "../lib/chatReducer";
import { label, MONACO_LANGUAGE, ms } from "../lib/format";
import { loadDraft, saveDraft } from "../lib/storage";
import { useSessionSocket, type SocketState } from "../realtime/useSessionSocket";

const ACTIVE: ReadonlySet<Phase> = new Set(["INTRO", "APPROACH", "CODING", "REVIEW"]);
const CAN_RUN: ReadonlySet<Phase> = new Set(["APPROACH", "CODING", "REVIEW"]);
const CAN_SUBMIT: ReadonlySet<Phase> = new Set(["CODING", "REVIEW"]);
const SNAPSHOT_IDLE_MS = 20_000;

const PHASE_ACTIONS: Record<Phase, { target: Phase; label: string; primary?: boolean }[]> = {
  INTRO: [
    { target: "APPROACH", label: "Discuss approach", primary: true },
    { target: "CODING", label: "Skip to coding" },
  ],
  APPROACH: [{ target: "CODING", label: "Start coding", primary: true }],
  CODING: [{ target: "REVIEW", label: "I'm done coding", primary: true }],
  REVIEW: [{ target: "CODING", label: "Back to code" }],
  COMPLETED: [],
  ABANDONED: [],
};

export function InterviewPage() {
  const { id } = useParams<{ id: string }>();
  const query = useQuery({ queryKey: ["session", id], queryFn: () => Api.session(id!), enabled: Boolean(id) });
  if (query.isPending) {
    return <PageLoader />;
  }
  if (query.error) {
    return (
      <div className="mx-auto max-w-xl p-6">
        <ErrorBanner error={query.error} />
      </div>
    );
  }
  return <InterviewRoom key={query.data.id} initial={query.data} />;
}

function InterviewRoom({ initial }: { initial: SessionView }) {
  const id = initial.id;
  const navigate = useNavigate();
  const toast = useToast();
  const queryClient = useQueryClient();
  const sessionKey = ["session", id];
  const session = useQuery({ queryKey: sessionKey, queryFn: () => Api.session(id) }).data ?? initial;
  const phase = session.phase;
  const active = ACTIVE.has(phase);

  const updateSession = useCallback(
    (update: (s: SessionView) => SessionView) =>
      queryClient.setQueryData<SessionView>(["session", id], (s) => (s ? update(s) : s)),
    [queryClient, id],
  );

  // ---------- Editor ----------
  const [code, setCode] = useState(() => loadDraft(id) ?? initial.latestCode ?? initial.problem.starterCode);
  const lastSnapshot = useRef(initial.latestCode ?? initial.problem.starterCode);

  // ---------- Chat ----------
  const [chat, dispatch] = useReducer(chatReducer, initial.messages, toChat);

  // ---------- Submissions ----------
  const [submission, setSubmission] = useState<SubmissionView | null>(initial.latestSubmission);
  const submissions = useQuery({ queryKey: ["submissions", id], queryFn: () => Api.submissions(id) });
  const [leftTab, setLeftTab] = useState<"problem" | "results">("problem");
  const [resultsOpen, setResultsOpen] = useState(true);

  const [confirm, setConfirm] = useState<"hint" | "end" | null>(null);

  const refreshSubmissions = useCallback(
    () => void queryClient.invalidateQueries({ queryKey: ["submissions", id] }),
    [queryClient, id],
  );

  // ---------- Real-time ----------
  const onEvent = useCallback(
    (event: SessionEvent) => {
      switch (event.type) {
        case "AI_MESSAGE_START":
          dispatch({ type: "aiStart", messageId: event.payload.messageId, phase, at: event.at });
          break;
        case "AI_MESSAGE_CHUNK":
          dispatch({ type: "aiChunk", messageId: event.payload.messageId, delta: event.payload.delta, phase, at: event.at });
          break;
        case "AI_MESSAGE_DONE":
          dispatch({ type: "aiDone", ...event.payload });
          break;
        case "USER_MESSAGE":
          dispatch({ type: "userEcho", message: event.payload });
          break;
        case "PHASE_CHANGED":
          updateSession((s) => ({ ...s, phase: event.payload.phase }));
          break;
        case "SUBMISSION_STATUS":
          setSubmission((prev) => (prev && prev.id === event.payload.submissionId ? { ...prev, status: event.payload.status } : prev));
          refreshSubmissions();
          break;
        case "SUBMISSION_RESULT": {
          const result = event.payload;
          setSubmission((prev) => (!prev || prev.id === result.id || ms(result.createdAt) >= ms(prev.createdAt) ? result : prev));
          refreshSubmissions();
          updateSession((s) => ({ ...s, latestSubmission: result }));
          if (result.type === "SUBMIT" && result.overallVerdict === "ACCEPTED") {
            toast("All tests passed. Nice work!", "success");
          }
          break;
        }
        case "HINT_USED":
          updateSession((s) => ({ ...s, hintsUsed: event.payload.hintsUsed }));
          break;
        case "TIMER_WARNING":
          toast(`${event.payload.minutesLeft} minutes left in the interview.`, event.payload.minutesLeft <= 5 ? "error" : "warning");
          break;
        case "SESSION_ENDED":
          updateSession((s) => ({ ...s, phase: event.payload.phase, endReason: event.payload.reason }));
          if (event.payload.phase === "COMPLETED") {
            toast(event.payload.reason === "TIME_UP" ? "Time is up. Generating your evaluation…" : "Interview ended.", "info");
            navigate(`/interview/${id}/report`);
          } else {
            toast("This interview was closed without an evaluation.", "warning");
          }
          break;
        case "EVALUATION_READY":
          void queryClient.invalidateQueries({ queryKey: ["evaluation", id] });
          break;
        case "ERROR":
          toast(event.payload.message, "error");
          break;
      }
    },
    [phase, updateSession, refreshSubmissions, toast, navigate, id, queryClient],
  );

  const onConnected = useCallback(() => {
    // Anything that happened while disconnected (AI turns, results, phase changes) is picked up here.
    queryClient
      .fetchQuery({ queryKey: ["session", id], queryFn: () => Api.session(id), staleTime: 0 })
      .then((fresh) => {
        dispatch({ type: "reset", messages: fresh.messages });
        if (fresh.latestSubmission) {
          const latest = fresh.latestSubmission;
          setSubmission((prev) => (!prev || ms(latest.createdAt) >= ms(prev.createdAt) ? latest : prev));
        }
        refreshSubmissions();
      })
      .catch(() => undefined);
  }, [queryClient, id, refreshSubmissions]);

  const socket = useSessionSocket(id, {
    onEvent,
    onConnected,
    onError: (error) => toast(error.message, "error"),
  });

  // ---------- Code snapshots + local draft ----------
  useEffect(() => {
    saveDraft(id, code);
  }, [id, code]);

  const { sendSnapshot } = socket;
  useEffect(() => {
    if (!active || code === lastSnapshot.current) {
      return;
    }
    const timer = window.setTimeout(() => {
      lastSnapshot.current = code;
      sendSnapshot(code).catch(() => undefined);
    }, SNAPSHOT_IDLE_MS);
    return () => window.clearTimeout(timer);
  }, [code, active, sendSnapshot]);

  // ---------- Polling fallback for results ----------
  const pendingId = submission && (submission.status === "QUEUED" || submission.status === "RUNNING") ? submission.id : null;
  const pendingStatus = submission?.status;
  useEffect(() => {
    if (!pendingId) {
      return;
    }
    let interval: number | undefined;
    const timeout = window.setTimeout(() => {
      interval = window.setInterval(() => {
        Api.submission(id, pendingId)
          .then((fresh) => {
            setSubmission((prev) => (prev && prev.id === fresh.id ? fresh : prev));
            if (fresh.status === "DONE" || fresh.status === "FAILED") {
              refreshSubmissions();
            }
          })
          .catch(() => undefined);
      }, 2000);
    }, 5000);
    return () => {
      window.clearTimeout(timeout);
      window.clearInterval(interval);
    };
  }, [id, pendingId, pendingStatus, refreshSubmissions]);

  // ---------- Actions ----------
  const execute = useMutation({
    mutationFn: ({ kind, source }: { kind: "run" | "submit"; source: string }) =>
      kind === "run" ? Api.run(id, source) : Api.submit(id, source),
    onSuccess: (created, { source }) => {
      lastSnapshot.current = source;
      setSubmission(created);
      setResultsOpen(true);
      refreshSubmissions();
      updateSession((s) => ({
        ...s,
        runCount: s.runCount + (created.type === "RUN" ? 1 : 0),
        submitCount: s.submitCount + (created.type === "SUBMIT" ? 1 : 0),
      }));
    },
    onError: (error) => toast(errorMessage(error), "error"),
  });

  const retry = useMutation({
    mutationFn: (submissionId: string) => Api.retry(id, submissionId),
    onSuccess: (s) => setSubmission(s),
    onError: (error) => toast(errorMessage(error), "error"),
  });

  const changePhase = useMutation({
    mutationFn: (target: Phase) => Api.changePhase(id, target),
    onSuccess: (fresh) => queryClient.setQueryData(["session", id], fresh),
    onError: (error) => toast(errorMessage(error), "error"),
  });

  const hint = useMutation({
    mutationFn: () => Api.hint(id),
    onSuccess: (h) => {
      setConfirm(null);
      updateSession((s) => ({ ...s, hintsUsed: h.hintsUsed }));
      toast(`Hint ${h.level} requested. The interviewer will share it in the chat.`, "info");
    },
    onError: (error) => {
      setConfirm(null);
      toast(errorMessage(error), "error");
    },
  });

  const end = useMutation({
    mutationFn: () => Api.end(id),
    onSuccess: (fresh) => {
      queryClient.setQueryData(["session", id], fresh);
      void queryClient.invalidateQueries({ queryKey: ["sessions"] });
      navigate(`/interview/${id}/report`);
    },
    onError: (error) => {
      setConfirm(null);
      toast(errorMessage(error), "error");
    },
  });

  const localIds = useRef(0);
  function sendMessage(content: string) {
    const localId = `local-${++localIds.current}`;
    dispatch({ type: "localUser", id: localId, content, phase, createdAt: new Date().toISOString() });
    socket.sendMessage(content).catch((error) => {
      dispatch({ type: "localFailed", id: localId });
      toast(errorMessage(error), "error");
    });
  }

  const executing = execute.isPending || pendingId !== null;
  const hintsLeft = Math.max(0, session.maxHints - session.hintsUsed);

  return (
    <div className="grid min-h-0 flex-1 grid-cols-1 lg:h-[calc(100vh-3.5rem)] lg:grid-cols-[minmax(300px,0.95fr)_minmax(0,1.6fr)_minmax(340px,1fr)]">
      {/* ---------- Left: problem / results history ---------- */}
      <section className="flex min-h-0 flex-col border-b border-slate-200 bg-white lg:border-r lg:border-b-0 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex border-b border-slate-200 px-2 dark:border-slate-800" role="tablist">
          <button role="tab" aria-selected={leftTab === "problem"} className={`tab ${leftTab === "problem" ? "tab-active" : ""}`} onClick={() => setLeftTab("problem")}>
            Problem
          </button>
          <button role="tab" aria-selected={leftTab === "results"} className={`tab ${leftTab === "results" ? "tab-active" : ""}`} onClick={() => setLeftTab("results")}>
            Results {submissions.data && submissions.data.length > 0 ? `(${submissions.data.length})` : ""}
          </button>
        </div>
        <div className="min-h-0 flex-1 overflow-y-auto max-lg:max-h-[60vh]">
          {leftTab === "problem" ? (
            <ProblemPanel problem={session.problem} />
          ) : (
            <SubmissionHistory
              submissions={submissions.data ?? []}
              activeId={submission?.id ?? null}
              onSelect={(s) => {
                setSubmission(s);
                setResultsOpen(true);
              }}
            />
          )}
        </div>
      </section>

      {/* ---------- Center: editor + results ---------- */}
      <section className="flex min-h-0 flex-col bg-white dark:bg-slate-900">
        <div className="flex flex-wrap items-center gap-2 border-b border-slate-200 px-3 py-2 dark:border-slate-800">
          <span className="rounded-md bg-slate-100 px-2 py-1 text-xs font-medium text-slate-600 dark:bg-slate-800 dark:text-slate-300">
            {label(session.language)}
          </span>
          <Button
            variant="ghost"
            size="sm"
            disabled={!active}
            onClick={() => {
              setCode(session.problem.starterCode);
            }}
            title="Replace your code with the starter template"
          >
            Reset
          </Button>
          <div className="ml-auto flex items-center gap-2">
            {!CAN_RUN.has(phase) && active && (
              <span className="hidden text-xs text-slate-500 sm:inline dark:text-slate-400">Run unlocks in the approach phase</span>
            )}
            <Button
              variant="secondary"
              size="sm"
              disabled={!CAN_RUN.has(phase) || executing}
              busy={execute.isPending && execute.variables?.kind === "run"}
              onClick={() => execute.mutate({ kind: "run", source: code })}
              title="Run against the example tests"
            >
              ▶ Run
            </Button>
            <Button
              variant="success"
              size="sm"
              disabled={!CAN_SUBMIT.has(phase) || executing}
              busy={execute.isPending && execute.variables?.kind === "submit"}
              onClick={() => execute.mutate({ kind: "submit", source: code })}
              title="Run against all tests, including hidden ones"
            >
              Submit
            </Button>
          </div>
        </div>
        <div className="min-h-[420px] flex-1 lg:min-h-0">
          <CodeEditor language={MONACO_LANGUAGE[session.language]} value={code} onChange={setCode} readOnly={!active} />
        </div>
        <div className={`flex flex-col border-t border-slate-200 dark:border-slate-800 ${resultsOpen ? "h-72 lg:h-[38%]" : ""}`}>
          <button
            className="flex items-center justify-between px-4 py-1.5 text-xs font-medium text-slate-500 hover:bg-slate-50 dark:text-slate-400 dark:hover:bg-slate-800/60"
            onClick={() => setResultsOpen((o) => !o)}
            aria-expanded={resultsOpen}
          >
            <span>Test results</span>
            <span>{resultsOpen ? "▾" : "▴"}</span>
          </button>
          {resultsOpen && (
            <div className="min-h-0 flex-1">
              <ResultsPanel submission={submission} onRetry={(sid) => retry.mutate(sid)} retrying={retry.isPending} />
            </div>
          )}
        </div>
      </section>

      {/* ---------- Right: interviewer ---------- */}
      <section className="flex min-h-[560px] flex-col border-t border-slate-200 bg-white lg:min-h-0 lg:border-t-0 lg:border-l dark:border-slate-800 dark:bg-slate-900">
        <div className="space-y-3 border-b border-slate-200 px-4 py-3 dark:border-slate-800">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <span className="font-semibold">AI interviewer</span>
              <ConnectionDot state={socket.state} />
            </div>
            <Countdown endsAt={session.endsAt} stopped={!active} />
          </div>
          <PhaseStepper phase={phase} />
          {active ? (
            <div className="flex flex-wrap gap-2">
              {PHASE_ACTIONS[phase].map((a) => (
                <Button
                  key={a.target}
                  size="sm"
                  variant={a.primary ? "primary" : "secondary"}
                  busy={changePhase.isPending && changePhase.variables === a.target}
                  disabled={changePhase.isPending}
                  onClick={() => changePhase.mutate(a.target)}
                >
                  {a.label}
                </Button>
              ))}
              <Button size="sm" variant="secondary" disabled={hintsLeft === 0 || hint.isPending} onClick={() => setConfirm("hint")}>
                💡 Hint ({hintsLeft} left)
              </Button>
              <Button size="sm" variant="ghost" className="ml-auto text-rose-600 dark:text-rose-400" onClick={() => setConfirm("end")}>
                End interview
              </Button>
            </div>
          ) : (
            <EndedBanner session={session} />
          )}
        </div>
        <ChatPanel messages={chat} disabled={!active} onSend={sendMessage} />
      </section>

      {confirm === "hint" && (
        <ConfirmDialog
          title={`Use hint ${session.hintsUsed + 1} of ${session.maxHints}?`}
          message={
            <>
              Hints reduce your problem-solving score. Level 1 is a nudge, level 2 points at the approach and level 3 gives
              pseudo-steps (never code).
            </>
          }
          confirmLabel="Get hint"
          busy={hint.isPending}
          onConfirm={() => hint.mutate()}
          onCancel={() => setConfirm(null)}
        />
      )}
      {confirm === "end" && (
        <ConfirmDialog
          title="End the interview?"
          message="You won't be able to change your code or talk to the interviewer afterwards. Your evaluation report will be generated."
          confirmLabel="End interview"
          variant="danger"
          busy={end.isPending}
          onConfirm={() => end.mutate()}
          onCancel={() => setConfirm(null)}
        />
      )}
    </div>
  );
}

function ConnectionDot({ state }: { state: SocketState }) {
  const map: Record<SocketState, { cls: string; text: string }> = {
    connected: { cls: "bg-emerald-500", text: "Live" },
    connecting: { cls: "bg-amber-400 animate-pulse", text: "Connecting…" },
    disconnected: { cls: "bg-rose-500 animate-pulse", text: "Reconnecting…" },
  };
  const { cls, text } = map[state];
  return (
    <span className="flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400" title="Real-time connection">
      <span className={`h-2 w-2 rounded-full ${cls}`} />
      {text}
    </span>
  );
}

function EndedBanner({ session }: { session: SessionView }) {
  if (session.phase === "ABANDONED") {
    return (
      <div className="rounded-lg bg-slate-100 px-3 py-2 text-sm text-slate-600 dark:bg-slate-800 dark:text-slate-300">
        This interview was closed without an evaluation.{" "}
        <Link to="/" className="font-medium text-brand-600 hover:underline dark:text-brand-100">
          Back to dashboard
        </Link>
      </div>
    );
  }
  return (
    <div className="flex flex-wrap items-center gap-3 rounded-lg bg-brand-50 px-3 py-2 text-sm dark:bg-brand-600/10">
      <span>The interview has ended.</span>
      <Link to={`/interview/${session.id}/report`} className="font-medium text-brand-600 hover:underline dark:text-brand-100">
        View report
      </Link>
      <Link to={`/interview/${session.id}/replay`} className="font-medium text-slate-600 hover:underline dark:text-slate-300">
        Replay
      </Link>
    </div>
  );
}
