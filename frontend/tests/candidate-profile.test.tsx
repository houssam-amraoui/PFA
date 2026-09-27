import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import type {
  CandidateProfile,
  UpdateCandidateProfileRequest,
} from "../src/candidate-api";
import { authConfig, sessionFor } from "./auth-fixtures";

const profileFixture: CandidateProfile = {
  id: "candidate-profile-1",
  userId: "user-1",
  email: "amine.bennani@example.com",
  firstName: "Amine",
  lastName: "Bennani",
  phone: "+212 612 345 678",
  headline: "Backend Developer",
  city: "Casablanca",
  country: "MA",
  summary: "Backend developer building reliable Java applications.",
  totalExperienceYears: 2,
  educationLevel: "BACHELOR",
  skills: [
    {
      id: "skill-1",
      name: "Java",
      proficiencyLevel: "ADVANCED",
      yearsOfExperience: 2,
      source: "MANUAL",
    },
  ],
  experiences: [
    {
      id: "experience-1",
      jobTitle: "Backend Developer",
      companyName: "Inovia",
      startDate: "2024-01",
      endDate: null,
      current: true,
      description: "Built customer-facing APIs.",
    },
  ],
  education: [
    {
      id: "education-1",
      degree: "BSc in Software Engineering",
      fieldOfStudy: "Software Engineering",
      institution: "Université Hassan II",
      level: "BACHELOR",
      startDate: "2020-09",
      endDate: "2024-06",
    },
  ],
  certifications: [
    {
      id: "certification-1",
      name: "Oracle Java Foundations",
      issuer: "Oracle",
      issueDate: "2024-05-01",
      expirationDate: null,
      credentialUrl: null,
    },
  ],
  languages: [{ id: "language-1", name: "Arabic", level: "NATIVE" }],
  preferredJobTitles: ["Backend Developer"],
  preferredLocations: [{ city: "Casablanca", country: "MA" }],
  preferredWorkModes: ["HYBRID", "REMOTE"],
  preferredContractTypes: ["FULL_TIME"],
  profileVisibility: "DISCOVERABLE",
  primaryCvId: null,
  sourceAnalysisId: null,
  readiness: {
    embedding: "READY",
    matching: "READY",
    reasonCode: null,
    updatedAt: "2026-09-23T10:00:00Z",
  },
  version: 4,
  updatedAt: "2026-09-23T10:00:00Z",
};

let currentProfile: CandidateProfile;
let profileReads: number;
let submitted: UpdateCandidateProfileRequest[];
let putOverride:
  | ((request: UpdateCandidateProfileRequest) => Response | Promise<Response>)
  | undefined;

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function savedProfile(request: UpdateCandidateProfileRequest): CandidateProfile {
  return {
    ...currentProfile,
    ...request,
    version: request.version + 1,
    skills: request.skills.map((item, index) => ({
      ...item,
      id: `skill-${index + 1}`,
      source: "MANUAL" as const,
    })),
    experiences: request.experiences.map((item, index) => ({
      ...item,
      id: `experience-${index + 1}`,
    })),
    education: request.education.map((item, index) => ({
      ...item,
      id: `education-${index + 1}`,
    })),
    certifications: request.certifications.map((item, index) => ({
      ...item,
      id: `certification-${index + 1}`,
    })),
    languages: request.languages.map((item, index) => ({
      ...item,
      id: `language-${index + 1}`,
    })),
    updatedAt: "2026-09-24T10:00:00Z",
  };
}

function open(path = "/candidate/profile") {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={sessionFor("candidate")} />
    </MemoryRouter>,
  );
}

beforeEach(() => {
  currentProfile = structuredClone(profileFixture);
  profileReads = 0;
  submitted = [];
  putOverride = undefined;
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith("/auth/config")) return json(authConfig);
      if (url.endsWith("/auth/csrf"))
        return json({ token: "csrf-token", headerName: "X-CSRF-TOKEN" });
      if (url.endsWith("/candidates/me") && (init?.method ?? "GET") === "GET") {
        profileReads += 1;
        return json(currentProfile);
      }
      if (url.endsWith("/candidates/me") && init?.method === "PUT") {
        const request = JSON.parse(String(init.body)) as UpdateCandidateProfileRequest;
        submitted.push(request);
        if (putOverride) return putOverride(request);
        currentProfile = savedProfile(request);
        return json(currentProfile);
      }
      throw new Error(`Unexpected request: ${init?.method ?? "GET"} ${url}`);
    }),
  );
});

describe("candidate profile integration", () => {
  it("loads the candidate summary from the profile endpoint", async () => {
    open();

    expect(await screen.findByRole("heading", { name: "Amine Bennani" })).toBeVisible();
    expect(profileReads).toBe(1);
    expect(screen.getByRole("heading", { name: "Experience" })).toBeVisible();
    expect(screen.getByRole("heading", { name: "Education" })).toBeVisible();
    expect(screen.getByRole("heading", { name: "Certifications" })).toBeVisible();
    expect(screen.getByText("Java")).toBeVisible();
    expect(screen.getAllByText("Backend Developer", { selector: "p" })).toHaveLength(2);
    expect(screen.getByText("Hybrid, Remote")).toBeVisible();
  });

  it("populates all profile sections and manages repeatable entries", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");

    expect(await screen.findByDisplayValue("Amine")).toBeVisible();
    expect(screen.getByDisplayValue("Java")).toBeVisible();
    expect(screen.getByDisplayValue("Université Hassan II")).toBeVisible();
    expect(screen.getByDisplayValue("Oracle Java Foundations")).toBeVisible();
    expect(screen.getByDisplayValue("Arabic")).toBeVisible();
    expect(screen.getAllByDisplayValue("Backend Developer")).toHaveLength(3);

    await user.click(screen.getByRole("button", { name: "Add skill" }));
    expect(screen.getByRole("group", { name: "Skill 2" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add experience" }));
    expect(screen.getByRole("group", { name: "Experience 2" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add education" }));
    expect(screen.getByRole("group", { name: "Education 2" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add certification" }));
    expect(screen.getByRole("group", { name: "Certification 2" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add language" }));
    expect(screen.getByRole("group", { name: "Language 2" })).toBeVisible();
  });

  it("validates nested duplicates without submitting or losing input", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    await screen.findByDisplayValue("Amine");

    await user.click(screen.getByRole("button", { name: "Add skill" }));
    const skillNames = screen.getAllByLabelText("Skill name *");
    await user.type(skillNames[1], "java");
    await user.click(screen.getByRole("button", { name: "Save profile" }));

    expect(await screen.findByText("Each skill can be added only once.")).toBeVisible();
    expect(skillNames[1]).toHaveValue("java");
    expect(submitted).toHaveLength(0);
    expect(screen.getByText("Please correct the highlighted fields. Your changes are still here.")).toBeVisible();
  });

  it("maps nested server validation errors and preserves entered values", async () => {
    const user = userEvent.setup();
    putOverride = () =>
      json(
        {
          status: 400,
          code: "VALIDATION_ERROR",
          detail: "Profile validation failed.",
          fieldErrors: [
            { field: "headline", code: "INVALID", message: "Headline is invalid." },
            { field: "skills[0].name", code: "DUPLICATE", message: "Skill already exists." },
            { field: "education[0].institution", code: "INVALID", message: "Institution is invalid." },
            { field: "languages[0].name", code: "DUPLICATE", message: "Language already exists." },
          ],
        },
        400,
      );
    open("/candidate/profile/edit");
    await screen.findByDisplayValue("Amine");

    await user.clear(screen.getByLabelText("Professional headline"));
    await user.type(screen.getByLabelText("Professional headline"), "Platform Engineer");
    await user.click(screen.getByRole("button", { name: "Save profile" }));

    expect(await screen.findByText("Headline is invalid.")).toBeVisible();
    expect(screen.getByText("Skill already exists.")).toBeVisible();
    expect(screen.getByText("Institution is invalid.")).toBeVisible();
    expect(screen.getByText("Language already exists.")).toBeVisible();
    expect(screen.getByLabelText("Professional headline")).toHaveValue("Platform Engineer");
  });

  it("refreshes the version after a conflict while preserving edits", async () => {
    const user = userEvent.setup();
    putOverride = () => {
      currentProfile = { ...currentProfile, version: 5 };
      return json(
        { status: 409, code: "VERSION_CONFLICT", detail: "The profile changed elsewhere." },
        409,
      );
    };
    open("/candidate/profile/edit");
    await screen.findByDisplayValue("Amine");

    await user.clear(screen.getByLabelText("Professional headline"));
    await user.type(screen.getByLabelText("Professional headline"), "Platform Engineer");
    await user.click(screen.getByRole("button", { name: "Save profile" }));

    expect(await screen.findByText(/profile changed elsewhere/i)).toBeVisible();
    expect(profileReads).toBe(2);
    expect(screen.getByLabelText("Professional headline")).toHaveValue("Platform Engineer");
  });

  it("submits the complete contract and shows the updated summary", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    await screen.findByDisplayValue("Amine");

    await user.clear(screen.getByLabelText("First name *"));
    await user.type(screen.getByLabelText("First name *"), "Amina");
    await user.click(screen.getByRole("checkbox", { name: "Onsite" }));
    await user.click(screen.getByRole("checkbox", { name: "Internship" }));
    await user.click(screen.getByRole("button", { name: "Save profile" }));

    expect(await screen.findByRole("heading", { name: "Amina Bennani" })).toBeVisible();
    expect(submitted).toHaveLength(1);
    expect(submitted[0]).toMatchObject({
      firstName: "Amina",
      version: 4,
      totalExperienceYears: 2,
      skills: [{ name: "Java", yearsOfExperience: 2 }],
      preferredWorkModes: ["ONSITE", "REMOTE", "HYBRID"],
      preferredContractTypes: ["FULL_TIME", "INTERNSHIP"],
      profileVisibility: "DISCOVERABLE",
    });
    expect(screen.getByText("Profile updated.")).toBeVisible();
    expect(screen.getByText("Onsite, Remote, Hybrid")).toBeVisible();
    expect(screen.getByText("Full time, Internship")).toBeVisible();
  });

  it("warns before discarding dirty profile changes", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    await screen.findByDisplayValue("Amine");

    await user.type(screen.getByLabelText("Professional headline"), " updated");
    expect(screen.getByText("You have unsaved changes. Save before leaving to keep your updates.")).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Cancel" }));
    const dialog = screen.getByRole("dialog", { name: "Discard unsaved changes?" });
    await user.click(within(dialog).getByRole("button", { name: "Cancel" }));
    expect(screen.getByRole("heading", { name: "Make your profile yours" })).toBeVisible();
  });
});
