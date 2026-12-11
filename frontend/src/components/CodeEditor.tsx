import { lazy, Suspense } from "react";
import { Spinner } from "./ui";

export interface CodeEditorProps {
  language: string;
  value: string;
  onChange?: (value: string) => void;
  readOnly?: boolean;
  height?: string;
}

// Monaco (~several MB) is only downloaded on pages that show code.
const MonacoEditor = lazy(() => import("./MonacoEditor"));

export function CodeEditor(props: CodeEditorProps) {
  return (
    <Suspense
      fallback={
        <div className="flex h-full min-h-40 items-center justify-center text-sm text-slate-500">
          <Spinner small /> <span className="ml-2">Loading editor…</span>
        </div>
      }
    >
      <MonacoEditor {...props} />
    </Suspense>
  );
}
