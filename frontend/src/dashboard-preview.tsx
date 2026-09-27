import { createContext, useContext, type ReactNode } from "react";

export type DashboardPreviewState =
  | "Ready"
  | "Loading"
  | "Empty"
  | "Partial data"
  | "AI unavailable"
  | "Error";

const DashboardPreviewContext = createContext<DashboardPreviewState>("Ready");

export function DashboardPreviewProvider({
  children,
  state,
}: {
  children: ReactNode;
  state: DashboardPreviewState;
}) {
  return (
    <DashboardPreviewContext.Provider value={state}>
      {children}
    </DashboardPreviewContext.Provider>
  );
}

export function useDashboardPreview() {
  return useContext(DashboardPreviewContext);
}
