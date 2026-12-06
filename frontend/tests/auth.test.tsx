import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/app/App";
import { apiRequest, setAccessToken } from "../src/features/auth/auth-api";
import { authConfig, sessionFor, tokenFor } from "./auth-fixtures";

const json = (body: unknown, status = 200, headers?: HeadersInit) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", ...headers },
  });
const empty = (status = 204) => new Response(null, { status });
const problem = (code: string, status: number, detail: string) =>
  json({ code, status, detail }, status);

function open(path: string, session = null as ReturnType<typeof sessionFor> | null | undefined) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={session} />
    </MemoryRouter>,
  );
}

function defaultApi(url: string, init?: RequestInit) {
  const path = new URL(url, "https://test.invalid").pathname;
  if (path.endsWith("/auth/config")) return json(authConfig);
  if (path.endsWith("/auth/csrf"))
    return json({ token: "csrf-token", headerName: "X-CSRF-TOKEN" });
  if (path.endsWith("/auth/refresh"))
    return problem("SESSION_EXPIRED", 401, "The session expired.");
  throw new Error(`Unhandled ${init?.method ?? "GET"} ${path}`);
}

beforeEach(() => {
  setAccessToken(null);
  vi.stubGlobal("fetch", vi.fn((input: RequestInfo | URL, init?: RequestInit) =>
    Promise.resolve(defaultApi(String(input), init)),
  ));
});

describe("authentication API integration", () => {
  it("registers with the current terms version and routes to verification", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/config"))
        return json({ ...authConfig, emailVerificationEnabled: true });
      if (path.endsWith("/auth/register")) {
        expect(init?.credentials).toBe("include");
        expect(new Headers(init?.headers).get("X-CSRF-TOKEN")).toBe("csrf-token");
        expect(JSON.parse(String(init?.body))).toMatchObject({
          accountType: "COMPANY",
          termsAccepted: true,
          termsVersion: authConfig.termsVersion,
        });
        return json({ userId: "user-1", nextStep: "VERIFY_EMAIL" }, 201);
      }
      return defaultApi(String(input), init);
    });
    open("/register", null);
    await waitFor(() => expect(fetch).toHaveBeenCalledWith(expect.stringContaining("/auth/config"), expect.anything()));
    await user.selectOptions(screen.getByLabelText("Account type"), "COMPANY");
    await user.type(screen.getByLabelText("First name *"), "Sara");
    await user.type(screen.getByLabelText("Last name *"), "Amrani");
    await user.type(screen.getByLabelText("Email address *"), "sara@example.com");
    await user.type(screen.getByLabelText("Password *"), "a-secure-password");
    await user.type(screen.getByLabelText("Confirm password *"), "a-secure-password");
    await user.click(screen.getByRole("checkbox"));
    await user.click(screen.getByRole("button", { name: "Create account" }));
    expect(await screen.findByRole("heading", { name: "Check your inbox" })).toBeVisible();
  });

  it("signs in from backend claims and routes to the claimed dashboard", async () => {
    const user = userEvent.setup();
    let loginCompleted = false;
    let postLoginCsrfRequests = 0;
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/login")) {
        loginCompleted = true;
        return json(tokenFor("recruiter"));
      }
      if (path.endsWith("/auth/csrf") && loginCompleted) {
        postLoginCsrfRequests += 1;
        return json({ token: "post-login-csrf", headerName: "X-CSRF-TOKEN" });
      }
      if (path.endsWith("/mutation")) {
        expect(new Headers(init?.headers).get("X-CSRF-TOKEN")).toBe("post-login-csrf");
        return empty();
      }
      return defaultApi(String(input), init);
    });
    open("/sign-in", null);
    await user.type(screen.getByLabelText("Email address *"), "recruiter@example.com");
    await user.type(screen.getByLabelText("Password *"), "a-secure-password");
    await user.click(screen.getByRole("button", { name: "Sign in" }));
    expect(await screen.findByRole("heading", { name: /Good people build great things/ })).toBeVisible();
    expect(screen.queryByLabelText("Preview role")).not.toBeInTheDocument();
    await apiRequest<void>("/mutation", { method: "POST" });
    expect(postLoginCsrfRequests).toBe(1);
  });

  it("restores a session through one refresh request", async () => {
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/refresh")) return json(tokenFor("candidate"));
      return defaultApi(String(input), init);
    });
    render(
      <MemoryRouter initialEntries={["/candidate/dashboard"]}>
        <App />
      </MemoryRouter>,
    );
    expect(screen.getByRole("status")).toHaveTextContent("Restoring your session");
    expect(await screen.findByRole("heading", { name: /A new chapter/ })).toBeVisible();
    expect(vi.mocked(fetch).mock.calls.filter(([input]) => String(input).endsWith("/auth/refresh"))).toHaveLength(1);
  });

  it("refreshes once and retries one eligible GET", async () => {
    setAccessToken("expired-token");
    let resourceCalls = 0;
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/refresh")) return json(tokenFor("candidate"));
      if (path.endsWith("/protected")) {
        resourceCalls += 1;
        if (resourceCalls === 1) return problem("SESSION_EXPIRED", 401, "Expired");
        expect(new Headers(init?.headers).get("Authorization")).toBe("Bearer access-candidate");
        return json({ ok: true });
      }
      return defaultApi(String(input), init);
    });
    await expect(apiRequest<{ ok: boolean }>("/protected")).resolves.toEqual({ ok: true });
    expect(resourceCalls).toBe(2);
  });

  it("does not retry an ineligible POST after a 401", async () => {
    setAccessToken("expired-token");
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/mutation")) return problem("SESSION_EXPIRED", 401, "Expired");
      return defaultApi(String(input), init);
    });
    await expect(apiRequest("/mutation", { method: "POST", body: "{}" })).rejects.toMatchObject({ code: "SESSION_EXPIRED" });
    expect(vi.mocked(fetch).mock.calls.filter(([input]) => String(input).endsWith("/mutation"))).toHaveLength(1);
  });

  it("logs out and prevents browser-visible access to the workspace", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/logout")) return empty();
      return defaultApi(String(input), init);
    });
    open("/candidate/settings", sessionFor("candidate"));
    await user.click(screen.getByRole("button", { name: "Sign out" }));
    expect(await screen.findByRole("button", { name: "Sign in" })).toBeVisible();
    expect(screen.queryByRole("navigation", { name: "Main navigation" })).not.toBeInTheDocument();
  });

  it("connects generic recovery and password reset", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/forgot-password")) return json({ message: "If eligible" }, 202);
      if (path.endsWith("/auth/reset-password")) return empty();
      return defaultApi(String(input), init);
    });
    const view = open("/forgot-password", null);
    await user.type(screen.getByLabelText("Email address *"), "unknown@example.com");
    await user.click(screen.getByRole("button", { name: "Send reset instructions" }));
    expect(await screen.findByText(/If an eligible account exists/)).toBeVisible();
    view.unmount();
    open("/reset-password?token=reset-token", null);
    await user.type(screen.getByLabelText("New password *"), "a-new-password-123");
    await user.type(screen.getByLabelText("Confirm password *"), "a-new-password-123");
    await user.click(screen.getByRole("button", { name: "Save password" }));
    expect(await screen.findByRole("button", { name: "Sign in" })).toBeVisible();
  });

  it("changes the password and clears the authenticated session", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/change-password")) return empty();
      return defaultApi(String(input), init);
    });
    open("/candidate/settings", sessionFor("candidate"));
    await user.type(screen.getByLabelText("Current password *"), "old-password-123");
    await user.type(screen.getByLabelText("New password *"), "new-password-123");
    await user.type(screen.getByLabelText("Confirm new password *"), "new-password-123");
    await user.click(screen.getByRole("button", { name: "Change password" }));
    expect(await screen.findByRole("button", { name: "Sign in" })).toBeVisible();
  });

  it("verifies an account and supports a generic resend acknowledgement", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const path = new URL(String(input), "https://test.invalid").pathname;
      if (path.endsWith("/auth/config"))
        return json({ ...authConfig, emailVerificationEnabled: true });
      if (path.endsWith("/auth/verify-email")) return empty();
      if (path.endsWith("/auth/resend-verification"))
        return json({ message: "If eligible" }, 202);
      return defaultApi(String(input), init);
    });
    const verification = open("/verify?verification=enabled&token=verification-token", null);
    await user.click(screen.getByRole("button", { name: "Confirm account" }));
    expect(await screen.findByRole("heading", { name: "Account verified" })).toBeVisible();
    verification.unmount();
    open("/verify?verification=enabled", null);
    await user.type(screen.getByLabelText("Email address *"), "unknown@example.com");
    await user.click(screen.getByRole("button", { name: "Resend verification" }));
    expect(await screen.findByText(/If an eligible account exists/)).toBeVisible();
  });

  it("uses authenticated role claims for forbidden handling", () => {
    open("/admin/users", sessionFor("candidate"));
    expect(screen.getByRole("heading", { name: "Access denied" })).toBeVisible();
    expect(screen.getByRole("link", { name: "Back to overview" })).toHaveAttribute("href", "/candidate/dashboard");
  });
});
