import { useMemo, useState } from "react";
import { Link, useParams } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { Api } from "../api/endpoints";
import type { ReplayEvent } from "../api/types";
import { CodeEditor } from "../components/CodeEditor";
import { Markdown } from "../components/Markdown";
import { Badge, Button, Card, EmptyState, ErrorBanner, PageLoader, VerdictBadge } from "../components/ui";
import { formatDate, formatTime, label, MONACO_LANGUAGE, ms } from "../lib/format";

export function ReplayPage() {
  const { id } = useParams<{ id: string }>();
  const replay = useQuery({ queryKey: ["replay", id], queryFn: () => Api.replay(id!), enabled: Boolean(id) });
  const session = useQuery({ queryKey: ["session", id], queryFn: () => Api.session(id!), enabled: Boolean(id) });

  if (replay.isPending || session.isPending) {
    return <PageLoader />;
  }
  if (replay.error || session.error) {
    return <ErrorBanner error={replay.error ?? session.error} />;
  }
  return (
    <ReplayView
      title={replay.data.problemTitle}
      startedAt={replay.data.startedAt}
      endedAt={replay.data.endedAt}
      events={replay.data.events}
      language={MONACO_LANGUAGE[session.data.language]}
      sessionId={replay.data.sessionId}
      completed={session.data.phase === "COMPLETED"}
    />
  );
}

function ReplayView({
  title,
  startedAt,
  endedAt,
  events,
  language,
  sessionId,
  completed,
}: {
  title: string;
  startedAt: string;
  endedAt: string | null;
  events: ReplayEvent[];
  language: string;
  sessionId: string;
  completed: boolean;
}) {
  const sorted = useMemo(() => [...events].sort((a, b) => ms(a.at) - ms(b.at)), [events]);
  const snapshots = useMemo(() => sorted.filter((e) => e.kind === "SNAPSHOT"), [sorted]);
  const [index, setIndex] = useState(Math.max(0, snapshots.length - 1));
  const current = snapshots[index];
  const cutoff = current?.at ?? endedAt ?? sorted[sorted.length - 1]?.at ?? startedAt;
  const elapsedMin = (iso: string) => Math.max(0, Math.round((new Date(iso).getTime() - new Date(startedAt).getTime()) / 60000));

  function jumpTo(event: ReplayEvent) {
    // Latest snapshot at or before the clicked event.
    let target = 0;
    snapshots.forEach((s, i) => {
      if (ms(s.at) <= ms(event.at)) {
        target = i;
      }
    });
    setIndex(target);
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-sm text-slate-500 dark:text-slate-400">Interview replay</p>
          <h1 className="mt-1 text-2xl font-semibold">{title}</h1>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            {formatDate(startedAt)}
            {endedAt ? ` → ${formatTime(endedAt)}` : ""}
          </p>
        </div>
        <div className="flex gap-2">
          {completed && (
            <Link to={`/interview/${sessionId}/report`}>
              <Button variant="secondary">Report</Button>
            </Link>
          )}
          <Link to="/">
            <Button>Dashboard</Button>
          </Link>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-[minmax(0,1.4fr)_minmax(320px,1fr)]">
        <Card className="flex flex-col">
          <div className="mb-3 flex flex-wrap items-center gap-3">
            <h2 className="text-base font-semibold">Code timeline</h2>
            {current && (
              <span className="text-xs text-slate-500 dark:text-slate-400">
                Snapshot {index + 1}/{snapshots.length} · {formatTime(current.at)} (+{elapsedMin(current.at)} min) ·{" "}
                {current.trigger ? label(current.trigger) : "Snapshot"}
              </span>
            )}
          </div>
          {snapshots.length === 0 ? (
            <EmptyState>No code snapshots were recorded in this interview.</EmptyState>
          ) : (
            <>
              <div className="flex items-center gap-2">
                <Button size="sm" variant="secondary" disabled={index === 0} onClick={() => setIndex((i) => Math.max(0, i - 1))}>
                  ◀
                </Button>
                <input
                  type="range"
                  min={0}
                  max={snapshots.length - 1}
                  value={index}
                  onChange={(e) => setIndex(Number(e.target.value))}
                  className="flex-1 accent-brand-600"
                  aria-label="Snapshot"
                />
                <Button
                  size="sm"
                  variant="secondary"
                  disabled={index >= snapshots.length - 1}
                  onClick={() => setIndex((i) => Math.min(snapshots.length - 1, i + 1))}
                >
                  ▶
                </Button>
              </div>
              <SubmissionStrip events={sorted} cutoff={cutoff} onSelect={jumpTo} />
              <div className="mt-3 h-[520px] overflow-hidden rounded-lg border border-slate-200 dark:border-slate-800">
                <CodeEditor language={language} value={current?.content ?? ""} readOnly />
              </div>
            </>
          )}
        </Card>

        <Card title="Transcript" className="flex max-h-[680px] flex-col">
          <ol className="-mx-2 min-h-0 flex-1 space-y-2 overflow-y-auto px-2">
            {sorted
              .filter((e) => e.kind !== "SNAPSHOT")
              .map((event, i) => (
                <li key={i}>
                  <button
                    onClick={() => jumpTo(event)}
                    className={`w-full rounded-lg px-3 py-2 text-left transition hover:bg-slate-50 dark:hover:bg-slate-800/60 ${
                      ms(event.at) > ms(cutoff) ? "opacity-40" : ""
                    }`}
                  >
                    <TimelineItem event={event} minute={elapsedMin(event.at)} />
                  </button>
                </li>
              ))}
          </ol>
        </Card>
      </div>
    </div>
  );
}

function SubmissionStrip({ events, cutoff, onSelect }: { events: ReplayEvent[]; cutoff: string; onSelect: (e: ReplayEvent) => void }) {
  const runs = events.filter((e) => e.kind === "SUBMISSION");
  if (runs.length === 0) {
    return null;
  }
  return (
    <div className="mt-3 flex flex-wrap items-center gap-1.5">
      <span className="text-xs text-slate-500 dark:text-slate-400">Runs:</span>
      {runs.map((e, i) => (
        <button key={i} onClick={() => onSelect(e)} className={ms(e.at) > ms(cutoff) ? "opacity-40" : ""} title={formatTime(e.at)}>
          {e.verdict ? <VerdictBadge verdict={e.verdict} short /> : <Badge>{e.submissionType === "SUBMIT" ? "Submit" : "Run"}</Badge>}
        </button>
      ))}
    </div>
  );
}

function TimelineItem({ event, minute }: { event: ReplayEvent; minute: number }) {
  const meta = (
    <span className="text-[11px] text-slate-400">
      +{minute}m · {formatTime(event.at)}
      {event.phase ? ` · ${label(event.phase)}` : ""}
    </span>
  );
  switch (event.kind) {
    case "MESSAGE":
      return (
        <div>
          <div className="mb-1 flex items-center gap-2">
            <Badge tone={event.role === "USER" ? "brand" : event.role === "AI" ? "violet" : "slate"}>
              {event.role === "USER" ? "You" : event.role === "AI" ? "Interviewer" : "System"}
            </Badge>
            {meta}
          </div>
          {event.role === "USER" ? (
            <p className="text-sm whitespace-pre-wrap">{event.content}</p>
          ) : (
            <Markdown>{event.content ?? ""}</Markdown>
          )}
        </div>
      );
    case "HINT":
      return (
        <div>
          <div className="mb-1 flex items-center gap-2">
            <Badge tone="amber">Hint L{event.level}</Badge>
            {meta}
          </div>
          {event.content && <p className="text-sm text-slate-600 dark:text-slate-300">{event.content}</p>}
        </div>
      );
    case "SUBMISSION":
      return (
        <div className="flex flex-wrap items-center gap-2">
          <Badge tone={event.submissionType === "SUBMIT" ? "brand" : "slate"}>{event.submissionType === "SUBMIT" ? "Submit" : "Run"}</Badge>
          {event.verdict && <VerdictBadge verdict={event.verdict} />}
          {event.totalCount != null && (
            <span className="text-xs text-slate-500">
              {event.passedCount ?? 0}/{event.totalCount} passed
            </span>
          )}
          {meta}
        </div>
      );
    default:
      return meta;
  }
}
