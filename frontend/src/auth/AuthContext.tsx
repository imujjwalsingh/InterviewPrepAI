import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { getStoredSession, setSessionLostHandler, storeSession } from "../api/client";
import { Api } from "../api/endpoints";
import type { AuthResponse, UserView } from "../api/types";

interface AuthState {
  user: UserView | null;
  login: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserView | null>(() => getStoredSession()?.user ?? null);
  const queryClient = useQueryClient();

  const startSession = useCallback((session: AuthResponse) => {
    storeSession(session);
    setUser(session.user);
  }, []);

  const endSession = useCallback(() => {
    storeSession(null);
    setUser(null);
    queryClient.clear();
  }, [queryClient]);

  useEffect(() => {
    setSessionLostHandler(endSession);
  }, [endSession]);

  // Log out exactly when the token expires instead of waiting for the next 401.
  useEffect(() => {
    const session = getStoredSession();
    if (!session) {
      return;
    }
    const ms = new Date(session.expiresAt).getTime() - Date.now();
    const timer = window.setTimeout(endSession, Math.max(0, Math.min(ms, 2_147_000_000)));
    return () => window.clearTimeout(timer);
  }, [user, endSession]);

  const value = useMemo<AuthState>(
    () => ({
      user,
      login: async (email, password) => startSession(await Api.login(email, password)),
      register: async (name, email, password) => startSession(await Api.register(name, email, password)),
      logout: endSession,
    }),
    [user, startSession, endSession],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return ctx;
}
