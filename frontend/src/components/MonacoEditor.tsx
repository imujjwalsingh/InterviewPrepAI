import Editor from "@monaco-editor/react";
import { useEffect, useState } from "react";
import "../lib/monaco";
import type { CodeEditorProps } from "./CodeEditor";

function prefersDark(): boolean {
  return typeof window !== "undefined" && window.matchMedia?.("(prefers-color-scheme: dark)").matches;
}

export default function MonacoEditor({ language, value, onChange, readOnly = false, height = "100%" }: CodeEditorProps) {
  const [dark, setDark] = useState(prefersDark);

  useEffect(() => {
    const media = window.matchMedia?.("(prefers-color-scheme: dark)");
    if (!media) {
      return;
    }
    const listener = (e: MediaQueryListEvent) => setDark(e.matches);
    media.addEventListener("change", listener);
    return () => media.removeEventListener("change", listener);
  }, []);

  return (
    <Editor
      height={height}
      language={language}
      value={value}
      theme={dark ? "vs-dark" : "vs"}
      onChange={(v) => onChange?.(v ?? "")}
      options={{
        readOnly,
        minimap: { enabled: false },
        fontSize: 14,
        tabSize: 4,
        scrollBeyondLastLine: false,
        automaticLayout: true,
        renderLineHighlight: readOnly ? "none" : "line",
        wordWrap: "off",
        padding: { top: 8 },
      }}
    />
  );
}
