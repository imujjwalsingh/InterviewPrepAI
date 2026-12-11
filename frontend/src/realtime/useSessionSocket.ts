import { useCallback, useEffect, useRef, useState } from "react";
import { Client, type IMessage } from "@stomp/stompjs";
import { getAccessToken } from "../api/client";
import { Api } from "../api/endpoints";
import type { Phase, SessionEvent, SocketError } from "../api/types";

export type SocketState = "connecting" | "connected" | "disconnected";

interface Handlers {
  onEvent: (event: SessionEvent) => void;
  onError?: (error: SocketError) => void;
  /** Called on every (re)connect: the page refetches the session so nothing missed while offline is lost. */
  onConnected?: () => void;
}

function brokerUrl(): string {
  const scheme = window.location.protocol === "https:" ? "wss" : "ws";
  return `${scheme}://${window.location.host}/ws`;
}

function parse<T>(message: IMessage): T | null {
  try {
    return JSON.parse(message.body) as T;
  } catch {
    return null;
  }
}

/**
 * STOMP connection for one interview session. Subscribes to /topic/session/{id} (server events) and
 * /user/queue/errors (errors for frames this client sent). Publishing falls back to the REST twins of each
 * client→server message when the socket is down, so the interview keeps working without WebSockets.
 */
export function useSessionSocket(sessionId: string | undefined, handlers: Handlers) {
  const [state, setState] = useState<SocketState>("connecting");
  const clientRef = useRef<Client | null>(null);
  const handlersRef = useRef(handlers);
  handlersRef.current = handlers;

  useEffect(() => {
    if (!sessionId) {
      return;
    }
    const client = new Client({
      brokerURL: brokerUrl(),
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      // Re-read the token on every attempt so a reconnect after re-login uses the fresh one.
      beforeConnect: async (c) => {
        const token = getAccessToken();
        c.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {};
      },
      onConnect: () => {
        setState("connected");
        client.subscribe(`/topic/session/${sessionId}`, (message) => {
          const event = parse<SessionEvent>(message);
          if (event) {
            handlersRef.current.onEvent(event);
          }
        });
        client.subscribe("/user/queue/errors", (message) => {
          const error = parse<SocketError>(message);
          if (error) {
            handlersRef.current.onError?.(error);
          }
        });
        handlersRef.current.onConnected?.();
      },
      onStompError: (frame) => {
        handlersRef.current.onError?.({
          code: frame.headers["message"] ?? "STOMP_ERROR",
          message: frame.body || frame.headers["message"] || "Real-time connection error",
        });
      },
      onWebSocketClose: () => setState("disconnected"),
      onDisconnect: () => setState("disconnected"),
    });
    clientRef.current = client;
    setState("connecting");
    client.activate();
    return () => {
      clientRef.current = null;
      void client.deactivate();
    };
  }, [sessionId]);

  const publish = useCallback(
    (suffix: string, body: unknown, fallback: () => Promise<unknown>): Promise<void> => {
      const client = clientRef.current;
      if (client?.connected && sessionId) {
        client.publish({ destination: `/app/session/${sessionId}/${suffix}`, body: JSON.stringify(body) });
        return Promise.resolve();
      }
      return fallback().then(() => undefined);
    },
    [sessionId],
  );

  const sendMessage = useCallback(
    (content: string) => publish("message", { content }, () => Api.sendMessage(sessionId!, content)),
    [publish, sessionId],
  );
  const sendSnapshot = useCallback(
    (code: string) => publish("snapshot", { code }, () => Api.snapshot(sessionId!, code)),
    [publish, sessionId],
  );
  const sendPhase = useCallback(
    (targetPhase: Phase) => publish("phase", { targetPhase }, () => Api.changePhase(sessionId!, targetPhase)),
    [publish, sessionId],
  );

  return { state, sendMessage, sendSnapshot, sendPhase };
}
