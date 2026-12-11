import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";

/** Renders trusted-enough markdown (problem statements, AI messages). Raw HTML is not enabled. */
export function Markdown({ children, className = "" }: { children: string; className?: string }) {
  return (
    <div className={`markdown ${className}`}>
      <ReactMarkdown remarkPlugins={[remarkGfm]}>{children}</ReactMarkdown>
    </div>
  );
}
