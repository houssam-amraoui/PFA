import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import { isRole } from "../src/auth";
import { authConfig, sessionFor } from "./auth-fixtures";
import {
  candidateDashboardFixture,
  companyDashboardFixture,
} from "./dashboard-fixtures";

function json(body: unknown, status = 200) {
  return Promise.resolve(new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  }));
}

beforeEach(() => {
  let companyRejected = false;
  vi.stubGlobal("fetch", vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), "https://test.invalid");
    if (url.pathname === "/api/v1/auth/config") return json(authConfig);
    if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
    if (url.pathname === "/api/v1/candidates/me/dashboard") return json(candidateDashboardFixture);
    if (/\/api\/v1\/companies\/[^/]+\/dashboard$/.test(url.pathname)) return json(companyDashboardFixture);
    if (url.pathname === "/api/v1/admin/dashboard") return json({ asOf: "2026-09-20T00:00:00Z", users: { total: 1, enabled: 1, disabled: 0, byRole: {} }, companies: { total: 1, byVerification: { PENDING: 1, VERIFIED: 0, REJECTED: 0 } }, jobs: { total: 1, byStatus: { DRAFT: 0, PUBLISHED: 1, CLOSED: 0, ARCHIVED: 0 } }, applications: { total: 1, byStatus: {} }, unreadNotificationCount: 0 });
    if (url.pathname === "/api/v1/admin/users") return json({ items: [], page: 0, size: 3, totalElements: 0, totalPages: 0 });
    if (url.pathname === "/api/v1/admin/users/1") return json({ id: "1", firstName: "Amine", lastName: "Bennani", email: "amine@example.com", role: "CANDIDATE", enabled: true, emailVerified: true, version: 0, createdAt: "2026-09-01T00:00:00Z", updatedAt: "2026-09-01T00:00:00Z", membership: null, canChangeEnabled: true });
    if (url.pathname === "/api/v1/admin/companies") return json({ items: [], page: 0, size: 3, totalElements: 0, totalPages: 0 });
    if (url.pathname === "/api/v1/admin/companies/1" || url.pathname === "/api/v1/admin/companies/1/verification") {
      if (init?.method === "PATCH") companyRejected = true;
      const rejected = companyRejected;
      return json({ id: "1", name: "Atlas Technologies", description: "A software company.", industry: "Software", website: "https://example.com", city: "Casablanca", country: "Morocco", logoUrl: null, version: rejected ? 1 : 0, verificationStatus: rejected ? "REJECTED" : "PENDING", verificationReason: rejected ? "Policy review" : null, verifiedAt: null, createdAt: "2026-09-01T00:00:00Z", updatedAt: "2026-09-01T00:00:00Z", memberCount: 1, jobCount: 1, allowedDecisions: rejected ? ["VERIFIED"] : ["VERIFIED", "REJECTED"] });
    }
    if (url.pathname === "/api/v1/admin/jobs") return json({ items: [], page: 0, size: 3, totalElements: 0, totalPages: 0 });
    if (url.pathname === "/api/v1/admin/jobs/1") return json({ id: "1", title: "Backend Java Developer", company: { id: "1", name: "Atlas Technologies", logoUrl: null }, city: "Casablanca", country: "Morocco", workMode: "HYBRID", contractType: "FULL_TIME", minimumExperienceYears: 2, status: "PUBLISHED", applicationDeadline: null, publishedAt: "2026-09-01T00:00:00Z", eligibility: { canApply: false, reasonCode: "CANDIDATE_REQUIRED" }, favorite: null, description: "An opportunity.", educationLevel: "BACHELOR", skills: [], languages: [], currentApplication: null, version: 0, createdAt: "2026-09-01T00:00:00Z", updatedAt: "2026-09-01T00:00:00Z", companyVerification: "VERIFIED", moderation: { lastAction: null, reason: null, actedAt: null }, allowedActions: ["CLOSE", "ARCHIVE"] });
    return json({ status: 503, code: "SERVICE_UNAVAILABLE", detail: "Service unavailable." }, 503);
  }));
});

function open(path = "/candidate/dashboard") {
  const role = path.split("/")[1];
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={isRole(role) ? sessionFor(role) : null} />
    </MemoryRouter>,
  );
}
const paths = [
  "/sign-in",
  "/register",
  "/verify",
  "/forgot-password",
  "/reset-password",
  "/candidate/dashboard",
  "/candidate/profile",
  "/candidate/profile/edit",
  "/candidate/cvs",
  "/candidate/cvs/upload",
  "/candidate/cvs/1",
  "/candidate/cvs/1/analysis",
  "/candidate/jobs",
  "/candidate/recommended",
  "/candidate/favorites",
  "/candidate/jobs/1",
  "/candidate/jobs/1/apply",
  "/candidate/applications",
  "/candidate/applications/1",
  "/candidate/interviews",
  "/candidate/interviews/1",
  "/candidate/notifications",
  "/candidate/settings",
  ...["recruiter", "company-admin"].flatMap((role) =>
    [
      "dashboard",
      "company",
      "company/new",
      "company/edit",
      "jobs",
      "jobs/new",
      "jobs/1",
      "jobs/1/edit",
      "jobs/1/matches",
      "jobs/1/matches/1",
      "applications",
      "applications/1",
      "applications/1/schedule",
      "interviews",
      "interviews/1",
      "interviews/1/edit",
      "notifications",
      "settings",
    ]
      .filter(
        (path) =>
          role !== "recruiter" ||
          !["company/new", "company/edit"].includes(path),
      )
      .map((path) => `/${role}/${path}`),
  ),
  "/company-admin/members",
  "/company-admin/members/invite",
  "/company-admin/members/1",
  ...[
    "dashboard",
    "users",
    "users/1",
    "companies",
    "companies/1",
    "jobs",
    "jobs/1",
    "notifications",
    "settings",
  ].map((path) => `/admin/${path}`),
];
describe("screen inventory", () => {
  it.each(paths)("renders %s with a meaningful heading", async (path) => {
    open(path);
    expect((await screen.findAllByRole("heading", { level: 1 })).length).toBeGreaterThan(
      0,
    );
    expect(
      screen.queryByText("This page is unavailable"),
    ).not.toBeInTheDocument();
    document
      .querySelectorAll<HTMLElement>(
        'button, a[href], input:not([type="hidden"]), select, textarea',
      )
      .forEach((control) => expect(control).toHaveAccessibleName());
    document
      .querySelectorAll<HTMLElement>('[tabindex="0"]')
      .forEach((region) => expect(region).toHaveAccessibleName());
    const ids = [...document.querySelectorAll<HTMLElement>("[id]")].map(
      (element) => element.id,
    );
    expect(new Set(ids).size).toBe(ids.length);
  });
});
describe("candidate prototype journeys", () => {
  it("navigates between recommendations and saved jobs", async () => {
    const user = userEvent.setup();
    open();
    await user.click(await screen.findByRole("link", { name: "Explore my matches" }));
    expect(
      screen.getByRole("heading", { name: "Recommended for you" }),
    ).toBeVisible();
    await user.click(screen.getAllByRole("link", { name: "Saved jobs" })[0]);
    expect(
      screen.getByRole("heading", { name: "Backend Java Developer" }),
    ).toBeVisible();
  });
  it("keeps upload unavailable when its server policy cannot be loaded", async () => {
    open("/candidate/cvs/upload");
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Upload requirements could not be loaded",
    );
    expect(screen.getByLabelText("Choose CV file")).toBeDisabled();
  });
  it("validates required fields and password confirmation", async () => {
    const user = userEvent.setup();
    open("/reset-password?token=demo-reset");
    await user.type(screen.getByLabelText("New password *"), "password123");
    await user.type(
      screen.getByLabelText("Confirm password *"),
      "different123",
    );
    await user.click(
      screen.getByRole("button", { name: "Save password" }),
    );
    expect(await screen.findByText("Passwords must match.")).toBeVisible();
  });
});
describe("role flows and feedback", () => {
  it("shows company membership only for authenticated company admins", () => {
    const recruiter = open("/recruiter/dashboard");
    expect(
      screen.getByRole("heading", {
        name: "Good people build great things, Sara.",
      }),
    ).toBeVisible();
    expect(
      screen.queryByRole("link", { name: "Recruiting team" }),
    ).not.toBeInTheDocument();
    recruiter.unmount();
    open("/company-admin/dashboard");
    expect(screen.getByRole("link", { name: "Recruiting team" })).toBeVisible();
  });
  it("marks notifications read and shows the unread empty state", async () => {
    const user = userEvent.setup();
    open("/candidate/notifications");
    await user.click(screen.getByRole("button", { name: "Mark all as read" }));
    await user.click(screen.getByRole("checkbox", { name: "Unread only" }));
    expect(screen.getByText("You’re all caught up")).toBeVisible();
  });
  it("offers recoverable loading, empty, and error previews", async () => {
    const user = userEvent.setup();
    open();
    const state = screen.getByLabelText("Preview screen state");
    await user.selectOptions(state, "Loading");
    expect(
      screen.getByRole("status", { name: "Loading preview" }),
    ).toBeVisible();
    await user.selectOptions(state, "Error");
    await user.click(screen.getByRole("button", { name: "Retry" }));
    expect(
      screen.getByRole("heading", { name: /A new chapter/ }),
    ).toBeVisible();
  });
  it("summarizes candidate CV, recommendation, application, and interview activity", async () => {
    open();
    expect(await screen.findByRole("link", { name: /Analyzed CVs 2/ })).toBeVisible();
    expect(
      within(screen.getByRole("main")).getByRole("link", {
        name: /Recommended jobs 3/,
      }),
    ).toBeVisible();
    expect(screen.getByRole("link", { name: /Active applications 3/ })).toBeVisible();
    expect(screen.getByRole("link", { name: /Upcoming interview 1/ })).toBeVisible();
    expect(screen.getByText("Your profile, at a glance")).toBeVisible();
  });
  it("keeps candidate non-AI actions available when matching is unavailable", async () => {
    const user = userEvent.setup();
    open();
    await screen.findByRole("link", { name: /Analyzed CVs 2/ });
    await user.selectOptions(
      screen.getByLabelText("Preview screen state"),
      "AI unavailable",
    );
    expect(screen.getByText(/AI-assisted recommendations are temporarily unavailable/)).toBeVisible();
    expect(
      within(screen.getByRole("main"))
        .getAllByRole("link", { name: "Explore jobs" })
        .every((link) => link.getAttribute("href") === "/candidate/jobs"),
    ).toBe(true);
    expect(screen.getByRole("link", { name: /Analyzed CVs 2/ })).toBeVisible();
    expect(screen.getByText("Your application journey")).toBeVisible();
  });
  it("summarizes recruiter notifications and preserves other summaries during partial data", async () => {
    const user = userEvent.setup();
    open("/recruiter/dashboard");
    expect(await screen.findByRole("link", { name: /Unread notifications 2/ })).toBeVisible();
    await user.selectOptions(
      screen.getByLabelText("Preview screen state"),
      "Partial data",
    );
    expect(screen.getByText(/Recent application activity could not be loaded/)).toBeVisible();
    expect(screen.getByRole("link", { name: /Open opportunities 1/ })).toBeVisible();
    expect(screen.getByRole("link", { name: /Upcoming interviews 1/ })).toBeVisible();
  });
  it("confirms an admin decision", async () => {
    const user = userEvent.setup();
    open("/admin/companies/1");
    await user.click(await screen.findByRole("button", { name: "Reject company" }));
    await user.type(within(screen.getByRole("dialog")).getByLabelText(/Reason/), "Policy review");
    await user.click(
      within(screen.getByRole("dialog")).getByRole("button", {
        name: "Confirm change",
      }),
    );
    await waitFor(() => expect(fetch).toHaveBeenCalledWith(
      "/api/v1/admin/companies/1/verification",
      expect.objectContaining({ method: "PATCH" }),
    ));
    expect(await screen.findByText("Rejected", { selector: ".badge" })).toBeVisible();
  });
});
