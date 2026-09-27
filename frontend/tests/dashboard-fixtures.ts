import type { ApplicationStatus } from "../src/application-api";
import type { CandidateDashboard, CompanyDashboard } from "../src/dashboard-api";
import type { MatchScore } from "../src/matching-api";

export const companyId = "00000000-0000-0000-0000-000000000020";
export const jobId = "00000000-0000-0000-0000-000000000030";
export const applicationId = "00000000-0000-0000-0000-000000000040";
export const interviewId = "00000000-0000-0000-0000-000000000050";
export const cvId = "00000000-0000-0000-0000-000000000060";

const applicationCounts: Record<ApplicationStatus, number> = {
  SUBMITTED: 1,
  UNDER_REVIEW: 1,
  SHORTLISTED: 0,
  INTERVIEW: 1,
  ACCEPTED: 0,
  REJECTED: 0,
  WITHDRAWN: 0,
};

const component = (score: number, effectiveWeight: number) => ({
  applicable: true,
  score,
  effectiveWeight,
  evidence: "Stored dashboard match evidence.",
});

const matchScore: MatchScore = {
  id: "match-1",
  totalScore: 91,
  components: {
    skills: component(95, 0.45),
    experience: component(100, 0.2),
    education: component(100, 0.1),
    locationAndWorkMode: component(100, 0.1),
    language: component(80, 0.05),
    semantic: component(70, 0.1),
  },
  matchedSkills: [{ id: "skill-java", name: "Java" }],
  missingRequiredSkills: [],
  missingOptionalSkills: [{ id: "skill-docker", name: "Docker" }],
  explanation: "Stored components produce this score.",
  calculatedAt: "2026-09-25T10:00:00Z",
  stale: false,
  sourceCvId: cvId,
  sourceAnalysisId: "analysis-1",
  profileRevision: 2,
  jobRevision: 3,
  scoringVersion: "v1",
};

const readiness = {
  embedding: "READY" as const,
  matching: "READY" as const,
  reasonCode: null,
  updatedAt: "2026-09-25T10:00:00Z",
};

const jobCard = {
  id: jobId,
  title: "Backend Java Developer",
  company: { id: companyId, name: "Atlas Technologies", logoUrl: null },
  city: "Casablanca",
  country: "MA",
  workMode: "HYBRID" as const,
  contractType: "FULL_TIME" as const,
  minimumExperienceYears: 2,
  status: "PUBLISHED" as const,
  applicationDeadline: "2099-10-30T23:59:59Z",
  publishedAt: "2026-09-20T10:00:00Z",
  eligibility: { canApply: true, reasonCode: null },
  favorite: false,
};

const interview = {
  id: interviewId,
  version: 1,
  applicationId,
  scheduledAt: "2099-10-02T09:00:00Z",
  timeZone: "Africa/Casablanca",
  mode: "VIDEO" as const,
  locationOrUrl: "https://meet.example.com/interview",
  instructions: null,
  job: { id: jobId, title: "Backend Java Developer" },
  company: { id: companyId, name: "Atlas Technologies" },
  candidate: { id: "candidate-1", displayName: "Amine Bennani" },
  candidateResponse: "PENDING" as const,
  createdAt: "2026-09-25T10:00:00Z",
  updatedAt: "2026-09-25T10:00:00Z",
  canRespond: true,
  canEdit: true,
};

const application = {
  id: applicationId,
  version: 2,
  job: {
    id: jobId,
    title: "Backend Java Developer",
    company: { id: companyId, name: "Atlas Technologies" },
  },
  currentStatus: "INTERVIEW" as const,
  submittedAt: "2026-09-22T10:00:00Z",
  updatedAt: "2026-09-25T10:00:00Z",
};

export const candidateDashboardFixture: CandidateDashboard = {
  asOf: "2026-09-26T10:00:00Z",
  profile: { version: 2, missingSections: ["PREFERENCES"] },
  cvs: {
    total: 2,
    primaryCvId: cvId,
    pending: 0,
    processing: 0,
    completed: 2,
    failed: 0,
    latest: {
      id: cvId,
      version: 1,
      originalFilename: "resume.pdf",
      mimeType: "application/pdf",
      sizeBytes: 4096,
      uploadedAt: "2026-09-24T10:00:00Z",
      primary: true,
      deletionState: "ACTIVE",
      latestAnalysis: {
        id: "analysis-1",
        attempt: 1,
        status: "COMPLETED",
        createdAt: "2026-09-24T10:00:00Z",
        startedAt: "2026-09-24T10:00:01Z",
        completedAt: "2026-09-24T10:00:02Z",
      },
      lastCompletedAnalysisId: "analysis-1",
      capabilities: {
        canDownload: true,
        canSetPrimary: false,
        canReanalyze: true,
        canDelete: true,
        deleteBlockedReason: null,
      },
    },
  },
  recommendations: {
    readiness,
    scoredCount: 3,
    top: [{
      id: matchScore.id,
      job: jobCard,
      match: { state: "READY", reasonCode: null, score: matchScore },
    }],
  },
  applications: {
    total: 3,
    byStatus: applicationCounts,
    recent: [application],
  },
  interviews: { upcomingCount: 1, upcoming: [interview] },
  unreadNotificationCount: 2,
};

const managedJob = {
  ...jobCard,
  description: "Build reliable services.",
  educationLevel: "BACHELOR" as const,
  skills: [{ id: "skill-java", name: "Java", required: true, weight: 1 }],
  languages: [],
  currentApplication: null,
  version: 3,
  createdAt: "2026-09-18T10:00:00Z",
  updatedAt: "2026-09-25T10:00:00Z",
  createdByUserId: "recruiter-1",
  readiness,
  applicationCount: 3,
  allowedActions: ["EDIT", "CLOSE", "ARCHIVE", "VIEW_MATCHES"] as const,
};

export const companyDashboardFixture: CompanyDashboard = {
  asOf: "2026-09-26T10:00:00Z",
  company: { id: companyId, name: "Atlas Technologies", verificationStatus: "VERIFIED" },
  jobs: {
    total: 2,
    byStatus: { DRAFT: 1, PUBLISHED: 1, CLOSED: 0, ARCHIVED: 0 },
    recent: [{ ...managedJob, allowedActions: [...managedJob.allowedActions] }],
  },
  applications: {
    total: 3,
    newCount: 1,
    byStatus: applicationCounts,
    recent: [{ ...application, candidate: { id: "candidate-1", displayName: "Amine Bennani" } }],
  },
  interviews: { upcomingCount: 1, upcoming: [interview] },
  unreadNotificationCount: 2,
};
