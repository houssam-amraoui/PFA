import { apiBlobRequest, apiRequest } from "../auth/auth-api";
import type { Page } from "../company/company-api";
import type {
  CertificationInput,
  EducationInput,
  EducationLevel,
  ExperienceInput,
  LanguageInput,
  SkillInput,
} from "../candidate/candidate-api";

export type ApplicationStatus =
  | "SUBMITTED"
  | "UNDER_REVIEW"
  | "SHORTLISTED"
  | "INTERVIEW"
  | "ACCEPTED"
  | "REJECTED"
  | "WITHDRAWN";

export type ApplicationJob = {
  id: string;
  title: string;
  company: { id: string; name: string };
};
export type ApplicationCard = {
  id: string;
  version: number;
  job: ApplicationJob;
  currentStatus: ApplicationStatus;
  submittedAt: string;
  updatedAt: string;
};
export type RecruiterApplicationCard = ApplicationCard & {
  candidate: { id: string; displayName: string };
};
export type SubmittedCv = {
  id: string;
  originalFilename: string;
  mimeType: string;
  sizeBytes: number;
};
export type CandidateApplication = ApplicationCard & {
  coverLetter: string | null;
  cv: SubmittedCv;
  canWithdraw: boolean;
};
type ProfessionalView = {
  headline: string | null;
  summary: string | null;
  totalExperienceYears: number | null;
  educationLevel: EducationLevel | null;
  skills: (SkillInput & { id: string; source: "MANUAL" | "AI_REVIEWED" | "AI" })[];
  experiences: (ExperienceInput & { id: string })[];
  education: (EducationInput & { id: string })[];
  certifications: (CertificationInput & { id: string })[];
  languages: (LanguageInput & { id: string })[];
};
export type RecruiterApplication = RecruiterApplicationCard & {
  coverLetter: string | null;
  cv: SubmittedCv;
  candidateProfile: {
    id: string;
    displayName: string;
    city: string | null;
    country: string | null;
    professional: ProfessionalView;
  };
  allowedStatusTransitions: ApplicationStatus[];
  canScheduleInterview: boolean;
};
export type HistoryEntry = {
  id: string;
  fromStatus: ApplicationStatus | null;
  toStatus: ApplicationStatus;
  actor: { displayName: string; role: "CANDIDATE" | "RECRUITER" | "COMPANY_ADMIN" | "PLATFORM_ADMIN" };
  note: string | null;
  changedAt: string;
};
export type NoteView = {
  id: string;
  version: number;
  author: { id: string; displayName: string };
  content: string;
  createdAt: string;
  updatedAt: string;
  canEdit: boolean;
};

type ListFilters = {
  status?: ApplicationStatus[];
  jobId?: string;
  q?: string;
  sort?: "submittedAt,asc" | "submittedAt,desc" | "updatedAt,asc" | "updatedAt,desc" | "currentStatus,asc" | "currentStatus,desc";
  page?: number;
  size?: number;
};

function queryString(values: Record<string, string | number | string[] | undefined>) {
  const query = new URLSearchParams();
  Object.entries(values).forEach(([key, value]) => {
    if (Array.isArray(value)) value.forEach((item) => query.append(key, item));
    else if (value !== undefined && value !== "") query.set(key, String(value));
  });
  const serialized = query.toString();
  return serialized ? `?${serialized}` : "";
}

export const applicationKeys = {
  all: ["applications"] as const,
  candidateList: (filters: ListFilters) => ["applications", "candidate", filters] as const,
  companyList: (companyId: string, filters: ListFilters) => ["applications", "company", companyId, filters] as const,
  detail: (id: string) => ["applications", "detail", id] as const,
  history: (id: string) => ["applications", "history", id] as const,
  notes: (id: string) => ["applications", "notes", id] as const,
};

export const applicationApi = {
  submit: (jobId: string, cvId: string, coverLetter: string | null) =>
    apiRequest<CandidateApplication>(`/jobs/${jobId}/applications`, {
      method: "POST",
      body: JSON.stringify({ cvId, coverLetter }),
    }),
  candidateList: (filters: ListFilters) =>
    apiRequest<Page<ApplicationCard>>(`/candidates/me/applications${queryString(filters)}`),
  companyList: (companyId: string, filters: ListFilters) =>
    apiRequest<Page<RecruiterApplicationCard>>(`/companies/${companyId}/applications${queryString(filters)}`),
  detail: (id: string) => apiRequest<CandidateApplication | RecruiterApplication>(`/applications/${id}`),
  history: (id: string) =>
    apiRequest<Page<HistoryEntry>>(`/applications/${id}/history?sort=changedAt,asc&size=100`),
  withdraw: (application: CandidateApplication) =>
    apiRequest<CandidateApplication>(`/applications/${application.id}/withdraw`, {
      method: "POST",
      body: JSON.stringify({ version: application.version }),
    }),
  updateStatus: (application: RecruiterApplication, status: ApplicationStatus) =>
    apiRequest<RecruiterApplication>(`/applications/${application.id}/status`, {
      method: "PATCH",
      body: JSON.stringify({ status, note: null, version: application.version }),
    }),
  notes: (id: string) =>
    apiRequest<Page<NoteView>>(`/applications/${id}/notes?sort=createdAt,desc&size=100`),
  createNote: (id: string, content: string) =>
    apiRequest<NoteView>(`/applications/${id}/notes`, {
      method: "POST",
      body: JSON.stringify({ content }),
    }),
  updateNote: (applicationId: string, note: NoteView, content: string) =>
    apiRequest<NoteView>(`/applications/${applicationId}/notes/${note.id}`, {
      method: "PUT",
      body: JSON.stringify({ content, version: note.version }),
    }),
  downloadSubmittedCv: (application: RecruiterApplication) =>
    apiBlobRequest(`/cvs/${application.cv.id}/download?applicationId=${encodeURIComponent(application.id)}`),
};

export function isRecruiterApplication(
  application: CandidateApplication | RecruiterApplication,
): application is RecruiterApplication {
  return "candidate" in application;
}
