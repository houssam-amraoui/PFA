import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import type { JobCardDto, JobDetailDto, JobInput, ManagedJobDto } from "../src/job-api";
import type { Page } from "../src/company-api";
import type { Role } from "../src/data";
import { authConfig, sessionFor } from "./auth-fixtures";

const companyId = "00000000-0000-0000-0000-000000000020";
const jobId = "00000000-0000-0000-0000-000000000030";
const company = { id: companyId, name: "Atlas Technologies", logoUrl: null };
const card: JobCardDto = {
  id: jobId,
  title: "Backend Java Developer",
  company,
  city: "Casablanca",
  country: "MA",
  workMode: "HYBRID",
  contractType: "FULL_TIME",
  minimumExperienceYears: 2,
  status: "PUBLISHED",
  applicationDeadline: "2026-10-30T23:59:59Z",
  publishedAt: "2026-09-20T10:00:00Z",
  eligibility: { canApply: true, reasonCode: null },
  favorite: false,
};
const detail: JobDetailDto = {
  ...card,
  description: "Build dependable services with a thoughtful engineering team.",
  educationLevel: "BACHELOR",
  skills: [
    { id: "skill-1", name: "Java", required: true, weight: 1 },
    { id: "skill-2", name: "Docker", required: false, weight: 1 },
  ],
  languages: [
    { id: "language-1", name: "English", minimumLevel: "INTERMEDIATE", required: true },
  ],
  currentApplication: null,
};

function managed(status: ManagedJobDto["status"] = "DRAFT", version = 4): ManagedJobDto {
  const allowedActions: ManagedJobDto["allowedActions"] = status === "DRAFT"
    ? ["EDIT", "PUBLISH", "ARCHIVE"]
    : status === "PUBLISHED"
      ? ["EDIT", "CLOSE", "ARCHIVE", "VIEW_MATCHES"]
      : status === "CLOSED"
        ? ["ARCHIVE"]
        : [];
  return {
    ...detail,
    status,
    publishedAt: status === "DRAFT" ? null : detail.publishedAt,
    version,
    createdAt: "2026-09-18T10:00:00Z",
    updatedAt: "2026-09-20T10:00:00Z",
    createdByUserId: "00000000-0000-0000-0000-000000000001",
    readiness: { embedding: "NOT_READY", matching: "NOT_READY", reasonCode: null, updatedAt: null },
    applicationCount: 0,
    allowedActions,
    eligibility: { canApply: false, reasonCode: "CANDIDATE_REQUIRED" },
    favorite: null,
  };
}

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": status >= 400 ? "application/problem+json" : "application/json" },
  });
}

function page<T>(items: T[], totalElements = items.length): Page<T> {
  return { items, page: 0, size: 3, totalElements, totalPages: totalElements ? Math.ceil(totalElements / 3) : 0 };
}

let activeRole: Role;
let currentManaged: ManagedJobDto;
let requests: { url: URL; method: string; body?: unknown }[];
let putResponse: ((input: JobInput & { version: number }) => Response) | undefined;
let missingDetail = false;

function open(path: string, role: Role = "candidate") {
  activeRole = role;
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={sessionFor(role)} />
    </MemoryRouter>,
  );
}

beforeEach(() => {
  activeRole = "candidate";
  currentManaged = managed();
  requests = [];
  putResponse = undefined;
  missingDetail = false;
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), "https://test.invalid");
    const method = init?.method ?? "GET";
    const body = init?.body ? JSON.parse(String(init.body)) : undefined;
    requests.push({ url, method, body });
    if (url.pathname.endsWith("/auth/config")) return json(authConfig);
    if (url.pathname.endsWith("/auth/csrf")) return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
    if (url.pathname.endsWith(`/companies/${companyId}/jobs`) && method === "GET")
      return json(page([currentManaged]));
    if (url.pathname.endsWith("/jobs") && method === "GET") return json(page([card], 7));
    if (url.pathname.endsWith(`/jobs/${jobId}`) && method === "GET") {
      if (missingDetail) return json({ status: 404, code: "NOT_FOUND", detail: "Not found" }, 404);
      return json(activeRole === "candidate" ? detail : currentManaged);
    }
    if (url.pathname.endsWith("/jobs") && method === "POST") {
      currentManaged = { ...managed("DRAFT", 0), ...body, id: jobId };
      return json(currentManaged, 201);
    }
    if (url.pathname.endsWith(`/jobs/${jobId}`) && method === "PUT") {
      if (putResponse) return putResponse(body as JobInput & { version: number });
      currentManaged = { ...currentManaged, ...body, version: currentManaged.version + 1 };
      return json(currentManaged);
    }
    if (url.pathname.endsWith(`/jobs/${jobId}/publish`) && method === "POST") {
      currentManaged = managed("PUBLISHED", currentManaged.version + 1);
      return json(currentManaged);
    }
    if (url.pathname.endsWith(`/jobs/${jobId}/close`) && method === "POST") {
      currentManaged = managed("CLOSED", currentManaged.version + 1);
      return json(currentManaged);
    }
    if (url.pathname.endsWith(`/jobs/${jobId}`) && method === "DELETE") {
      currentManaged = managed("ARCHIVED", currentManaged.version + 1);
      return new Response(null, { status: 204 });
    }
    throw new Error(`Unhandled ${method} ${url.pathname}${url.search}`);
  }));
});

describe("candidate job API integration", () => {
  it("stores search filters, sorting, and pagination in the URL-backed request", async () => {
    const user = userEvent.setup();
    open("/candidate/jobs");
    expect(await screen.findByRole("heading", { name: "Backend Java Developer" })).toBeVisible();
    expect(screen.queryByText(/High match|Moderate match|Low match/)).not.toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText("Work mode"), "Remote");
    await user.selectOptions(screen.getByLabelText("Sort by"), "Deadline");
    await user.click(screen.getByRole("button", { name: "Next" }));
    await waitFor(() => expect(requests.some(({ url }) =>
      url.pathname.endsWith("/jobs") &&
      url.searchParams.get("workMode") === "REMOTE" &&
      url.searchParams.get("sort") === "applicationDeadline,asc" &&
      url.searchParams.get("page") === "1" &&
      url.searchParams.get("size") === "3",
    )).toBe(true));
  });

  it("renders public requirements without management or match projections", async () => {
    open(`/candidate/jobs/${jobId}`);
    expect(await screen.findByRole("heading", { name: "About the opportunity" })).toBeVisible();
    expect(screen.getByText("English — Intermediate (required)")).toBeVisible();
    expect(screen.queryByText("Manage this opportunity")).not.toBeInTheDocument();
    expect(screen.queryByText("Why this matches")).not.toBeInTheDocument();
  });

  it("handles expired, closed, or missing public details as unavailable", async () => {
    missingDetail = true;
    open(`/candidate/jobs/${jobId}`);
    expect(await screen.findByText("Job unavailable")).toBeVisible();
  });
});

describe("managed job API integration", () => {
  it("requests the company-scoped list with URL-backed status filters", async () => {
    const user = userEvent.setup();
    open("/recruiter/jobs", "recruiter");
    expect(await screen.findByText("Backend Java Developer")).toBeVisible();
    await user.selectOptions(screen.getByLabelText("Status"), "Draft");
    await waitFor(() => expect(requests.some(({ url }) =>
      url.pathname.endsWith(`/companies/${companyId}/jobs`) && url.searchParams.get("status") === "DRAFT",
    )).toBe(true));
  });

  it("creates a title-only draft with the contract payload and routes to detail", async () => {
    const user = userEvent.setup();
    open("/recruiter/jobs/new", "recruiter");
    await user.type(screen.getByLabelText("Job title *"), "QA Engineer");
    await user.click(screen.getByRole("button", { name: "Save draft" }));
    expect(await screen.findByRole("heading", { name: "QA Engineer" })).toBeVisible();
    const creation = requests.find(({ url, method }) => url.pathname.endsWith("/jobs") && method === "POST");
    expect(creation?.body).toMatchObject({
      title: "QA Engineer",
      country: "MA",
      description: null,
      skills: [],
      languages: [],
      workMode: null,
      contractType: null,
    });
  });

  it("maps server field validation and preserves edited values", async () => {
    const user = userEvent.setup();
    currentManaged = managed("PUBLISHED");
    putResponse = () => json({
      status: 400,
      code: "VALIDATION_ERROR",
      detail: "Correct the indicated fields.",
      fieldErrors: [
        { field: "title", code: "TOO_LONG", message: "Use a shorter title." },
        { field: "skills[0].weight", code: "OUT_OF_RANGE", message: "Skill weight is invalid." },
      ],
    }, 400);
    open(`/recruiter/jobs/${jobId}/edit`, "recruiter");
    const title = await screen.findByLabelText("Job title *");
    await user.clear(title);
    await user.type(title, "Platform Engineer");
    await user.click(screen.getByRole("button", { name: "Save changes" }));
    expect(await screen.findByText("Use a shorter title.")).toBeVisible();
    expect(screen.getByText("Skill weight is invalid.")).toBeVisible();
    expect(title).toHaveValue("Platform Engineer");
  });

  it("submits versioned publish, close, and archive actions and refreshes state", async () => {
    const user = userEvent.setup();
    open(`/recruiter/jobs/${jobId}`, "recruiter");
    expect(await screen.findByText("Draft", { selector: ".badge" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Publish job" }));
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Publish job" }));
    expect(await screen.findByText("Published", { selector: ".badge" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Close job" }));
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Close job" }));
    expect(await screen.findByText("Closed", { selector: ".badge" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Archive job" }));
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Archive job" }));
    expect(await screen.findByText("Archived", { selector: ".badge" })).toBeVisible();
    const publish = requests.find(({ url }) => url.pathname.endsWith("/publish"));
    const close = requests.find(({ url }) => url.pathname.endsWith("/close"));
    const archive = requests.find(({ method }) => method === "DELETE");
    expect(publish?.body).toEqual({ version: 4 });
    expect(close?.body).toEqual({ version: 5 });
    expect(archive?.url.searchParams.get("version")).toBe("6");
  });
});
