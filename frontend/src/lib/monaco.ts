// Bundles Monaco locally (no CDN): @monaco-editor/react is pointed at the npm package, and Vite builds the
// editor web worker. Java and Python only need Monarch syntax highlighting, which runs on the main thread,
// so the generic editor worker is the only worker required.
import * as monaco from "monaco-editor";
import EditorWorker from "monaco-editor/editor/editor.worker?worker";
import { loader } from "@monaco-editor/react";

self.MonacoEnvironment = {
  getWorker: () => new EditorWorker(),
};

loader.config({ monaco });

export { monaco };
