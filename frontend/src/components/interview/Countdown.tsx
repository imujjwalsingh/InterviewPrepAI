import { formatDuration } from "../../lib/format";
import { useNow } from "../../lib/useNow";

/** Time left until `endsAt`: neutral, amber under 15 minutes, red under 5. */
export function Countdown({ endsAt, stopped }: { endsAt: string; stopped: boolean }) {
  const now = useNow(1000);
  const secondsLeft = Math.max(0, (new Date(endsAt).getTime() - now) / 1000);
  const tone = stopped
    ? "bg-slate-100 text-slate-500 dark:bg-slate-800 dark:text-slate-400"
    : secondsLeft < 5 * 60
      ? "bg-rose-100 text-rose-800 dark:bg-rose-900/40 dark:text-rose-200"
      : secondsLeft < 15 * 60
        ? "bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-200"
        : "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-200";
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-md px-2 py-1 font-mono text-sm font-semibold tabular-nums ${tone}`}
      title="Time left in the interview"
    >
      <svg viewBox="0 0 20 20" className="h-3.5 w-3.5" fill="currentColor" aria-hidden="true">
        <path d="M10 2a8 8 0 1 0 0 16 8 8 0 0 0 0-16Zm.75 4a.75.75 0 0 0-1.5 0v4c0 .2.08.39.22.53l2.5 2.5a.75.75 0 1 0 1.06-1.06l-2.28-2.28V6Z" />
      </svg>
      {stopped ? "--:--" : formatDuration(secondsLeft)}
    </span>
  );
}
