import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import { MatchScoreSummary } from "../src/jobs";
import type { Role } from "../src/data";
import type { JobDetailDto } from "../src/job-api";
import type { CandidateMatchDetail, MatchScore, Ranking, Recommendation } from "../src/matching-api";
import { authConfig, sessionFor } from "./auth-fixtures";

const jobId = "00000000-0000-0000-0000-000000000030";
const candidateId = "00000000-0000-0000-0000-000000000040";
const applicationId = "00000000-0000-0000-0000-000000000050";
const cvId = "00000000-0000-0000-0000-000000000060";
const job: JobDetailDto = {
  id: jobId, title: "Backend Java Developer",
  company: { id: "company-1", name: "Atlas Technologies", logoUrl: null },
  city: "Casablanca", country: "MA", workMode: "HYBRID", contractType: "FULL_TIME",
  minimumExperienceYears: 2, status: "PUBLISHED", applicationDeadline: "2026-10-30T23:59:59Z",
  publishedAt: "2026-09-20T10:00:00Z", eligibility: { canApply: true, reasonCode: null }, favorite: false,
  description: "Build dependable services.", educationLevel: "BACHELOR",
  skills: [{ id: "skill-java", name: "Java", required: true, weight: 1 }], languages: [], currentApplication: null,
};
const component = (value: number, weight: number, evidence: string) => ({ applicable: true, score: value, effectiveWeight: weight, evidence });
const score: MatchScore = {
  id: "match-1", totalScore: 86,
  components: {
    skills: component(80, 45, "Four of five required skills match."), experience: component(100, 20, "Minimum experience is met."),
    education: component(100, 10, "Education requirement is met."), locationAndWorkMode: component(100, 10, "Location preference matches."),
    language: component(60, 5, "One language requirement is partial."), semantic: component(70, 10, "Profile and role are semantically related."),
  },
  matchedSkills: [{ id: "skill-java", name: "Java" }, { id: "skill-spring", name: "Spring Boot" }],
  missingRequiredSkills: [{ id: "skill-kafka", name: "Kafka" }], missingOptionalSkills: [{ id: "skill-docker", name: "Docker" }],
  explanation: "The stored components explain this score.", calculatedAt: "2026-09-20T10:00:00Z", stale: true,
  sourceCvId: cvId, sourceAnalysisId: "analysis-1", profileRevision: 4, jobRevision: 2, scoringVersion: "v1",
};
const readiness = { embedding: "READY" as const, matching: "READY" as const, reasonCode: null, updatedAt: "2026-09-20T10:00:00Z" };
function ranking<T>(items: T[]): Ranking<T> {
  return { items, page: 0, size: 3, totalElements: items.length, totalPages: items.length ? 1 : 0, readiness, eligibleCount: items.length + 1, scoredCount: items.length, staleCount: 1, unscoredCount: 1, asOf: "2026-09-20T10:01:00Z" };
}
const recommendation: Recommendation = { id: score.id, job, match: { state: "PROCESSING", reasonCode: "RECALCULATING", score } };
const candidateCard = {
  id: score.id,
  candidate: { id: candidateId, displayName: "Salma El Idrissi", headline: "Java Developer", city: "Rabat", country: "MA", totalExperienceYears: 3, educationLevel: "MASTER" as const },
  match: { state: "READY" as const, reasonCode: null, score }, latestApplication: { id: applicationId, status: "UNDER_REVIEW" },
};
const candidateDetail: CandidateMatchDetail = {
  candidate: { id: candidateId, displayName: "Salma El Idrissi", city: "Rabat", country: "MA", professional: {
    headline: "Java Developer", summary: "Builds reliable services.", totalExperienceYears: 3, educationLevel: "MASTER",
    skills: [{ id: "skill-java", name: "Java", proficiencyLevel: "ADVANCED", yearsOfExperience: 3, source: "ANALYSIS" }],
    experiences: [{ id: "exp-1", jobTitle: "Java Developer", companyName: "Inovia", startDate: "2024-01", endDate: null, current: true, description: null }],
    education: [{ id: "edu-1", degree: "MSc Software Engineering", fieldOfStudy: null, institution: "Université Hassan II", level: "MASTER", startDate: null, endDate: null }],
    certifications: [], languages: [{ id: "language-1", name: "English", level: "FLUENT" }],
  } },
  match: { state: "READY", reasonCode: null, score }, latestApplication: { id: applicationId, status: "UNDER_REVIEW" },
  cvAccess: { canDownload: true, cvId, applicationId },
};

function json(body: unknown) { return new Response(JSON.stringify(body), { status: 200, headers: { "Content-Type": "application/json" } }); }
let requests: URL[];
function open(path: string, role: Role) { return render(<MemoryRouter initialEntries={[path]}><App initialSession={sessionFor(role)} /></MemoryRouter>); }

beforeEach(() => {
  requests = [];
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL) => {
    const url = new URL(String(input), "https://test.invalid");
    requests.push(url);
    if (url.pathname.endsWith("/auth/config")) return json(authConfig);
    if (url.pathname.endsWith(`/jobs/${jobId}/candidate-matches/${candidateId}`)) return json(candidateDetail);
    if (url.pathname.endsWith(`/jobs/${jobId}/candidate-matches`)) return json(ranking([candidateCard]));
    if (url.pathname.endsWith(`/candidates/me/matches/${jobId}`)) return json(recommendation.match);
    if (url.pathname.endsWith("/candidates/me/recommendations")) return json(ranking([recommendation]));
    if (url.pathname.endsWith(`/jobs/${jobId}`)) return json(job);
    if (url.pathname.endsWith(`/cvs/${cvId}/download`)) return new Response(new Blob(["document"]), { status: 200, headers: { "Content-Type": "application/pdf" } });
    throw new Error(`Unhandled GET ${url.pathname}${url.search}`);
  }));
});

describe("matching score prototype", () => {
  it("renders a reusable total, six components, and skill evidence", () => {
    render(<MemoryRouter><MatchScoreSummary score={86} components={[80, 100, 100, 100, 60, 70]} explanation="The stored components explain this score." matchedSkills={["Java", "Spring Boot"]} missingRequiredSkills={["Kafka"]} missingOptionalSkills={["Docker"]} /></MemoryRouter>);
    expect(screen.getByText("86%")).toBeVisible();
    expect(screen.getAllByRole("progressbar")).toHaveLength(6);
    expect(screen.getByText("Kafka")).toHaveClass("missing");
  });
});

describe("candidate matching integration", () => {
  it("loads stored rankings, pagination counts, and stale-data state", async () => {
    open("/candidate/recommended", "candidate");
    expect(await screen.findByRole("heading", { name: "Backend Java Developer" })).toBeVisible();
    expect(screen.getByText("Kafka")).toHaveClass("missing");
    expect(screen.getByText(/1 score updating/)).toBeVisible();
    expect(screen.getByText(/Score update in progress/)).toBeVisible();
  });
  it("loads match components and explanation on candidate job detail", async () => {
    open(`/candidate/jobs/${jobId}`, "candidate");
    expect(await screen.findByRole("heading", { name: "Why this matches" })).toBeVisible();
    expect(screen.getAllByRole("progressbar")).toHaveLength(6);
    expect(screen.getByText("Four of five required skills match.")).toBeVisible();
    expect(screen.getByText(/score is stale/i)).toBeVisible();
  });
});

describe("recruiter matching integration", () => {
  it("backs candidate filters with URL parameters and API query parameters", async () => {
    const user = userEvent.setup();
    open(`/recruiter/jobs/${jobId}/matches`, "recruiter");
    expect(await screen.findByRole("heading", { name: "Salma El Idrissi" })).toBeVisible();
    await user.selectOptions(screen.getByLabelText("Application status"), "Under review");
    await user.selectOptions(screen.getByLabelText("Minimum match"), "85");
    await waitFor(() => expect(requests.some((url) => url.pathname.endsWith("/candidate-matches") && url.searchParams.get("applicationStatus") === "UNDER_REVIEW" && url.searchParams.get("minScore") === "85")).toBe(true));
  });
  it("loads professional detail and downloads only the application-authorized CV", async () => {
    const user = userEvent.setup();
    open(`/recruiter/jobs/${jobId}/matches/${candidateId}`, "recruiter");
    expect(await screen.findByText("Builds reliable services.")).toBeVisible();
    expect(screen.getByText(/exact submitted CV/i)).toBeVisible();
    vi.spyOn(URL, "createObjectURL").mockReturnValue("blob:test");
    vi.spyOn(URL, "revokeObjectURL").mockImplementation(() => undefined);
    vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => undefined);
    await user.click(screen.getByRole("button", { name: "Download submitted CV" }));
    await waitFor(() => expect(requests.some((url) => url.pathname.endsWith(`/cvs/${cvId}/download`) && url.searchParams.get("applicationId") === applicationId)).toBe(true));
  });
});
