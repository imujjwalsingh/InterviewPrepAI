import type { ProblemView } from "../../api/types";
import { label } from "../../lib/format";
import { Markdown } from "../Markdown";
import { Badge, DifficultyBadge } from "../ui";

export function ProblemPanel({ problem }: { problem: ProblemView }) {
  return (
    <div className="space-y-5 p-4">
      <div>
        <h1 className="text-lg font-semibold">{problem.title}</h1>
        <div className="mt-2 flex flex-wrap items-center gap-1.5">
          <DifficultyBadge difficulty={problem.difficulty} />
          {problem.tags.map((tag) => (
            <Badge key={tag}>{label(tag)}</Badge>
          ))}
          <span className="ml-1 text-xs text-slate-500 dark:text-slate-400">
            {problem.timeLimitMs / 1000}s · {problem.memoryLimitMb} MB
          </span>
        </div>
      </div>
      <Markdown>{problem.statement}</Markdown>
      {problem.constraints && (
        <section>
          <h2 className="mb-2 text-sm font-semibold">Constraints</h2>
          <Markdown>{problem.constraints}</Markdown>
        </section>
      )}
      {problem.sampleTests.length > 0 && (
        <section className="space-y-3">
          <h2 className="text-sm font-semibold">Examples</h2>
          {problem.sampleTests.map((t, i) => (
            <div key={t.id} className="rounded-lg border border-slate-200 p-3 dark:border-slate-800">
              <p className="mb-2 text-xs font-medium text-slate-500 dark:text-slate-400">Example {i + 1}</p>
              <div className="grid gap-2 sm:grid-cols-2">
                <div>
                  <p className="label">Input</p>
                  <pre className="pre">{t.input}</pre>
                </div>
                <div>
                  <p className="label">Output</p>
                  <pre className="pre">{t.expectedOutput}</pre>
                </div>
              </div>
            </div>
          ))}
        </section>
      )}
    </div>
  );
}
