import { useEffect, useRef, useState, type KeyboardEvent } from "react";
import type { MessageRole, Phase } from "../../api/types";
import { formatTime } from "../../lib/format";
import { Markdown } from "../Markdown";
import { Button } from "../ui";

export interface ChatMessage {
  id: string;
  role: MessageRole;
  content: string;
  phase: Phase;
  createdAt: string;
  /** AI message still streaming (between AI_MESSAGE_START and AI_MESSAGE_DONE). */
  streaming?: boolean;
  /** Optimistic user message not yet echoed by the server. */
  pending?: boolean;
}

export function ChatPanel({
  messages,
  disabled,
  onSend,
}: {
  messages: ChatMessage[];
  disabled: boolean;
  onSend: (content: string) => void;
}) {
  const [draft, setDraft] = useState("");
  const scrollRef = useRef<HTMLDivElement>(null);
  const stickToBottom = useRef(true);

  // Auto-scroll while streaming, unless the user scrolled up to read something.
  const lastContentLength = messages.length > 0 ? messages[messages.length - 1].content.length : 0;
  useEffect(() => {
    const el = scrollRef.current;
    if (el && stickToBottom.current) {
      el.scrollTop = el.scrollHeight;
    }
  }, [messages.length, lastContentLength]);

  function onScroll() {
    const el = scrollRef.current;
    if (el) {
      stickToBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < 60;
    }
  }

  function send() {
    const content = draft.trim();
    if (!content || disabled) {
      return;
    }
    onSend(content);
    setDraft("");
    stickToBottom.current = true;
  }

  function onKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      send();
    }
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div ref={scrollRef} onScroll={onScroll} className="min-h-0 flex-1 space-y-3 overflow-y-auto px-4 py-3">
        {messages.length === 0 && (
          <p className="py-8 text-center text-sm text-slate-500 dark:text-slate-400">The interviewer will join in a moment…</p>
        )}
        {messages.map((m) => (
          <MessageBubble key={m.id} message={m} />
        ))}
      </div>
      <div className="border-t border-slate-200 p-3 dark:border-slate-800">
        <div className="flex items-end gap-2">
          <textarea
            className="input max-h-40 min-h-[2.5rem] resize-none"
            rows={2}
            placeholder={disabled ? "The interview has ended" : "Ask a question or explain your thinking…  (Enter to send, Shift+Enter for a new line)"}
            value={draft}
            maxLength={4000}
            disabled={disabled}
            onChange={(e) => setDraft(e.target.value)}
            onKeyDown={onKeyDown}
            aria-label="Message to the interviewer"
          />
          <Button onClick={send} disabled={disabled || !draft.trim()} aria-label="Send message">
            Send
          </Button>
        </div>
      </div>
    </div>
  );
}

function MessageBubble({ message }: { message: ChatMessage }) {
  if (message.role === "SYSTEM") {
    return <p className="text-center text-xs text-slate-500 dark:text-slate-400">{message.content}</p>;
  }
  const isUser = message.role === "USER";
  return (
    <div className={`flex ${isUser ? "justify-end" : "justify-start"}`}>
      <div className={`max-w-[88%] ${isUser ? "items-end" : "items-start"} flex flex-col`}>
        <div
          className={`rounded-2xl px-3.5 py-2 ${
            isUser
              ? "rounded-br-sm bg-brand-600 text-white"
              : "rounded-bl-sm bg-slate-100 text-slate-900 dark:bg-slate-800 dark:text-slate-100"
          } ${message.pending ? "opacity-70" : ""}`}
        >
          {isUser ? (
            <p className="text-sm whitespace-pre-wrap">{message.content}</p>
          ) : message.streaming && message.content.length === 0 ? (
            <TypingDots />
          ) : (
            <Markdown>{message.content}</Markdown>
          )}
        </div>
        <span className="mt-0.5 px-1 text-[11px] text-slate-400">
          {isUser ? "You" : "Interviewer"}
          {message.streaming ? " · typing…" : ` · ${formatTime(message.createdAt)}`}
        </span>
      </div>
    </div>
  );
}

function TypingDots() {
  return (
    <span className="flex items-center gap-1 py-1.5" aria-label="Interviewer is typing">
      {[0, 1, 2].map((i) => (
        <span
          key={i}
          className="typing-dot h-1.5 w-1.5 rounded-full bg-slate-500 dark:bg-slate-400"
          style={{ animationDelay: `${i * 0.15}s` }}
        />
      ))}
    </span>
  );
}
