import type { MessageView, Phase } from "../api/types";
import type { ChatMessage } from "../components/interview/ChatPanel";

export type ChatAction =
  /** Server transcript after a (re)connect: authoritative, but keep in-flight streams and unechoed sends. */
  | { type: "reset"; messages: MessageView[] }
  | { type: "aiStart"; messageId: string; phase: Phase; at: string }
  | { type: "aiChunk"; messageId: string; delta: string; phase: Phase; at: string }
  | { type: "aiDone"; messageId: string; content: string; phase: Phase; createdAt: string }
  | { type: "userEcho"; message: MessageView }
  | { type: "localUser"; id: string; content: string; phase: Phase; createdAt: string }
  | { type: "localFailed"; id: string };

export function toChat(messages: MessageView[]): ChatMessage[] {
  return messages.map((m) => ({ ...m }));
}

function upsert(messages: ChatMessage[], id: string, update: (existing: ChatMessage | undefined) => ChatMessage): ChatMessage[] {
  const index = messages.findIndex((m) => m.id === id);
  if (index < 0) {
    return [...messages, update(undefined)];
  }
  const next = messages.slice();
  next[index] = update(messages[index]);
  return next;
}

export function chatReducer(state: ChatMessage[], action: ChatAction): ChatMessage[] {
  switch (action.type) {
    case "reset": {
      const server = toChat(action.messages);
      const serverIds = new Set(server.map((m) => m.id));
      const recentUserContents = server
        .filter((m) => m.role === "USER")
        .slice(-10)
        .map((m) => m.content);
      const keep = state.filter(
        (m) => !serverIds.has(m.id) && (m.streaming || (m.pending && !recentUserContents.includes(m.content))),
      );
      return [...server, ...keep];
    }
    case "aiStart":
      return upsert(state, action.messageId, (existing) =>
        existing ?? { id: action.messageId, role: "AI", content: "", phase: action.phase, createdAt: action.at, streaming: true },
      );
    case "aiChunk":
      return upsert(state, action.messageId, (existing) =>
        existing
          ? { ...existing, content: existing.content + action.delta }
          : { id: action.messageId, role: "AI", content: action.delta, phase: action.phase, createdAt: action.at, streaming: true },
      );
    case "aiDone":
      // The DONE content is authoritative (the solution-leak guard may have rewritten the streamed text).
      return upsert(state, action.messageId, (existing) => ({
        ...(existing ?? { id: action.messageId, role: "AI" as const }),
        content: action.content,
        phase: action.phase,
        createdAt: action.createdAt,
        streaming: false,
      }));
    case "userEcho": {
      if (state.some((m) => m.id === action.message.id)) {
        return state;
      }
      const pendingIndex = state.findIndex((m) => m.pending && m.content === action.message.content);
      if (pendingIndex >= 0) {
        const next = state.slice();
        next[pendingIndex] = { ...action.message };
        return next;
      }
      return [...state, { ...action.message }];
    }
    case "localUser":
      return [
        ...state,
        { id: action.id, role: "USER", content: action.content, phase: action.phase, createdAt: action.createdAt, pending: true },
      ];
    case "localFailed":
      return state.filter((m) => m.id !== action.id);
  }
}
