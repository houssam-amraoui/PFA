import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/app/App";
import type { CompanyView, InvitationView, MemberView, Page } from "../src/features/company/company-api";
import { authConfig, sessionFor } from "./auth-fixtures";

const companyId = "00000000-0000-0000-0000-000000000020";
const adminId = "00000000-0000-0000-0000-000000000010";
const recruiterId = "00000000-0000-0000-0000-000000000011";

const company: CompanyView = {
  id: companyId,
  name: "Atlas Technologies",
  description: "We build thoughtful software that helps ambitious businesses grow.",
  industry: "Software & technology",
  website: "https://example.com",
  city: "Casablanca",
  country: "MA",
  logoUrl: null,
  version: 2,
  verificationStatus: "VERIFIED",
  verificationReason: null,
  createdAt: "2026-01-12T00:00:00Z",
  updatedAt: "2026-09-20T00:00:00Z",
  capabilities: { canEdit: true, canManageMembers: true, canPublish: true },
};

const admin: MemberView = {
  id: adminId,
  companyId,
  user: { id: "user-admin", firstName: "Sara", lastName: "El Mansouri", email: "sara@example.com", role: "COMPANY_ADMIN", enabled: true, emailVerified: true, version: 0 },
  role: "COMPANY_ADMIN",
  active: true,
  version: 1,
  createdAt: "2026-01-12T00:00:00Z",
  canChangeActive: false,
};

const recruiter: MemberView = {
  id: recruiterId,
  companyId,
  user: { id: "user-recruiter", firstName: "Omar", lastName: "Benali", email: "omar@example.com", role: "RECRUITER", enabled: true, emailVerified: true, version: 0 },
  role: "RECRUITER",
  active: true,
  version: 2,
  createdAt: "2026-03-03T00:00:00Z",
  canChangeActive: true,
};

const invitation: InvitationView = {
  id: "invitation-1",
  companyId,
  email: "nadia@example.com",
  status: "PENDING",
  createdAt: "2026-09-22T00:00:00Z",
  expiresAt: "2026-09-29T00:00:00Z",
};

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status,
  headers: { "Content-Type": status >= 400 ? "application/problem+json" : "application/json" },
});
const page = <T,>(items: T[]): Page<T> => ({ items, page: 0, size: 20, totalElements: items.length, totalPages: items.length ? 1 : 0 });

function open(path: string, session = sessionFor("company-admin")) {
  return render(<MemoryRouter initialEntries={[path]}><App initialSession={session} /></MemoryRouter>);
}

function defaultApi(input: RequestInfo | URL, init?: RequestInit) {
  const url = new URL(String(input), "https://test.invalid");
  const method = init?.method ?? "GET";
  if (url.pathname.endsWith("/auth/config")) return json(authConfig);
  if (url.pathname.endsWith("/auth/csrf")) return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
  if (url.pathname.endsWith(`/companies/${companyId}`) && method === "GET") return json(company);
  if (url.pathname.endsWith(`/companies/${companyId}/members`) && method === "GET") return json(page([admin, recruiter]));
  if (url.pathname.endsWith(`/companies/${companyId}/invitations`) && method === "GET") return json(page([invitation]));
  if (url.pathname.endsWith(`/companies/${companyId}/members/${adminId}`)) return json(admin);
  if (url.pathname.endsWith(`/companies/${companyId}/members/${recruiterId}`)) return json(recruiter);
  throw new Error(`Unhandled ${method} ${url.pathname}${url.search}`);
}

beforeEach(() => {
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => defaultApi(input, init)));
});

describe("company API integration", () => {
  it("reads verification state and keeps recruiter company access read-only", async () => {
    open("/recruiter/company", sessionFor("recruiter"));
    expect(await screen.findByText("Verified", { selector: ".badge" })).toBeVisible();
    expect(screen.getByText(/Published opportunities can be shown/)).toBeVisible();
    expect(screen.queryByRole("link", { name: "Edit company" })).not.toBeInTheDocument();
  });

  it("creates a company, refreshes membership, and routes to its profile", async () => {
    const user = userEvent.setup();
    const setupSession = sessionFor("company-admin", { membership: null, setupRequired: true, permissions: ["CREATE_COMPANY"] });
    const activeSession = sessionFor("company-admin");
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname.endsWith("/companies") && init?.method === "POST") {
        expect(JSON.parse(String(init.body))).toMatchObject({ name: "Northstar Labs", industry: "Technology", city: "Rabat", country: "MA" });
        return json({ ...company, name: "Northstar Labs", industry: "Technology", city: "Rabat", version: 0, verificationStatus: "PENDING", capabilities: { canEdit: true, canManageMembers: true, canPublish: false } }, 201);
      }
      if (url.pathname.endsWith("/auth/me")) return json(activeSession);
      return defaultApi(input, init);
    });
    open("/company-admin/company/new", setupSession);
    await user.type(screen.getByLabelText("Company name *"), "Northstar Labs");
    await user.type(screen.getByLabelText("Industry"), "Technology");
    await user.type(screen.getByLabelText("City"), "Rabat");
    await user.type(screen.getByLabelText("Country"), "MA");
    await user.click(screen.getByRole("button", { name: "Create company" }));
    expect(await screen.findByRole("heading", { name: "Northstar Labs" })).toBeVisible();
    expect(screen.getByText("Pending", { selector: ".badge" })).toBeVisible();
  });

  it("updates the company with its current version", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname.endsWith(`/companies/${companyId}`) && init?.method === "PUT") {
        const body = JSON.parse(String(init.body));
        expect(body.version).toBe(2);
        return json({ ...company, industry: body.industry, version: 3 });
      }
      return defaultApi(input, init);
    });
    open("/company-admin/company", sessionFor("company-admin"));
    await user.click(await screen.findByRole("link", { name: "Edit company" }));
    const industry = await screen.findByLabelText("Industry");
    await user.clear(industry);
    await user.type(industry, "Product engineering");
    await user.click(screen.getByRole("button", { name: "Save company" }));
    expect(await screen.findByText("Product engineering")).toBeVisible();
  });
});

describe("recruiter management API integration", () => {
  it("stores filters in the URL and requests filtered memberships", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname.endsWith(`/companies/${companyId}/members`) && (init?.method ?? "GET") === "GET") {
        if (url.searchParams.get("active") === "false") return json(page([{ ...recruiter, active: false }]));
        return json(page([admin, recruiter]));
      }
      return defaultApi(input, init);
    });
    open("/company-admin/members");
    expect(await screen.findByText("Omar Benali")).toBeVisible();
    await user.selectOptions(screen.getByLabelText("Status"), "false");
    await waitFor(() => expect(vi.mocked(fetch).mock.calls.some(([input]) => String(input).includes("active=false"))).toBe(true));
    expect(await screen.findByText("Inactive", { selector: ".badge" })).toBeVisible();
  });

  it("submits a versioned status change and refreshes member state", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname.endsWith(`/members/${recruiterId}`) && init?.method === "PATCH") {
        expect(JSON.parse(String(init.body))).toEqual({ active: false, version: 2 });
        return json({ ...recruiter, active: false, version: 3 });
      }
      return defaultApi(input, init);
    });
    open(`/company-admin/members/${recruiterId}`);
    expect(await screen.findByRole("heading", { name: "Omar Benali" })).toBeVisible();
    expect(screen.getByText("03 Mar 2026")).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Deactivate member" }));
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Deactivate member" }));
    expect(await screen.findByText("Inactive", { selector: ".badge" })).toBeVisible();
  });

  it("keeps invitation input and shows duplicate feedback", async () => {
    const user = userEvent.setup();
    vi.mocked(fetch).mockImplementation(async (input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname.endsWith(`/companies/${companyId}/members`) && init?.method === "POST")
        return json({ code: "INVITATION_PENDING", status: 409, detail: "Pending invitation" }, 409);
      return defaultApi(input, init);
    });
    open("/company-admin/members/invite");
    const email = screen.getByLabelText("Email address *");
    await user.type(email, "new@example.com");
    await user.click(screen.getByRole("button", { name: "Send invitation" }));
    expect(await screen.findByText("A pending invitation already exists for this email.")).toBeVisible();
    expect(email).toHaveValue("new@example.com");
  });
});

describe("company permission integration", () => {
  it("denies direct editing and hides member navigation without permissions", async () => {
    open("/company-admin/company/edit", sessionFor("company-admin", { permissions: [] }));
    expect(await screen.findByRole("heading", { name: "Access denied" })).toBeVisible();
    expect(screen.queryByRole("link", { name: "Recruiting team" })).not.toBeInTheDocument();
  });

  it("uses canChangeActive to protect the last administrator", async () => {
    open(`/company-admin/members/${adminId}`);
    expect(await screen.findByRole("heading", { name: "Sara El Mansouri" })).toBeVisible();
    expect(screen.getByRole("button", { name: "Deactivate member" })).toBeDisabled();
    expect(screen.getByText(/keep at least one active administrator/)).toBeVisible();
  });
});
