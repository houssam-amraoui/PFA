import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import type { CandidateProfile } from "../src/candidate-api";
import type { AnalysisReview, AnalysisStatus, CorrectionRequest, CvView, ProfessionalInput } from "../src/cv-api";
import { authConfig, sessionFor } from "./auth-fixtures";

const professional: ProfessionalInput = {
  headline: "Backend Developer", summary: "Builds reliable Java services.", totalExperienceYears: 2,
  educationLevel: "BACHELOR",
  skills: [{ name: "Java", proficiencyLevel: "ADVANCED", yearsOfExperience: 2 }],
  experiences: [{ jobTitle: "Backend Developer", companyName: "Inovia", startDate: "2024-01", endDate: null, current: true, description: "Built APIs." }],
  education: [{ degree: "BSc Software Engineering", fieldOfStudy: "Software Engineering", institution: "Université Hassan II", level: "BACHELOR", startDate: "2020-09", endDate: "2024-06" }],
  certifications: [], languages: [{ name: "Arabic", level: "NATIVE" }],
};
const profileFixture: CandidateProfile = {
  id: "profile-1", userId: "user-1", email: "amine@example.com", firstName: "Amine", lastName: "Bennani",
  city: "Casablanca", country: "MA", phone: null, headline: null, summary: null,
  totalExperienceYears: null, educationLevel: null, skills: [], experiences: [], education: [], certifications: [], languages: [],
  preferredJobTitles: ["Backend Developer"], preferredLocations: [{ city: "Casablanca", country: "MA" }],
  preferredWorkModes: ["HYBRID"], preferredContractTypes: ["FULL_TIME"], profileVisibility: "PRIVATE",
  version: 4, primaryCvId: "1", sourceAnalysisId: null,
  readiness: { embedding: "NOT_READY", matching: "NOT_READY", reasonCode: null, updatedAt: null },
  updatedAt: "2026-09-20T10:00:00Z",
};
const cvFixture: CvView = {
  id: "1", version: 2, originalFilename: "Amine_Bennani_CV.pdf", mimeType: "application/pdf", sizeBytes: 253_952,
  uploadedAt: "2026-09-20T10:00:00Z", primary: true, deletionState: "ACTIVE",
  latestAnalysis: { id: "analysis-1", attempt: 1, status: "COMPLETED", createdAt: "2026-09-20T10:01:00Z", startedAt: null, completedAt: "2026-09-20T10:02:00Z" },
  lastCompletedAnalysisId: "analysis-1",
  capabilities: { canDownload: true, canSetPrimary: false, canReanalyze: true, canDelete: true, deleteBlockedReason: null },
};

let statuses: AnalysisStatus[];
let analysisReads: number;
let currentProfile: CandidateProfile;
let duplicateReanalysis: boolean;
let correction: CorrectionRequest | null;

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

function review(status: AnalysisStatus, id = "analysis-1"): AnalysisReview {
  return {
    latest: {
      id, attempt: id === "analysis-1" ? 1 : 2, status, createdAt: "2026-09-20T10:01:00Z",
      startedAt: status === "PENDING" ? null : "2026-09-20T10:01:10Z",
      completedAt: ["COMPLETED", "FAILED"].includes(status) ? "2026-09-20T10:02:00Z" : null,
      cvId: "1", result: status === "COMPLETED" ? professional : null,
      failure: status === "FAILED" ? { code: "PROVIDER_UNAVAILABLE", message: "The AI provider cannot be reached right now.", retryable: true } : null,
      importedProfileVersion: null,
      readiness: { embedding: "NOT_READY", matching: "NOT_READY", reasonCode: "ANALYSIS_NOT_ADOPTED", updatedAt: null },
    },
    lastCompleted: null, profileVersion: currentProfile.version, sourceAnalysisId: currentProfile.sourceAnalysisId,
  };
}

function openAnalysis() {
  return render(<MemoryRouter initialEntries={["/candidate/cvs/1/analysis"]}><App initialSession={sessionFor("candidate")} /></MemoryRouter>);
}

beforeEach(() => {
  statuses = ["COMPLETED"];
  analysisReads = 0;
  currentProfile = structuredClone(profileFixture);
  duplicateReanalysis = false;
  correction = null;
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    const method = (init?.method ?? "GET").toUpperCase();
    if (url.endsWith("/auth/config")) return json(authConfig);
    if (url.endsWith("/auth/csrf")) return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
    if (url.endsWith("/candidates/me") && method === "GET") return json(currentProfile);
    if (/\/cvs\/1\/analysis(?:\?analysisId=.*)?$/.test(url) && method === "GET") {
      const status = statuses[Math.min(analysisReads, statuses.length - 1)];
      analysisReads += 1;
      const selected = new URL(url, "http://localhost").searchParams.get("analysisId");
      return json(review(status, selected ?? "analysis-1"));
    }
    if (url.endsWith("/cvs/1/reanalyze") && method === "POST") {
      expect(JSON.parse(String(init?.body))).toEqual({ version: 2 });
      if (duplicateReanalysis) return json({ status: 409, code: "ANALYSIS_IN_PROGRESS", detail: "Already processing." }, 409);
      statuses = ["PENDING"];
      return json({ id: "analysis-2", attempt: 2, status: "PENDING", createdAt: "2026-09-20T11:00:00Z", startedAt: null, completedAt: null }, 202);
    }
    if (url.endsWith("/cvs/1/analysis") && method === "PUT") {
      correction = JSON.parse(String(init?.body)) as CorrectionRequest;
      currentProfile = {
        ...currentProfile, version: currentProfile.version + 1, headline: correction.professional.headline,
        summary: correction.professional.summary, sourceAnalysisId: correction.analysisId,
        skills: correction.professional.skills.map((item, index) => ({ ...item, id: `skill-${index}`, source: "AI_REVIEWED" })),
        experiences: correction.professional.experiences.map((item, index) => ({ ...item, id: `experience-${index}` })),
        education: correction.professional.education.map((item, index) => ({ ...item, id: `education-${index}` })),
        certifications: correction.professional.certifications.map((item, index) => ({ ...item, id: `certification-${index}` })),
        languages: correction.professional.languages.map((item, index) => ({ ...item, id: `language-${index}` })),
      };
      return json(currentProfile);
    }
    if (url.endsWith("/cvs/1") && method === "GET") return json(cvFixture);
    throw new Error(`Unexpected request: ${method} ${url}`);
  }));
});

describe("AI analysis integration", () => {
  it("polls pending and processing states, then stops on completion", async () => {
    statuses = ["PENDING", "PROCESSING", "COMPLETED"];
    openAnalysis();
    expect(await screen.findByRole("heading", { name: "Waiting to begin" })).toBeVisible();
    expect(screen.getAllByRole("link", { name: "Explore jobs" }).at(-1)).toHaveAttribute("href", "/candidate/jobs");
    expect(await screen.findByRole("heading", { name: "Reviewing your CV" }, { timeout: 4_000 })).toBeVisible();
    expect(await screen.findByRole("heading", { name: "Review your CV analysis" }, { timeout: 7_000 })).toBeVisible();
    expect(await screen.findByLabelText("Professional headline")).toHaveValue("Backend Developer");
    expect(analysisReads).toBe(3);
  }, 12_000);

  it("submits only reviewed professional data and refreshes the canonical profile", async () => {
    const user = userEvent.setup();
    openAnalysis();
    expect(await screen.findByLabelText("Professional headline")).toHaveValue("Backend Developer");
    expect(screen.queryByLabelText("First name *")).not.toBeInTheDocument();
    await user.clear(screen.getByLabelText("Professional headline"));
    await user.type(screen.getByLabelText("Professional headline"), "Platform Engineer");
    await user.click(screen.getByRole("button", { name: "Save reviewed details" }));
    expect(await screen.findByRole("heading", { name: "Amine Bennani" })).toBeVisible();
    expect(screen.getByText("Platform Engineer")).toBeVisible();
    expect(correction).toMatchObject({ analysisId: "analysis-1", profileVersion: 4, professional: { headline: "Platform Engineer", skills: [{ name: "Java" }] } });
    expect(screen.getByText("Reviewed professional details saved to your profile.")).toBeVisible();
  });

  it("shows provider failure and starts a retry without blocking navigation", async () => {
    const user = userEvent.setup();
    statuses = ["FAILED"];
    openAnalysis();
    expect(await screen.findByRole("alert")).toHaveTextContent("AI provider cannot be reached");
    expect(screen.getByRole("link", { name: "Back to CV details" })).toHaveAttribute("href", "/candidate/cvs/1");
    await user.click(screen.getByRole("button", { name: "Retry analysis" }));
    expect(await screen.findByRole("heading", { name: "Waiting to begin" })).toBeVisible();
  });

  it("reports duplicate manual reanalysis and refreshes current status", async () => {
    const user = userEvent.setup();
    duplicateReanalysis = true;
    openAnalysis();
    await screen.findByLabelText("Professional headline");
    await user.click(screen.getByRole("button", { name: "Run analysis again" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("already has an analysis in progress");
    await waitFor(() => expect(analysisReads).toBeGreaterThan(1));
  });
});
