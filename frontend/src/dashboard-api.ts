import { apiRequest } from "./auth-api";
import type { ApplicationCard, ApplicationStatus, RecruiterApplicationCard } from "./application-api";
import type { Readiness } from "./candidate-api";
import type { VerificationStatus } from "./company-api";
import type { CvView } from "./cv-api";
import type { InterviewView } from "./interview-api";
import type { JobStatus, ManagedJobDto } from "./job-api";
import type { Recommendation } from "./matching-api";

export type ReadinessView = {
  embedding: Readiness;
  matching: Readiness;
  reasonCode: string | null;
  updatedAt: string | null;
};

export type CandidateDashboard = {
  asOf: string;
  profile: {
    version: number;
    missingSections: ("BASICS" | "PROFESSIONAL" | "PREFERENCES")[];
  };
  cvs: {
    total: number;
    primaryCvId: string | null;
    pending: number;
    processing: number;
    completed: number;
    failed: number;
    latest: CvView | null;
  };
  recommendations: {
    readiness: ReadinessView;
    scoredCount: number;
    top: Recommendation[];
  };
  applications: {
    total: number;
    byStatus: Record<ApplicationStatus, number>;
    recent: ApplicationCard[];
  };
  interviews: {
    upcomingCount: number;
    upcoming: InterviewView[];
  };
  unreadNotificationCount: number;
};

export type CompanyDashboard = {
  asOf: string;
  company: {
    id: string;
    name: string;
    verificationStatus: VerificationStatus;
  };
  jobs: {
    total: number;
    byStatus: Record<JobStatus, number>;
    recent: ManagedJobDto[];
  };
  applications: {
    total: number;
    newCount: number;
    byStatus: Record<ApplicationStatus, number>;
    recent: RecruiterApplicationCard[];
  };
  interviews: {
    upcomingCount: number;
    upcoming: InterviewView[];
  };
  unreadNotificationCount: number;
};

export const dashboardKeys = {
  candidate: ["dashboard", "candidate"] as const,
  company: (companyId: string) => ["dashboard", "company", companyId] as const,
};

export const dashboardApi = {
  candidate: () =>
    apiRequest<CandidateDashboard>("/candidates/me/dashboard"),
  company: (companyId: string) =>
    apiRequest<CompanyDashboard>(`/companies/${companyId}/dashboard`),
};
