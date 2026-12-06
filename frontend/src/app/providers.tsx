import { useState, type ReactNode } from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AuthProvider } from "../features/auth/auth-session";
import type { SessionView } from "../features/auth/auth-api";
import { DemoProvider } from "../shared/prototype-store";

export function AppProviders({
  children,
  initialSession,
}: {
  children: ReactNode;
  initialSession?: SessionView | null;
}) {
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: { retry: false },
          mutations: { retry: false },
        },
      }),
  );

  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider initialSession={initialSession}>
        <DemoProvider>{children}</DemoProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
