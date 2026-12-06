import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  authApi,
  refreshAccessToken,
  setAccessToken,
  setAuthLostHandler,
  type AuthConfig,
  type SessionView,
} from "./auth-api";

type AuthContextValue = {
  session: SessionView | null;
  config: AuthConfig | undefined;
  configError: boolean;
  restoring: boolean;
  expired: boolean;
  login: (email: string, password: string) => Promise<SessionView>;
  logout: () => Promise<void>;
  refreshSession: () => Promise<SessionView>;
  clearSession: () => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({
  children,
  initialSession,
}: {
  children: ReactNode;
  initialSession?: SessionView | null;
}) {
  const queryClient = useQueryClient();
  const [session, setSession] = useState<SessionView | null>(
    initialSession ?? null,
  );
  const [restoring, setRestoring] = useState(initialSession === undefined);
  const [expired, setExpired] = useState(false);
  const authenticated = useRef(Boolean(initialSession));
  const configQuery = useQuery({
    queryKey: ["auth", "config"],
    queryFn: authApi.config,
    retry: false,
    staleTime: 5 * 60_000,
  });

  const clearSession = useCallback(() => {
    authenticated.current = false;
    setAccessToken(null);
    setSession(null);
    queryClient.removeQueries({
      predicate: (query) => query.queryKey[0] !== "auth",
    });
  }, [queryClient]);

  useEffect(() => {
    setAuthLostHandler(() => {
      const wasAuthenticated = authenticated.current;
      clearSession();
      if (wasAuthenticated) setExpired(true);
    });
    return () => setAuthLostHandler(null);
  }, [clearSession]);

  useEffect(() => {
    if (initialSession !== undefined) return;
    let active = true;
    void refreshAccessToken()
      .then((response) => {
        if (!active) return;
        authenticated.current = true;
        setSession(response.session);
      })
      .catch(() => {
        if (active) setSession(null);
      })
      .finally(() => {
        if (active) setRestoring(false);
      });
    return () => {
      active = false;
    };
  }, [initialSession]);

  return (
    <AuthContext.Provider
      value={{
        session,
        config: configQuery.data,
        configError: configQuery.isError,
        restoring,
        expired,
        login: async (email, password) => {
          const response = await authApi.login(email, password);
          setAccessToken(response.accessToken);
          authenticated.current = true;
          setExpired(false);
          setSession(response.session);
          return response.session;
        },
        logout: async () => {
          try {
            await authApi.logout();
          } finally {
            clearSession();
            setExpired(false);
          }
        },
        refreshSession: async () => {
          const refreshed = await authApi.me();
          authenticated.current = true;
          setSession(refreshed);
          return refreshed;
        },
        clearSession,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const auth = useContext(AuthContext);
  if (!auth) throw new Error("AuthProvider is required");
  return auth;
}
