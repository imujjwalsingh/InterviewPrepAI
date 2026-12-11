import type { Phase } from "../../api/types";

const STEPS: { phase: Phase; label: string }[] = [
  { phase: "INTRO", label: "Intro" },
  { phase: "APPROACH", label: "Approach" },
  { phase: "CODING", label: "Coding" },
  { phase: "REVIEW", label: "Review" },
];

export function PhaseStepper({ phase }: { phase: Phase }) {
  const ended = phase === "COMPLETED" || phase === "ABANDONED";
  const current = STEPS.findIndex((s) => s.phase === phase);
  return (
    <ol className="flex items-center gap-1" aria-label="Interview phases">
      {STEPS.map((step, i) => {
        const done = ended || (current >= 0 && i < current);
        const active = i === current;
        return (
          <li key={step.phase} className="flex items-center gap-1">
            <span
              aria-current={active ? "step" : undefined}
              className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                active
                  ? "bg-brand-600 text-white"
                  : done
                    ? "bg-brand-100 text-brand-700 dark:bg-brand-600/20 dark:text-brand-100"
                    : "bg-slate-100 text-slate-500 dark:bg-slate-800 dark:text-slate-400"
              }`}
            >
              {step.label}
            </span>
            {i < STEPS.length - 1 && <span className="h-px w-2 bg-slate-300 dark:bg-slate-700" />}
          </li>
        );
      })}
    </ol>
  );
}
