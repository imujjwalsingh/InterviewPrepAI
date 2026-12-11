import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Api } from "../api/endpoints";
import type { ProblemAdminSummary, ValidationStatus } from "../api/types";
import { useToast } from "../components/Toasts";
import { Badge, Button, Card, DifficultyBadge, EmptyState, ErrorBanner, errorMessage, PageLoader, type Tone } from "../components/ui";
import { label } from "../lib/format";

const VALIDATION_TONE: Record<ValidationStatus, Tone> = {
  NOT_VALIDATED: "slate",
  PENDING: "sky",
  PASSED: "green",
  FAILED: "rose",
};

export function AdminPage() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const problems = useQuery({
    queryKey: ["admin", "problems"],
    queryFn: Api.adminProblems,
    // While any validation runs in the sandbox, refresh to pick up its result.
    refetchInterval: (q) => (q.state.data?.some((p) => p.validationStatus === "PENDING") ? 3000 : false),
  });

  const validate = useMutation({
    mutationFn: (id: string) => Api.validateProblem(id),
    onSuccess: (_, id) => {
      queryClient.setQueryData<ProblemAdminSummary[]>(["admin", "problems"], (all) =>
        all?.map((p) => (p.id === id ? { ...p, validationStatus: "PENDING" } : p)),
      );
      toast("Validation queued: the reference solution is running in the sandbox.", "info");
    },
    onError: (error) => toast(errorMessage(error), "error"),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Problem bank</h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Validation runs each problem's reference solution against every test case in the sandbox. Create and edit problems
          via the admin API (see Swagger UI).
        </p>
      </div>
      <Card>
        {problems.isPending ? (
          <PageLoader />
        ) : problems.error ? (
          <ErrorBanner error={problems.error} />
        ) : problems.data.length === 0 ? (
          <EmptyState>No problems yet.</EmptyState>
        ) : (
          <div className="-mx-5 overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 text-xs text-slate-500 uppercase dark:border-slate-800 dark:text-slate-400">
                <tr>
                  <th className="px-5 py-2 font-medium">Problem</th>
                  <th className="px-3 py-2 font-medium">Difficulty</th>
                  <th className="px-3 py-2 font-medium">Status</th>
                  <th className="px-3 py-2 font-medium">Tests</th>
                  <th className="px-3 py-2 font-medium">Validation</th>
                  <th className="px-5 py-2" />
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {problems.data.map((p) => (
                  <tr key={p.id}>
                    <td className="px-5 py-3">
                      <div className="font-medium">{p.title}</div>
                      <div className="mt-0.5 text-xs text-slate-500">
                        {p.slug} · {p.tags.map((t) => `#${t}`).join(" ")}
                      </div>
                    </td>
                    <td className="px-3 py-3">
                      <DifficultyBadge difficulty={p.difficulty} />
                    </td>
                    <td className="px-3 py-3">
                      <Badge tone={p.status === "PUBLISHED" ? "green" : "slate"}>{label(p.status)}</Badge>
                    </td>
                    <td className="px-3 py-3 whitespace-nowrap text-slate-600 tabular-nums dark:text-slate-300">
                      {p.testCount} ({p.sampleCount} sample)
                    </td>
                    <td className="px-3 py-3">
                      <Badge tone={VALIDATION_TONE[p.validationStatus]}>{label(p.validationStatus)}</Badge>
                    </td>
                    <td className="px-5 py-3 text-right">
                      <Button
                        size="sm"
                        variant="secondary"
                        disabled={p.validationStatus === "PENDING"}
                        busy={validate.isPending && validate.variables === p.id}
                        onClick={() => validate.mutate(p.id)}
                      >
                        Validate
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}
