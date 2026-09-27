import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import type { CandidateDashboard } from "../src/dashboard-api";
import type { Role } from "../src/data";
import { authConfig, sessionFor } from "./auth-fixtures";
import {
  applicationId,
  candidateDashboardFixture,
  companyDashboardFixture,
  companyId,
  interviewId,
  jobId,
} from "./dashboard-fixtures";

function json(body: unknown, status = 200) {
  return Promise.resolve(new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  }));
}

function open(path: string, role: Role, session = sessionFor(role)) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={session} />
    </MemoryRouter>,
  );
}

let candidateResponse: CandidateDashboard;
let requests: string[];

beforeEach(() => {
  candidateResponse = candidateDashboardFixture;
  requests = [];
  vi.stubGlobal("fetch", vi.fn((input: RequestInfo | URL) => {
    const url = new URL(String(input), "https://test.invalid");
    requests.push(url.pathname);
    if (url.pathname === "/api/v1/auth/config") return json(authConfig);
    if (url.pathname === "/api/v1/candidates/me/dashboard") return json(candidateResponse);
    if (url.pathname === `/api/v1/companies/${companyId}/dashboard`) return json(companyDashboardFixture);
    throw new Error(`Unhandled GET ${url.pathname}${url.search}`);
  }));
});

afterEach(() => vi.unstubAllGlobals());

describe("candidate dashboard API integration", () => {
  it("loads the bounded summary and preserves navigation targets", async () => {
    open("/candidate/dashboard", "candidate");

    expect(await screen.findByRole("heading", { name: "Backend Java Developer" })).toBeVisible();
    expect(requests).toContain("/api/v1/candidates/me/dashboard");
    const main = within(screen.getByRole("main"));
    expect(main.getByRole("link", { name: /Recommended jobs 3/ })).toHaveAttribute("href", "/candidate/recommended");
    expect(main.getByRole("link", { name: /Active applications 3/ })).toHaveAttribute("href", "/candidate/applications");
    expect(main.getByRole("link", { name: /Upcoming interview 1/ })).toHaveAttribute("href", "/candidate/interviews");
    expect(main.getByRole("link", { name: /Analyzed CVs 2/ })).toHaveAttribute("href", "/candidate/cvs");
    expect(main.getByRole("link", { name: /Backend Java Developer Atlas Technologies/ })).toHaveAttribute("href", `/candidate/applications/${applicationId}`);
    expect(main.getByRole("link", { name: "View invitation" })).toHaveAttribute("href", `/candidate/interviews/${interviewId}`);
    expect(main.getByRole("link", { name: /Review 2 unread notifications/ })).toHaveAttribute("href", "/candidate/notifications");
  });

  it("keeps non-AI summaries usable when recommendation readiness fails", async () => {
    candidateResponse = {
      ...candidateDashboardFixture,
      recommendations: {
        ...candidateDashboardFixture.recommendations,
        readiness: {
          embedding: "FAILED",
          matching: "FAILED",
          reasonCode: "PROVIDER_UNAVAILABLE",
          updatedAt: "2026-09-26T10:00:00Z",
        },
      },
    };
    open("/candidate/dashboard", "candidate");

    expect(await screen.findByText(/AI-assisted recommendations are temporarily unavailable/)).toBeVisible();
    const main = within(screen.getByRole("main"));
    expect(main.getByRole("link", { name: /Active applications 3/ })).toBeVisible();
    expect(main.getByRole("link", { name: /Upcoming interview 1/ })).toBeVisible();
    expect(main.getByRole("link", { name: /Analyzed CVs 2/ })).toBeVisible();
    expect(main.getByRole("link", { name: "Explore all jobs" })).toHaveAttribute("href", "/candidate/jobs");
    expect(main.getByText("Your application journey")).toBeVisible();
  });
});

describe("company dashboard API integration", () => {
  it.each(["recruiter", "company-admin"] as const)(
    "loads company-scoped summaries and links for %s",
    async (role) => {
      open(`/${role}/dashboard`, role);

      expect(await screen.findByRole("link", { name: /Unread notifications 2/ })).toBeVisible();
      expect(requests).toContain(`/api/v1/companies/${companyId}/dashboard`);
      const main = within(screen.getByRole("main"));
      expect(main.getByRole("link", { name: /Open opportunities 1/ })).toHaveAttribute("href", `/${role}/jobs`);
      expect(main.getByRole("link", { name: /Applications 3/ })).toHaveAttribute("href", `/${role}/applications`);
      expect(main.getByRole("link", { name: /Backend Java Developer Published/ })).toHaveAttribute("href", `/${role}/jobs/${jobId}`);
      expect(main.getByRole("link", { name: /Amine Bennani Interview/ })).toHaveAttribute("href", `/${role}/applications/${applicationId}`);
      expect(main.getByRole("link", { name: "View interview" })).toHaveAttribute("href", `/${role}/interviews/${interviewId}`);
    },
  );

  it("uses the restored session setup gate without requesting a company dashboard", () => {
    open(
      "/company-admin/dashboard",
      "company-admin",
      sessionFor("company-admin", {
        membership: null,
        setupRequired: true,
        permissions: ["CREATE_COMPANY"],
      }),
    );

    expect(screen.getByRole("link", { name: "Create company" })).toHaveAttribute("href", "/company-admin/company/new");
    expect(requests).not.toContain(`/api/v1/companies/${companyId}/dashboard`);
  });
});
