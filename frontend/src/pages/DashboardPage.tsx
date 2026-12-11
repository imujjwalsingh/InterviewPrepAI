import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Api } from "../api/endpoints";
import type { Difficulty, Language, SessionSummary, StartSessionRequest } from "../api/types";
import {
  Badge,
  Button,
  Card,
  DifficultyBadge,
  EmptyState,
  ErrorBanner,
  HireBadge,
  PageLoader,
  Spinner,
} from "../components/ui";
import { formatDate, label } from "../lib/format";
import { useAuth } from "../auth/AuthContext";

const ACTIVE_PHASES = new Set(["INTRO", "APPROACH", "CODING", "REVIEW"]);

export function DashboardPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const options = useQuery({ queryKey: ["options"], queryFn: Api.options, staleTime: 5 * 60_000 });
  const active = useQuery({ queryKey: ["sessions", "active"], queryFn: Api.active });
  const history = useQuery({ queryKey: ["sessions"], queryFn: Api.sessions });
  const weakTopics = useQuery({ queryKey: ["weak-topics"], queryFn: Api.weakTopics });

  const start = useMutation({
    mutationFn: (request: StartSessionRequest) => Api.start(request),
    onSuccess: (session) => {
      queryClient.setQueryData(["session", session.id], session);
      void queryClient.invalidateQueries({ queryKey: ["sessions"] });
      navigate(`/interview/${session.id}`);
    },
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Welcome back{user ? `, ${user.name.split(" ")[0]}` : ""}</h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          A 45-minute live coding round: clarify the problem, discuss your approach, code it, then walk through testing and complexity.
        </p>
      </div>

      {active.data && <ActiveBanner session={active.data} />}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <Card title="Start a new interview">
            {options.isPending ? (
              <PageLoader />
            ) : options.error ? (
              <ErrorBanner error={options.error} />
            ) : (
              <StartForm
                options={options.data}
                busy={start.isPending}
                error={start.error}
                hasActive={Boolean(active.data)}
                onStart={(request) => start.mutate(request)}
              />
            )}
          </Card>
        </div>
        <Card title="Weak topics" className="h-fit">
          {weakTopics.isPending ? (
            <div className="flex justify-center py-6">
              <Spinner />
            </div>
          ) : weakTopics.error ? (
            <ErrorBanner error={weakTopics.error} />
          ) : weakTopics.data.length === 0 ? (
            <EmptyState>Finish an interview to start tracking weak areas.</EmptyState>
          ) : (
            <ul className="divide-y divide-slate-100 dark:divide-slate-800">
              {weakTopics.data.map((t) => (
                <li key={t.topic} className="flex items-center gap-3 py-2.5">
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-medium">{label(t.topic)}</span>
                      {t.due && <Badge tone="amber">Due</Badge>}
                    </div>
                    <div className="mt-1 flex items-center gap-2">
                      <div className="h-1.5 w-24 overflow-hidden rounded-full bg-slate-200 dark:bg-slate-800">
                        <div className="h-full rounded-full bg-brand-600" style={{ width: `${Math.round(t.masteryScore)}%` }} />
                      </div>
                      <span className="text-xs text-slate-500">
                        {Math.round(t.masteryScore)}% · {t.struggles}/{t.attempts} struggled
                      </span>
                    </div>
                  </div>
                  <Button
                    size="sm"
                    variant="secondary"
                    disabled={start.isPending || Boolean(active.data)}
                    title={active.data ? "Finish your interview in progress first" : undefined}
                    onClick={() =>
                      start.mutate({
                        difficulty: "MEDIUM",
                        topic: t.topic,
                        language: (options.data?.languages.find((l) => l.enabled)?.id ?? "JAVA") as Language,
                      })
                    }
                  >
                    Practice
                  </Button>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>

      <Card title="Past interviews">
        {history.isPending ? (
          <PageLoader />
        ) : history.error ? (
          <ErrorBanner error={history.error} />
        ) : history.data.length === 0 ? (
          <EmptyState>No interviews yet. Start one above.</EmptyState>
        ) : (
          <HistoryTable sessions={history.data} />
        )}
      </Card>
    </div>
  );
}

function ActiveBanner({ session }: { session: SessionSummary }) {
  return (
    <div className="flex flex-wrap items-center gap-3 rounded-xl border border-brand-200 bg-brand-50 px-5 py-4 dark:border-brand-600/40 dark:bg-brand-600/10">
      <span className="relative flex h-2.5 w-2.5">
        <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-brand-500 opacity-60" />
        <span className="relative inline-flex h-2.5 w-2.5 rounded-full bg-brand-600" />
      </span>
      <div className="min-w-0 flex-1">
        <p className="text-sm font-medium">Interview in progress: {session.problemTitle}</p>
        <p className="text-xs text-slate-600 dark:text-slate-400">
          {label(session.phase)} phase · ends {formatDate(session.endsAt)}
        </p>
      </div>
      <Link to={`/interview/${session.id}`}>
        <Button>Resume interview</Button>
      </Link>
    </div>
  );
}

function StartForm({
  options,
  busy,
  error,
  hasActive,
  onStart,
}: {
  options: NonNullable<Awaited<ReturnType<typeof Api.options>>>;
  busy: boolean;
  error: unknown;
  hasActive: boolean;
  onStart: (request: StartSessionRequest) => void;
}) {
  const [difficulty, setDifficulty] = useState<Difficulty>("MEDIUM");
  const [topic, setTopic] = useState<string>("");
  const [language, setLanguage] = useState<Language>("JAVA");
  const [targetCompany, setTargetCompany] = useState("");

  // Default to the first enabled language once options load.
  useEffect(() => {
    const enabled = options.languages.filter((l) => l.enabled);
    if (enabled.length > 0 && !enabled.some((l) => l.id === language)) {
      setLanguage(enabled[0].id);
    }
  }, [options.languages, language]);

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    onStart({
      difficulty,
      topic: topic || null,
      language,
      ...(targetCompany.trim() ? { targetCompany: targetCompany.trim() } : {}),
    });
  }

  return (
    <form onSubmit={onSubmit} className="space-y-5">
      <ErrorBanner error={error} />
      <div>
        <span className="label">Difficulty</span>
        <div className="grid grid-cols-3 gap-2">
          {options.difficulties.map((d) => (
            <button
              key={d}
              type="button"
              onClick={() => setDifficulty(d)}
              className={`rounded-lg border px-3 py-2 text-sm font-medium transition ${
                difficulty === d
                  ? "border-brand-600 bg-brand-50 text-brand-700 dark:border-brand-500 dark:bg-brand-600/20 dark:text-brand-100"
                  : "border-slate-300 hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
              }`}
            >
              {label(d)}
            </button>
          ))}
        </div>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <div>
          <label className="label" htmlFor="topic">
            Topic
          </label>
          <select id="topic" className="input" value={topic} onChange={(e) => setTopic(e.target.value)}>
            <option value="">Random</option>
            {options.topics.map((t) => (
              <option key={t.topic} value={t.topic}>
                {label(t.topic)} ({t.count})
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="label" htmlFor="language">
            Language
          </label>
          <select id="language" className="input" value={language} onChange={(e) => setLanguage(e.target.value as Language)}>
            {options.languages.map((l) => (
              <option key={l.id} value={l.id} disabled={!l.enabled}>
                {l.label}
                {l.enabled ? "" : " (coming soon)"}
              </option>
            ))}
          </select>
        </div>
      </div>
      <div>
        <label className="label" htmlFor="company">
          Target company (optional)
        </label>
        <input
          id="company"
          className="input"
          placeholder="e.g. a product company you're preparing for"
          value={targetCompany}
          maxLength={100}
          onChange={(e) => setTargetCompany(e.target.value)}
        />
      </div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-xs text-slate-500 dark:text-slate-400">
          {options.defaultDurationMin} minutes · 3 hints available (each one lowers your problem-solving score)
          {hasActive && " · starting a new interview abandons the one in progress"}
        </p>
        <Button type="submit" busy={busy}>
          Start interview
        </Button>
      </div>
    </form>
  );
}

function HistoryTable({ sessions }: { sessions: SessionSummary[] }) {
  return (
    <div className="-mx-5 overflow-x-auto">
      <table className="w-full text-left text-sm">
        <thead className="border-b border-slate-200 text-xs text-slate-500 uppercase dark:border-slate-800 dark:text-slate-400">
          <tr>
            <th className="px-5 py-2 font-medium">Problem</th>
            <th className="px-3 py-2 font-medium">Difficulty</th>
            <th className="px-3 py-2 font-medium">Language</th>
            <th className="px-3 py-2 font-medium">Started</th>
            <th className="px-3 py-2 font-medium">Result</th>
            <th className="px-5 py-2" />
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
          {sessions.map((s) => {
            const isActive = ACTIVE_PHASES.has(s.phase);
            return (
              <tr key={s.id}>
                <td className="px-5 py-3">
                  <div className="font-medium">{s.problemTitle}</div>
                  <div className="mt-0.5 flex flex-wrap gap-1">
                    {s.tags.map((tag) => (
                      <span key={tag} className="text-xs text-slate-500">
                        #{tag}
                      </span>
                    ))}
                  </div>
                </td>
                <td className="px-3 py-3">
                  <DifficultyBadge difficulty={s.difficulty} />
                </td>
                <td className="px-3 py-3 text-slate-600 dark:text-slate-300">{label(s.language)}</td>
                <td className="px-3 py-3 whitespace-nowrap text-slate-600 dark:text-slate-300">{formatDate(s.startedAt)}</td>
                <td className="px-3 py-3">
                  {isActive ? (
                    <Badge tone="brand">In progress</Badge>
                  ) : s.finalVerdict ? (
                    <HireBadge verdict={s.finalVerdict} />
                  ) : s.phase === "ABANDONED" ? (
                    <Badge>Abandoned</Badge>
                  ) : s.evaluationStatus === "PENDING" ? (
                    <Badge tone="sky">Evaluating…</Badge>
                  ) : (
                    <Badge>{label(s.phase)}</Badge>
                  )}
                </td>
                <td className="px-5 py-3 text-right whitespace-nowrap">
                  {isActive ? (
                    <Link className="text-sm font-medium text-brand-600 hover:underline dark:text-brand-100" to={`/interview/${s.id}`}>
                      Resume
                    </Link>
                  ) : (
                    <span className="inline-flex gap-3">
                      {s.phase === "COMPLETED" && (
                        <Link className="text-sm font-medium text-brand-600 hover:underline dark:text-brand-100" to={`/interview/${s.id}/report`}>
                          Report
                        </Link>
                      )}
                      <Link className="text-sm font-medium text-slate-600 hover:underline dark:text-slate-300" to={`/interview/${s.id}/replay`}>
                        Replay
                      </Link>
                    </span>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
