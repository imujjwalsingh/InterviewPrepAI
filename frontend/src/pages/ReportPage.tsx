import { Link, useParams } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { Api } from "../api/endpoints";
import type { EvaluationView } from "../api/types";
import { Badge, Button, Card, DifficultyBadge, ErrorBanner, HireBadge, PageLoader, Spinner } from "../components/ui";
import { label } from "../lib/format";

export function ReportPage() {
  const { id } = useParams<{ id: string }>();
  const session = useQuery({ queryKey: ["session", id], queryFn: () => Api.session(id!), enabled: Boolean(id) });
  const evaluation = useQuery({
    queryKey: ["evaluation", id],
    queryFn: () => Api.evaluation(id!),
    enabled: Boolean(id),
    // Evaluation is generated asynchronously after the interview ends: poll until it's ready.
    refetchInterval: (q) => (q.state.data?.status === "PENDING" ? 2000 : false),
    staleTime: 0,
  });

  if (evaluation.isPending || session.isPending) {
    return <PageLoader />;
  }
  if (evaluation.error || session.error) {
    return <ErrorBanner error={evaluation.error ?? session.error} />;
  }

  const ev = evaluation.data;
  const s = session.data;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p className="text-sm text-slate-500 dark:text-slate-400">Interview report</p>
          <h1 className="mt-1 text-2xl font-semibold">{s.problem.title}</h1>
          <div className="mt-2 flex flex-wrap gap-1.5">
            <DifficultyBadge difficulty={s.difficulty} />
            {s.problem.tags.map((t) => (
              <Badge key={t}>{label(t)}</Badge>
            ))}
            <Badge>{label(s.language)}</Badge>
          </div>
        </div>
        <div className="flex gap-2">
          <Link to={`/interview/${s.id}/replay`}>
            <Button variant="secondary">Replay interview</Button>
          </Link>
          <Link to="/">
            <Button>Back to dashboard</Button>
          </Link>
        </div>
      </div>

      {ev.status === "PENDING" ? (
        <Card>
          <div className="flex flex-col items-center gap-3 py-12 text-center">
            <Spinner />
            <p className="font-medium">Your interviewer is writing the evaluation…</p>
            <p className="text-sm text-slate-500 dark:text-slate-400">
              Test results come straight from the judge; the rubric commentary usually takes a few seconds.
            </p>
          </div>
        </Card>
      ) : ev.status === "FAILED" ? (
        <ErrorBanner error={new Error("The evaluation could not be generated for this interview.")} />
      ) : (
        <ReadyReport ev={ev} />
      )}
    </div>
  );
}

function ReadyReport({ ev }: { ev: EvaluationView }) {
  return (
    <>
      <div className="grid gap-4 md:grid-cols-3">
        <Card className="md:col-span-1">
          <p className="label">Verdict</p>
          <div className="mt-2 flex items-center gap-3">
            {ev.verdict ? <HireBadge verdict={ev.verdict} /> : <Badge>n/a</Badge>}
          </div>
          <p className="mt-4 text-4xl font-semibold tabular-nums">
            {ev.overallScore != null ? ev.overallScore.toFixed(1) : "-"}
            <span className="text-lg text-slate-400"> / 5</span>
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">Weighted rubric score</p>
        </Card>
        <Card className="md:col-span-2" title="Summary">
          <p className="text-sm leading-relaxed text-slate-700 dark:text-slate-300">{ev.summary ?? "No summary."}</p>
          {ev.stats && (
            <dl className="mt-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-4">
              <Stat label="Tests passed" value={`${ev.stats.testsPassed}/${ev.stats.testsTotal}`} />
              <Stat label="Accepted" value={ev.stats.accepted ? "Yes" : "No"} />
              <Stat label="Hints used" value={`${ev.stats.hintsUsed} (max L${ev.stats.maxHintLevel})`} />
              <Stat label="Time taken" value={`${ev.stats.timeTakenMin} min`} />
              <Stat label="Runs" value={String(ev.stats.runs)} />
              <Stat label="Submits" value={String(ev.stats.submits)} />
              <Stat label="Expected complexity" value={ev.stats.expectedComplexity ?? "-"} />
            </dl>
          )}
        </Card>
      </div>

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {ev.scores.map((score) => (
          <Card key={score.dimension}>
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-semibold">{score.label}</h3>
              <span className="text-sm font-semibold tabular-nums">{score.score}/5</span>
            </div>
            <div className="mt-2 flex gap-1" aria-label={`${score.score} out of 5`}>
              {[1, 2, 3, 4, 5].map((n) => (
                <span
                  key={n}
                  className={`h-2 flex-1 rounded-full ${
                    n <= score.score
                      ? score.score >= 4
                        ? "bg-emerald-500"
                        : score.score === 3
                          ? "bg-amber-500"
                          : "bg-rose-500"
                      : "bg-slate-200 dark:bg-slate-800"
                  }`}
                />
              ))}
            </div>
            <p className="mt-3 text-sm text-slate-600 dark:text-slate-300">{score.justification}</p>
            {score.dimension === "CORRECTNESS" && (
              <p className="mt-2 text-xs text-slate-400">Computed from judge results, not AI opinion.</p>
            )}
          </Card>
        ))}
      </div>

      <div className="grid gap-4 md:grid-cols-3">
        <ListCard title="Strengths" items={ev.strengths} tone="green" />
        <ListCard title="Top areas to improve" items={ev.improvements} tone="amber" />
        <Card title="Weak topics">
          {ev.weakTopics.length === 0 ? (
            <p className="text-sm text-slate-500 dark:text-slate-400">No weak topics flagged in this round.</p>
          ) : (
            <>
              <div className="flex flex-wrap gap-1.5">
                {ev.weakTopics.map((t) => (
                  <Badge key={t} tone="rose">
                    {label(t)}
                  </Badge>
                ))}
              </div>
              <p className="mt-3 text-xs text-slate-500 dark:text-slate-400">
                Added to your spaced-repetition queue. They show up as "due" on the dashboard.
              </p>
            </>
          )}
        </Card>
      </div>
      {ev.generatedBy && <p className="text-xs text-slate-400">Commentary generated by {ev.generatedBy}.</p>}
    </>
  );
}

function Stat({ label: name, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-xs text-slate-500 dark:text-slate-400">{name}</dt>
      <dd className="font-medium">{value}</dd>
    </div>
  );
}

function ListCard({ title, items, tone }: { title: string; items: string[]; tone: "green" | "amber" }) {
  const dot = tone === "green" ? "bg-emerald-500" : "bg-amber-500";
  return (
    <Card title={title}>
      {items.length === 0 ? (
        <p className="text-sm text-slate-500 dark:text-slate-400">-</p>
      ) : (
        <ul className="space-y-2">
          {items.map((item, i) => (
            <li key={i} className="flex gap-2 text-sm text-slate-700 dark:text-slate-300">
              <span className={`mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full ${dot}`} />
              <span>{item}</span>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
