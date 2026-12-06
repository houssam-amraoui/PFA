import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/app/App";
import type { RecruiterApplication } from "../src/features/applications/application-api";
import { sessionFor } from "./auth-fixtures";

const applicationId = "00000000-0000-0000-0000-000000000101";
const jobId = "00000000-0000-0000-0000-000000000102";
const cvId = "00000000-0000-0000-0000-000000000103";
const candidateId = "00000000-0000-0000-0000-000000000104";
const companyId = "00000000-0000-0000-0000-000000000020";

function json(body: unknown, status = 200) {
  return Promise.resolve(new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } }));
}
function page<T>(items: T[], totalElements = items.length) {
  return { items, page: 0, size: 3, totalElements, totalPages: totalElements ? Math.ceil(totalElements / 3) : 0 };
}

const card = {
  id: applicationId, version: 2,
  job: { id: jobId, title: "Backend Java Developer", company: { id: companyId, name: "Atlas Technologies" } },
  currentStatus: "UNDER_REVIEW", submittedAt: "2026-09-20T10:00:00Z", updatedAt: "2026-09-21T10:00:00Z",
} as const;
const candidateApplication = {
  ...card, coverLetter: "I enjoy building reliable services.",
  cv: { id: cvId, originalFilename: "Amine_Bennani.pdf", mimeType: "application/pdf", sizeBytes: 2048 }, canWithdraw: true,
};
const recruiterApplication: RecruiterApplication = {
  ...card, candidate: { id: candidateId, displayName: "Amine Bennani" }, coverLetter: "I enjoy building reliable services.", cv: candidateApplication.cv,
  candidateProfile: { id: candidateId, displayName: "Amine Bennani", city: "Casablanca", country: "Morocco", professional: { headline: "Backend developer", summary: "Java and Spring Boot developer.", totalExperienceYears: 2, educationLevel: "BACHELOR", skills: [], experiences: [], education: [], certifications: [], languages: [] } },
  allowedStatusTransitions: ["SHORTLISTED", "REJECTED"], canScheduleInterview: false,
};
const history = page([{ id: "00000000-0000-0000-0000-000000000105", fromStatus: "SUBMITTED", toStatus: "UNDER_REVIEW", actor: { displayName: "Sara El Mansouri", role: "RECRUITER" }, note: "Candidate-safe update", changedAt: "2026-09-21T10:00:00Z" }]);

function open(path: string, role: "candidate" | "recruiter" | "company-admin" = "candidate") {
  return render(<MemoryRouter initialEntries={[path]}><App initialSession={sessionFor(role)} /></MemoryRouter>);
}

beforeEach(() => vi.stubGlobal("fetch", vi.fn()));
afterEach(() => vi.unstubAllGlobals());

describe("application API integration", () => {
  it("submits the selected CV, routes to detail, and keeps candidate views note-free", async () => {
    const calls: { url: string; method: string; body?: string }[] = [];
    vi.mocked(fetch).mockImplementation((input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      const method = init?.method ?? "GET";
      calls.push({ url: `${url.pathname}${url.search}`, method, body: init?.body?.toString() });
      if (url.pathname === "/api/v1/jobs/candidate-job") return json({ id: "candidate-job", title: "Python Data Analyst", company: { id: companyId, name: "Nova Digital", logoUrl: null }, city: null, country: null, workMode: "REMOTE", contractType: "FULL_TIME", minimumExperienceYears: null, status: "PUBLISHED", applicationDeadline: "2026-12-01T00:00:00Z", publishedAt: "2026-09-01T00:00:00Z", eligibility: { canApply: true, reasonCode: null }, description: null, educationLevel: null, skills: [], languages: [], currentApplication: null });
      if (url.pathname === "/api/v1/cvs") return json(page([{ id: cvId, version: 0, originalFilename: "Amine_Bennani.pdf", mimeType: "application/pdf", sizeBytes: 2048, uploadedAt: "2026-09-01T00:00:00Z", primary: true, deletionState: "ACTIVE", latestAnalysis: null, lastCompletedAnalysisId: null, capabilities: { canDownload: true, canSetPrimary: false, canReanalyze: true, canDelete: true, deleteBlockedReason: null } }]));
      if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
      const submitted = { ...candidateApplication, job: { ...candidateApplication.job, id: "candidate-job", title: "Python Data Analyst", company: { id: companyId, name: "Nova Digital" } }, currentStatus: "SUBMITTED", version: 0 };
      if (url.pathname === "/api/v1/jobs/candidate-job/applications" && method === "POST") return json(submitted, 201);
      if (url.pathname === `/api/v1/applications/${applicationId}`) return json(submitted);
      if (url.pathname === `/api/v1/applications/${applicationId}/history`) return json(page([{ ...history.items[0], fromStatus: null, toStatus: "SUBMITTED", actor: { displayName: "Amine Bennani", role: "CANDIDATE" } }]));
      throw new Error(`Unhandled ${method} ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open("/candidate/jobs/candidate-job/apply");
    await user.type(await screen.findByLabelText("Cover letter (optional)"), "A focused application.");
    await user.click(screen.getByRole("button", { name: "Submit application" }));
    expect(await screen.findByRole("heading", { name: "Python Data Analyst" })).toBeVisible();
    const submission = calls.find((call) => call.url === "/api/v1/jobs/candidate-job/applications" && call.method === "POST");
    expect(JSON.parse(submission!.body!)).toEqual({ cvId, coverLetter: "A focused application." });
    expect(screen.getByText("Amine_Bennani.pdf")).toBeVisible();
    expect(screen.queryByRole("heading", { name: "Private recruiter notes" })).not.toBeInTheDocument();
    expect(calls.some((call) => call.url.includes("/notes"))).toBe(false);
  });

  it("shows duplicate-application feedback without blindly retrying submission", async () => {
    let submissions = 0;
    vi.mocked(fetch).mockImplementation((input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname === "/api/v1/jobs/candidate-job") return json({ id: "candidate-job", title: "Python Data Analyst", company: { id: companyId, name: "Nova Digital" }, eligibility: { canApply: true, reasonCode: null } });
      if (url.pathname === "/api/v1/cvs") return json(page([{ id: cvId, originalFilename: "Amine_Bennani.pdf", primary: true }]));
      if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
      if (url.pathname.endsWith("/applications") && init?.method === "POST") {
        submissions += 1;
        return json({ status: 409, code: "DUPLICATE_APPLICATION", detail: "Duplicate active application." }, 409);
      }
      throw new Error(`Unhandled ${init?.method ?? "GET"} ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open("/candidate/jobs/candidate-job/apply");
    await user.click(await screen.findByRole("button", { name: "Submit application" }));
    expect(await screen.findByText(/already have an active application/i)).toBeVisible();
    expect(submissions).toBe(1);
  });

  it("loads the candidate-owned application list from the server", async () => {
    vi.mocked(fetch).mockImplementation((input) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname === "/api/v1/candidates/me/applications") return json(page([card]));
      throw new Error(`Unhandled GET ${url.pathname}${url.search}`);
    });
    open("/candidate/applications");
    expect(await screen.findByRole("row", { name: /Backend Java Developer/ })).toBeVisible();
    expect(screen.getByText("Atlas Technologies")).toBeVisible();
    expect(screen.queryByText("Private recruiter notes")).not.toBeInTheDocument();
  });

  it("loads candidate history and withdraws using the current optimistic version", async () => {
    const bodies: unknown[] = [];
    let withdrawn = false;
    vi.mocked(fetch).mockImplementation((input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
      if (url.pathname === `/api/v1/applications/${applicationId}/withdraw`) { bodies.push(JSON.parse(String(init?.body))); withdrawn = true; return json({ ...candidateApplication, version: 3, currentStatus: "WITHDRAWN", canWithdraw: false }); }
      if (url.pathname === `/api/v1/applications/${applicationId}`) return json(withdrawn ? { ...candidateApplication, version: 3, currentStatus: "WITHDRAWN", canWithdraw: false } : candidateApplication);
      if (url.pathname === `/api/v1/applications/${applicationId}/history`) return json(withdrawn ? page([...history.items, { ...history.items[0], id: "withdraw-history", fromStatus: "UNDER_REVIEW", toStatus: "WITHDRAWN", actor: { displayName: "Amine Bennani", role: "CANDIDATE" } }]) : history);
      throw new Error(`Unhandled ${init?.method ?? "GET"} ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open(`/candidate/applications/${applicationId}`);
    expect(await screen.findByText("Candidate-safe update")).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Withdraw application" }));
    await user.click(within(screen.getByRole("dialog", { name: "Withdraw your application?" })).getByRole("button", { name: "Withdraw application" }));
    await waitFor(() => expect(bodies).toEqual([{ version: 2 }]));
    expect((await screen.findAllByText("Withdrawn")).length).toBeGreaterThan(0);
    expect(screen.queryByRole("button", { name: "Withdraw application" })).not.toBeInTheDocument();
  });

  it("uses URL-backed company pipeline filters and pagination", async () => {
    const listUrls: string[] = [];
    vi.mocked(fetch).mockImplementation((input) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname === `/api/v1/companies/${companyId}/jobs`) return json(page([{ id: jobId, title: "Backend Java Developer", company: { id: companyId, name: "Atlas Technologies", logoUrl: null }, status: "PUBLISHED", applicationDeadline: null, createdAt: "2026-09-01T00:00:00Z" }]));
      if (url.pathname === `/api/v1/companies/${companyId}/applications`) { listUrls.push(`${url.pathname}${url.search}`); return json(page([{ ...card, candidate: { id: candidateId, displayName: "Amine Bennani" } }], 4)); }
      throw new Error(`Unhandled GET ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open("/recruiter/applications", "recruiter");
    expect(await screen.findByText("Amine Bennani")).toBeVisible();
    await user.selectOptions(screen.getByLabelText("Status"), "UNDER_REVIEW");
    await waitFor(() => expect(listUrls.at(-1)).toContain("status=UNDER_REVIEW"));
    await user.selectOptions(screen.getByLabelText("Job"), jobId);
    await waitFor(() => expect(listUrls.at(-1)).toContain(`jobId=${jobId}`));
    await user.click(screen.getByRole("button", { name: "Next" }));
    await waitFor(() => expect(listUrls.at(-1)).toContain("page=1"));
  });

  it("updates recruiter status and creates and edits private notes", async () => {
    let current = recruiterApplication;
    let privateNote = { id: "00000000-0000-0000-0000-000000000106", version: 0, author: { id: "author", displayName: "Sara El Mansouri" }, content: "Initial private note", createdAt: "2026-09-21T11:00:00Z", updatedAt: "2026-09-21T11:00:00Z", canEdit: true };
    const mutations: { path: string; body: unknown }[] = [];
    vi.mocked(fetch).mockImplementation((input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      const method = init?.method ?? "GET";
      if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
      if (url.pathname === `/api/v1/applications/${applicationId}`) return json(current);
      if (url.pathname === `/api/v1/applications/${applicationId}/history`) return json(history);
      if (url.pathname === `/api/v1/applications/${applicationId}/notes` && method === "GET") return json(page([privateNote]));
      if (url.pathname === `/api/v1/applications/${applicationId}/status`) { const body = JSON.parse(String(init?.body)); mutations.push({ path: url.pathname, body }); current = { ...current, version: 3, currentStatus: body.status, allowedStatusTransitions: [] }; return json(current); }
      if (url.pathname === `/api/v1/applications/${applicationId}/notes` && method === "POST") { const body = JSON.parse(String(init?.body)); mutations.push({ path: url.pathname, body }); return json({ ...privateNote, id: "new-note", content: body.content }, 201); }
      if (url.pathname.endsWith(`/notes/${privateNote.id}`) && method === "PUT") { const body = JSON.parse(String(init?.body)); mutations.push({ path: url.pathname, body }); privateNote = { ...privateNote, version: 1, content: body.content }; return json(privateNote); }
      throw new Error(`Unhandled ${method} ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open(`/recruiter/applications/${applicationId}`, "recruiter");
    expect(await screen.findByText("Initial private note")).toBeVisible();
    await user.type(screen.getByRole("textbox"), "Follow up next week");
    await user.click(screen.getByRole("button", { name: "Save note" }));
    await waitFor(() => expect(mutations).toContainEqual({ path: `/api/v1/applications/${applicationId}/notes`, body: { content: "Follow up next week" } }));
    await user.click(screen.getByRole("button", { name: "Edit note" }));
    const editor = screen.getAllByRole("textbox").at(-1)!;
    await user.clear(editor);
    await user.type(editor, "Updated private note");
    await user.click(screen.getByRole("button", { name: "Save changes" }));
    await waitFor(() => expect(mutations).toContainEqual({ path: `/api/v1/applications/${applicationId}/notes/${privateNote.id}`, body: { content: "Updated private note", version: 0 } }));
    await user.selectOptions(screen.getByLabelText("Preview status"), "SHORTLISTED");
    await user.click(screen.getByRole("button", { name: "Update status" }));
    await user.click(within(screen.getByRole("dialog", { name: "Update application status?" })).getByRole("button", { name: "Confirm status" }));
    await waitFor(() => expect(mutations).toContainEqual({ path: `/api/v1/applications/${applicationId}/status`, body: { status: "SHORTLISTED", note: null, version: 2 } }));
  });
});
