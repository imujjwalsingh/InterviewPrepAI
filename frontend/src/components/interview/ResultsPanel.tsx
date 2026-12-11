import { useEffect, useState } from "react";
import type { SubmissionView, TestResultView } from "../../api/types";
import { formatMemory, formatTime, label } from "../../lib/format";
import { Badge, Button, Spinner, VerdictBadge } from "../ui";

/** Verdict summary + per-test results of one Run/Submit. Hidden tests never show input/output. */
export function ResultsPanel({
  submission,
  onRetry,
  retrying,
}: {
  submission: SubmissionView | null;
  onRetry: (submissionId: string) => void;
  retrying: boolean;
}) {
  const [selected, setSelected] = useState<number>(0);

  // Focus the first failing test whenever a new result arrives (keyed on id+status on purpose, so later
  // re-renders of the same result don't reset the user's selection).
  const resultKey = submission ? `${submission.id}:${submission.status}` : "";
  const results = submission?.results;
  useEffect(() => {
    if (!results) {
      return;
    }
    const firstFailing = results.findIndex((r) => r.verdict !== "ACCEPTED");
    setSelected(firstFailing >= 0 ? firstFailing : 0);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [resultKey]);

  if (!submission) {
    return (
      <div className="flex h-full items-center justify-center p-4 text-sm text-slate-500 dark:text-slate-400">
        Run your code against the examples, or Submit to run every test (including hidden ones).
      </div>
    );
  }

  const pending = submission.status === "QUEUED" || submission.status === "RUNNING";
  const kind = submission.type === "RUN" ? "Run" : "Submission";

  if (pending) {
    return (
      <div className="flex h-full items-center justify-center gap-3 p-4 text-sm text-slate-600 dark:text-slate-300">
        <Spinner small />
        {submission.status === "QUEUED" ? `${kind} queued…` : `Running your code in the sandbox…`}
      </div>
    );
  }

  if (submission.status === "FAILED") {
    return (
      <div className="flex h-full flex-col items-center justify-center gap-3 p-4 text-center text-sm">
        <p className="text-slate-600 dark:text-slate-300">
          The execution service didn't respond in time. Your code wasn't judged.
        </p>
        <Button size="sm" variant="secondary" busy={retrying} onClick={() => onRetry(submission.id)}>
          Retry
        </Button>
      </div>
    );
  }

  const current: TestResultView | undefined = submission.results[selected];
  return (
    <div className="flex h-full min-h-0 flex-col">
      <div className="flex flex-wrap items-center gap-2 border-b border-slate-200 px-4 py-2 dark:border-slate-800">
        <span className="text-sm font-semibold">{kind} result</span>
        {submission.overallVerdict && <VerdictBadge verdict={submission.overallVerdict} />}
        {submission.totalCount != null && (
          <span className="text-xs text-slate-500 dark:text-slate-400">
            {submission.passedCount ?? 0}/{submission.totalCount} tests passed
          </span>
        )}
        {submission.completedAt && (
          <span className="ml-auto text-xs text-slate-400">{formatTime(submission.completedAt)}</span>
        )}
      </div>

      {submission.compileOutput ? (
        <div className="min-h-0 flex-1 overflow-auto p-4">
          <p className="label">Compiler output</p>
          <pre className="pre max-h-none text-rose-700 dark:text-rose-300">{submission.compileOutput}</pre>
        </div>
      ) : (
        <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-hidden p-3 md:flex-row">
          <ul className="flex shrink-0 flex-wrap gap-1.5 md:w-44 md:flex-col md:flex-nowrap md:overflow-y-auto">
            {submission.results.map((r, i) => (
              <li key={r.testCaseId}>
                <button
                  onClick={() => setSelected(i)}
                  className={`flex w-full items-center justify-between gap-2 rounded-md px-2 py-1.5 text-left text-xs ${
                    i === selected
                      ? "bg-slate-100 font-medium dark:bg-slate-800"
                      : "hover:bg-slate-50 dark:hover:bg-slate-800/60"
                  }`}
                >
                  <span className="truncate">{r.hidden ? `Hidden test #${r.orderNo}` : `Example #${r.orderNo}`}</span>
                  <VerdictBadge verdict={r.verdict} short />
                </button>
              </li>
            ))}
          </ul>
          <div className="min-h-0 min-w-0 flex-1 overflow-y-auto">{current && <TestDetail result={current} />}</div>
        </div>
      )}
    </div>
  );
}

function TestDetail({ result }: { result: TestResultView }) {
  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-2">
        <VerdictBadge verdict={result.verdict} />
        {result.runtimeMs != null && <Badge>{result.runtimeMs} ms</Badge>}
        {result.memoryKb != null && <Badge>{formatMemory(result.memoryKb)}</Badge>}
        {result.message && (
          <span className="text-sm text-rose-600 dark:text-rose-400">{result.message}</span>
        )}
      </div>
      {result.hidden ? (
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Hidden test: its input and expected output are not shown, just like in a real interview judge.
          {result.verdict !== "ACCEPTED" && result.verdict !== "SKIPPED" && ` Verdict: ${label(result.verdict)}.`}
        </p>
      ) : (
        <div className="grid gap-3 lg:grid-cols-3">
          <Block title="Input" text={result.input} />
          <Block title="Expected output" text={result.expectedOutput} />
          <Block
            title="Your output"
            text={result.stdout}
            highlight={result.verdict === "WRONG_ANSWER"}
            empty="(no output)"
          />
        </div>
      )}
      {!result.hidden && result.stderr && <Block title="Stderr" text={result.stderr} error />}
    </div>
  );
}

function Block({
  title,
  text,
  highlight = false,
  error = false,
  empty = "",
}: {
  title: string;
  text: string | null;
  highlight?: boolean;
  error?: boolean;
  empty?: string;
}) {
  return (
    <div className="min-w-0">
      <p className="label">{title}</p>
      <pre
        className={`pre ${highlight ? "ring-1 ring-rose-400/60" : ""} ${error ? "text-rose-700 dark:text-rose-300" : ""}`}
      >
        {text && text.length > 0 ? text : empty}
      </pre>
    </div>
  );
}

/** Compact list of all runs/submits in the session (left "Results" tab). */
export function SubmissionHistory({
  submissions,
  activeId,
  onSelect,
}: {
  submissions: SubmissionView[];
  activeId: string | null;
  onSelect: (submission: SubmissionView) => void;
}) {
  if (submissions.length === 0) {
    return <p className="p-4 text-sm text-slate-500 dark:text-slate-400">No runs yet.</p>;
  }
  return (
    <ul className="divide-y divide-slate-100 dark:divide-slate-800">
      {submissions.map((s) => (
        <li key={s.id}>
          <button
            onClick={() => onSelect(s)}
            className={`flex w-full items-center gap-3 px-4 py-2.5 text-left text-sm hover:bg-slate-50 dark:hover:bg-slate-800/60 ${
              s.id === activeId ? "bg-slate-50 dark:bg-slate-800/60" : ""
            }`}
          >
            <Badge tone={s.type === "SUBMIT" ? "brand" : "slate"}>{s.type === "SUBMIT" ? "Submit" : "Run"}</Badge>
            <span className="flex-1 text-xs text-slate-500 dark:text-slate-400">{formatTime(s.createdAt)}</span>
            {s.overallVerdict ? (
              <VerdictBadge verdict={s.overallVerdict} short />
            ) : (
              <span className="text-xs text-slate-500">{label(s.status)}</span>
            )}
            {s.totalCount != null && (
              <span className="w-12 text-right text-xs text-slate-500 tabular-nums">
                {s.passedCount ?? 0}/{s.totalCount}
              </span>
            )}
          </button>
        </li>
      ))}
    </ul>
  );
}
