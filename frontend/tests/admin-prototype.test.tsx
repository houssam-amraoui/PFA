import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import { authConfig, sessionFor } from "./auth-fixtures";

function json(body: unknown, status = 200) {
  return Promise.resolve(
    new Response(JSON.stringify(body), {
      status,
      headers: { "Content-Type": "application/json" },
    }),
  );
}

const users = [
  { id: "1", firstName: "Amine", lastName: "Bennani", email: "amine.bennani@example.com", role: "CANDIDATE", enabled: true, emailVerified: true, version: 0, createdAt: "2026-09-12T00:00:00Z", updatedAt: "2026-09-12T00:00:00Z", membership: null, canChangeEnabled: true },
  { id: "2", firstName: "Sara", lastName: "El Mansouri", email: "sara@example.com", role: "COMPANY_ADMIN", enabled: true, emailVerified: true, version: 0, createdAt: "2026-01-12T00:00:00Z", updatedAt: "2026-01-12T00:00:00Z", membership: { id: "m1", companyId: "1", companyName: "Atlas Technologies", active: true }, canChangeEnabled: true },
  { id: "3", firstName: "Omar", lastName: "Benali", email: "omar@example.com", role: "RECRUITER", enabled: false, emailVerified: true, version: 0, createdAt: "2026-03-03T00:00:00Z", updatedAt: "2026-03-03T00:00:00Z", membership: { id: "m2", companyId: "1", companyName: "Atlas Technologies", active: true }, canChangeEnabled: true },
  { id: "4", firstName: "Nadia", lastName: "Karim", email: "nadia.karim@example.com", role: "PLATFORM_ADMIN", enabled: true, emailVerified: true, version: 0, createdAt: "2026-01-04T00:00:00Z", updatedAt: "2026-01-04T00:00:00Z", membership: null, canChangeEnabled: false },
];
const companies = [
  { id: "1", name: "Atlas Technologies", description: "We build thoughtful software.", industry: "Software & technology", website: "https://example.com", city: "Casablanca", country: "Morocco", logoUrl: null, version: 0, verificationStatus: "PENDING", verificationReason: null, verifiedAt: null, createdAt: "2026-09-10T00:00:00Z", updatedAt: "2026-09-10T00:00:00Z", memberCount: 3, jobCount: 2, allowedDecisions: ["VERIFIED", "REJECTED"] },
  { id: "2", name: "Nova Digital", description: "A product studio.", industry: "Digital products", website: "https://nova.example.com", city: "Rabat", country: "Morocco", logoUrl: null, version: 0, verificationStatus: "VERIFIED", verificationReason: null, verifiedAt: "2026-08-19T00:00:00Z", createdAt: "2026-08-18T00:00:00Z", updatedAt: "2026-08-19T00:00:00Z", memberCount: 2, jobCount: 1, allowedDecisions: ["REJECTED"] },
];
const job = (id: string, status: "DRAFT" | "PUBLISHED" | "CLOSED" | "ARCHIVED") => ({
  id, title: id === "1" ? "Backend Java Developer" : "Data Analyst", company: { id: "1", name: "Atlas Technologies", logoUrl: null }, city: "Casablanca", country: "Morocco", workMode: "HYBRID", contractType: "FULL_TIME", minimumExperienceYears: 2, status, applicationDeadline: "2026-12-01T00:00:00Z", publishedAt: status === "PUBLISHED" ? "2026-09-10T00:00:00Z" : null, eligibility: { canApply: false, reasonCode: "CANDIDATE_REQUIRED" }, favorite: null, description: "A carefully described opportunity.", educationLevel: "BACHELOR", skills: [], languages: [], currentApplication: null, version: 0, createdAt: "2026-09-01T00:00:00Z", updatedAt: "2026-09-10T00:00:00Z", companyVerification: "VERIFIED", moderation: { lastAction: null, reason: null, actedAt: null }, allowedActions: status === "PUBLISHED" ? ["CLOSE", "ARCHIVE"] : status === "DRAFT" || status === "CLOSED" ? ["ARCHIVE"] : [],
});
const jobs = [job("1", "PUBLISHED"), job("4", "DRAFT")];

function page<T>(items: T[]) {
  return { items, page: 0, size: 3, totalElements: items.length, totalPages: items.length ? 1 : 0 };
}

beforeEach(() => {
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), "https://test.invalid");
    if (url.pathname === "/api/v1/auth/config") return json(authConfig);
    if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
    if (url.pathname === "/api/v1/admin/dashboard") return json({ asOf: "2026-09-20T00:00:00Z", users: { total: 248, enabled: 240, disabled: 8, byRole: {} }, companies: { total: 32, byVerification: { PENDING: 2, VERIFIED: 29, REJECTED: 1 } }, jobs: { total: 86, byStatus: { DRAFT: 5, PUBLISHED: 60, CLOSED: 20, ARCHIVED: 1 } }, applications: { total: 412, byStatus: {} }, unreadNotificationCount: 0 });
    if (url.pathname === "/api/v1/admin/users") {
      const role = url.searchParams.get("role");
      const enabled = url.searchParams.get("enabled");
      return json(page(users.filter((item) => (!role || item.role === role) && (enabled === null || item.enabled === (enabled === "true")))));
    }
    if (url.pathname === "/api/v1/admin/companies") {
      const status = url.searchParams.get("verificationStatus");
      return json(page(companies.filter((item) => !status || item.verificationStatus === status)));
    }
    if (url.pathname === "/api/v1/admin/jobs") return json(page(jobs));
    const userMatch = url.pathname.match(/^\/api\/v1\/admin\/users\/(\w+)(?:\/enabled)?$/);
    if (userMatch) {
      const found = users.find((item) => item.id === userMatch[1])!;
      if (init?.method === "PATCH") {
        const request = JSON.parse(String(init.body)) as { enabled: boolean };
        Object.assign(found, { enabled: request.enabled, version: found.version + 1 });
        return json(found);
      }
      return json(found);
    }
    const companyMatch = url.pathname.match(/^\/api\/v1\/admin\/companies\/(\w+)(?:\/verification)?$/);
    if (companyMatch) {
      const found = companies.find((item) => item.id === companyMatch[1])!;
      if (init?.method === "PATCH") {
        const request = JSON.parse(String(init.body)) as { status: string };
        Object.assign(found, { verificationStatus: request.status, version: found.version + 1, allowedDecisions: request.status === "VERIFIED" ? ["REJECTED"] : ["VERIFIED"] });
        return json(found);
      }
      return json(found);
    }
    const jobMatch = url.pathname.match(/^\/api\/v1\/admin\/jobs\/(\w+)(?:\/(close|archive))?$/);
    if (jobMatch) {
      const found = jobs.find((item) => item.id === jobMatch[1])!;
      if (init?.method === "POST") {
        const nextStatus = jobMatch[2] === "close" ? "CLOSED" : "ARCHIVED";
        Object.assign(found, { status: nextStatus, version: found.version + 1, allowedActions: nextStatus === "CLOSED" ? ["ARCHIVE"] : [] });
        return json(found);
      }
      return json(found);
    }
    return json({ status: 503, code: "SERVICE_UNAVAILABLE" }, 503);
  }));
});

function open(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={sessionFor("admin")} />
    </MemoryRouter>,
  );
}

describe("platform administration prototype", () => {
  it("shows the four basic platform counts", async () => {
    open("/admin/dashboard");

    expect(await screen.findByText("Platform users")).toBeVisible();
    expect(screen.getByText("248")).toBeVisible();
    expect(screen.getByText("Companies")).toBeVisible();
    expect(screen.getByText("32")).toBeVisible();
    expect(screen.getByText("Jobs")).toBeVisible();
    expect(screen.getByText("86")).toBeVisible();
    expect(screen.getByText("Applications")).toBeVisible();
    expect(screen.getByText("412")).toBeVisible();
  });

  it("filters users by role and account state", async () => {
    const user = userEvent.setup();
    open("/admin/users");

    await screen.findByRole("cell", { name: "Amine Bennani" });
    await user.selectOptions(screen.getByLabelText("Role"), "Recruiter");
    expect(await screen.findByRole("cell", { name: "Omar Benali" })).toBeVisible();
    expect(screen.queryByRole("cell", { name: "Amine Bennani" })).not.toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText("Status"), "Disabled");
    expect(screen.getByRole("cell", { name: "Omar Benali" })).toBeVisible();
  });

  it("confirms an account status change and preserves platform-admin safeguards", async () => {
    const user = userEvent.setup();
    const view = open("/admin/users/1");

    await user.click(await screen.findByRole("button", { name: "Disable account" }));
    await user.type(within(screen.getByRole("dialog")).getByLabelText(/Reason/), "Policy review");
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Confirm change" }));
    expect(await screen.findByText("Disabled", { selector: ".badge" })).toBeVisible();
    expect(screen.getByRole("status")).toHaveTextContent("Amine Bennani was updated");

    view.unmount();
    open("/admin/users/4");
    await screen.findByText("Nadia Karim");
    expect(screen.queryByRole("button", { name: "Disable account" })).not.toBeInTheDocument();
    expect(screen.getByText(/platform administration safeguards/)).toBeVisible();
  });

  it("filters the verification queue and confirms a decision", async () => {
    const user = userEvent.setup();
    const view = open("/admin/companies");

    await screen.findByRole("cell", { name: "Atlas Technologies" });
    await user.selectOptions(screen.getByLabelText("Status"), "Pending");
    expect(await screen.findByRole("cell", { name: "Atlas Technologies" })).toBeVisible();
    expect(screen.queryByRole("cell", { name: "Nova Digital" })).not.toBeInTheDocument();

    view.unmount();
    open("/admin/companies/1");
    await user.click(await screen.findByRole("button", { name: "Verify company" }));
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Confirm change" }));
    expect(await screen.findByText("Verified", { selector: ".badge" })).toBeVisible();
  });

  it("offers only moderation actions valid for the job state", async () => {
    const user = userEvent.setup();
    const view = open("/admin/jobs/4");

    await screen.findByText("Data Analyst");
    expect(screen.queryByRole("button", { name: "Close job" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Archive job" })).toBeVisible();

    view.unmount();
    open("/admin/jobs/1");
    await user.click(await screen.findByRole("button", { name: "Close job" }));
    await user.type(within(screen.getByRole("dialog")).getByLabelText(/Reason/), "Policy review");
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Confirm change" }));
    expect(await screen.findByText("Closed", { selector: ".badge" })).toBeVisible();
  });
});
