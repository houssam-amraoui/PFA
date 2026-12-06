import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/app/App";
import type { InterviewView } from "../src/features/interviews/interview-api";
import { sessionFor } from "./auth-fixtures";

const interviewId = "00000000-0000-0000-0000-000000000201";
const applicationId = "00000000-0000-0000-0000-000000000202";
const jobId = "00000000-0000-0000-0000-000000000203";
const companyId = "00000000-0000-0000-0000-000000000020";
const candidateId = "00000000-0000-0000-0000-000000000204";

function json(body: unknown, status = 200) {
  return Promise.resolve(new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  }));
}

function page<T>(items: T[], totalElements = items.length) {
  return { items, page: 0, size: 3, totalElements, totalPages: totalElements ? Math.ceil(totalElements / 3) : 0 };
}

const interview: InterviewView = {
  id: interviewId,
  version: 4,
  applicationId,
  scheduledAt: "2099-10-02T09:00:00Z",
  timeZone: "Africa/Casablanca",
  mode: "VIDEO",
  locationOrUrl: "https://meet.example.com/backend-interview",
  instructions: "Bring a recent project to discuss.",
  job: { id: jobId, title: "Backend Java Developer" },
  company: { id: companyId, name: "Atlas Technologies" },
  candidate: { id: candidateId, displayName: "Amine Bennani" },
  candidateResponse: "PENDING",
  createdAt: "2026-09-20T10:00:00Z",
  updatedAt: "2026-09-20T10:00:00Z",
  canRespond: true,
  canEdit: true,
};

const application = {
  id: applicationId,
  version: 7,
  job: { id: jobId, title: "Backend Java Developer", company: { id: companyId, name: "Atlas Technologies" } },
  currentStatus: "SHORTLISTED",
  submittedAt: "2026-09-18T10:00:00Z",
  updatedAt: "2026-09-20T10:00:00Z",
  candidate: { id: candidateId, displayName: "Amine Bennani" },
  coverLetter: null,
  cv: { id: "cv-1", originalFilename: "resume.pdf", mimeType: "application/pdf", sizeBytes: 2048 },
  candidateProfile: {
    id: candidateId,
    displayName: "Amine Bennani",
    city: "Casablanca",
    country: "MA",
    professional: {
      headline: "Backend developer",
      summary: null,
      totalExperienceYears: 3,
      educationLevel: "BACHELOR",
      skills: [], experiences: [], education: [], certifications: [], languages: [],
    },
  },
  allowedStatusTransitions: ["INTERVIEW", "REJECTED"],
  canScheduleInterview: true,
};

function open(path: string, role: "candidate" | "recruiter" = "candidate") {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={sessionFor(role)} />
    </MemoryRouter>,
  );
}

beforeEach(() => vi.stubGlobal("fetch", vi.fn()));
afterEach(() => vi.unstubAllGlobals());

describe("interview API integration", () => {
  it("schedules with the application version and opens the created interview", async () => {
    let requestBody: Record<string, unknown> | undefined;
    vi.mocked(fetch).mockImplementation((input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      const method = init?.method ?? "GET";
      if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
      if (url.pathname === `/api/v1/applications/${applicationId}`) return json(application);
      if (url.pathname === `/api/v1/applications/${applicationId}/interviews` && method === "POST") {
        requestBody = JSON.parse(String(init?.body));
        return json({ ...interview, mode: "PHONE", locationOrUrl: "+212 522 00 00 00, access code 82" }, 201);
      }
      throw new Error(`Unhandled ${method} ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open(`/recruiter/applications/${applicationId}/schedule`, "recruiter");
    await user.selectOptions(await screen.findByLabelText("Interview mode *"), "Phone");
    const location = screen.getByLabelText("Meeting link, address, or phone *");
    await user.clear(location);
    await user.type(location, "+212 522 00 00 00, access code 82");
    await user.click(screen.getByRole("button", { name: "Schedule interview" }));
    expect(await screen.findByRole("heading", { name: "A conversation about what’s next" })).toBeVisible();
    expect(screen.getByText(/Phone · \+212 522 00 00 00/)).toBeVisible();
    expect(requestBody).toMatchObject({
      applicationVersion: 7,
      timeZone: "Africa/Casablanca",
      mode: "PHONE",
      locationOrUrl: "+212 522 00 00 00, access code 82",
    });
    expect(String(requestBody?.scheduledAt)).toMatch(/T10:00:00[+-]\d{2}:\d{2}$/);
  });

  it("loads the company list with URL-backed filters and saves permitted edits", async () => {
    const listUrls: string[] = [];
    let current = interview;
    let updateBody: Record<string, unknown> | undefined;
    vi.mocked(fetch).mockImplementation((input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      const method = init?.method ?? "GET";
      if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
      if (url.pathname === `/api/v1/companies/${companyId}/jobs`) return json(page([{ id: jobId, title: "Backend Java Developer" }]));
      if (url.pathname === "/api/v1/interviews" && method === "GET") {
        listUrls.push(`${url.pathname}${url.search}`);
        return json(page([current], 4));
      }
      if (url.pathname === `/api/v1/interviews/${interviewId}` && method === "GET") return json(current);
      if (url.pathname === `/api/v1/interviews/${interviewId}` && method === "PUT") {
        updateBody = JSON.parse(String(init?.body));
        current = { ...current, ...updateBody, version: 5, candidateResponse: "PENDING" } as InterviewView;
        return json(current);
      }
      throw new Error(`Unhandled ${method} ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open("/recruiter/interviews", "recruiter");
    expect(await screen.findByRole("link", { name: "Backend Java Developer" })).toBeVisible();
    await user.selectOptions(screen.getByLabelText("Response"), "Accepted");
    await waitFor(() => expect(listUrls.at(-1)).toContain("response=ACCEPTED"));
    await user.selectOptions(screen.getByLabelText("Job"), jobId);
    await waitFor(() => expect(listUrls.at(-1)).toContain(`jobId=${jobId}`));
    await user.click(screen.getByRole("link", { name: "Backend Java Developer" }));
    await user.click(await screen.findByRole("link", { name: "Edit interview" }));
    const instructions = await screen.findByLabelText("Instructions (optional)");
    await user.clear(instructions);
    await user.type(instructions, "Updated preparation details.");
    await user.click(screen.getByRole("button", { name: "Save interview" }));
    await waitFor(() => expect(updateBody).toMatchObject({ version: 4, instructions: "Updated preparation details." }));
    expect(await screen.findByText("Updated preparation details.")).toBeVisible();
  });

  it("loads only the candidate invitation projection and related detail", async () => {
    vi.mocked(fetch).mockImplementation((input) => {
      const url = new URL(String(input), "https://test.invalid");
      if (url.pathname === "/api/v1/interviews") return json(page([interview]));
      if (url.pathname === `/api/v1/interviews/${interviewId}`) return json(interview);
      throw new Error(`Unhandled GET ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open("/candidate/interviews?date=All%20dates");
    expect(await screen.findByText(/Atlas Technologies/)).toBeVisible();
    const invitationLink = screen.getByRole("link", { name: "Backend Java Developer" });
    expect(invitationLink.closest(".card")).not.toHaveTextContent("Amine Bennani");
    await user.click(invitationLink);
    expect(await screen.findByText("Bring a recent project to discuss.")).toBeVisible();
    expect(screen.getByRole("button", { name: "Accept invitation" })).toBeVisible();
    expect(screen.getByRole("link", { name: "View application" })).toHaveAttribute("href", `/candidate/applications/${applicationId}`);
  });

  it("confirms and records a candidate response with the current version", async () => {
    let responseBody: Record<string, unknown> | undefined;
    let current = interview;
    vi.mocked(fetch).mockImplementation((input, init) => {
      const url = new URL(String(input), "https://test.invalid");
      const method = init?.method ?? "GET";
      if (url.pathname === "/api/v1/auth/csrf") return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
      if (url.pathname === `/api/v1/interviews/${interviewId}/response` && method === "PATCH") {
        responseBody = JSON.parse(String(init?.body));
        current = { ...current, version: 5, candidateResponse: "DECLINED", canRespond: false };
        return json(current);
      }
      if (url.pathname === `/api/v1/interviews/${interviewId}`) return json(current);
      throw new Error(`Unhandled ${method} ${url.pathname}${url.search}`);
    });
    const user = userEvent.setup();
    open(`/candidate/interviews/${interviewId}`);
    await user.click(await screen.findByRole("button", { name: "Decline invitation" }));
    const dialog = screen.getByRole("dialog", { name: "Decline this invitation?" });
    expect(dialog).toHaveTextContent("Declining does not withdraw your application");
    await user.click(within(dialog).getByRole("button", { name: "Decline invitation" }));
    await waitFor(() => expect(responseBody).toEqual({ response: "DECLINED", version: 4 }));
    expect(await screen.findByText("Declined", { selector: ".badge" })).toBeVisible();
    expect(screen.getByText(/response is recorded as declined/)).toBeVisible();
  });
});
