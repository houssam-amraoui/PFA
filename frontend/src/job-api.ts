import { apiRequest } from "./auth-api";
import type { Page } from "./company-api";

export type WorkMode = "ONSITE" | "REMOTE" | "HYBRID";
export type ContractType =
  | "FULL_TIME"
  | "PART_TIME"
  | "CONTRACT"
  | "INTERNSHIP"
  | "TEMPORARY";
export type EducationLevel =
  | "NONE"
  | "SECONDARY"
  | "ASSOCIATE"
  | "BACHELOR"
  | "MASTER"
  | "DOCTORATE";
export type LanguageLevel =
  | "BEGINNER"
  | "INTERMEDIATE"
  | "ADVANCED"
  | "FLUENT"
  | "NATIVE";
export type JobStatus = "DRAFT" | "PUBLISHED" | "CLOSED" | "ARCHIVED";
export type JobAction = "EDIT" | "PUBLISH" | "CLOSE" | "ARCHIVE" | "VIEW_MATCHES";

export type JobSkillInput = { name: string; required: boolean; weight: number };
export type JobLanguageInput = {
  name: string;
  minimumLevel: LanguageLevel;
  required: boolean;
};
export type JobInput = {
  title: string;
  description: string | null;
  city: string | null;
  country: string | null;
  workMode: WorkMode | null;
  contractType: ContractType | null;
  minimumExperienceYears: number | null;
  educationLevel: EducationLevel | null;
  applicationDeadline: string | null;
  skills: JobSkillInput[];
  languages: JobLanguageInput[];
};
export type CompanyCard = { id: string; name: string; logoUrl: string | null };
export type Eligibility = { canApply: boolean; reasonCode: string | null };
export type JobCardDto = {
  id: string;
  title: string;
  company: CompanyCard;
  city: string | null;
  country: string | null;
  workMode: WorkMode | null;
  contractType: ContractType | null;
  minimumExperienceYears: number | null;
  status: JobStatus;
  applicationDeadline: string | null;
  publishedAt: string | null;
  eligibility: Eligibility;
  favorite: boolean | null;
};
export type JobSkillView = JobSkillInput & { id: string };
export type JobLanguageView = JobLanguageInput & { id: string };
export type JobDetailDto = JobCardDto & {
  description: string | null;
  educationLevel: EducationLevel | null;
  skills: JobSkillView[];
  languages: JobLanguageView[];
  currentApplication: { id: string; status: string } | null;
};
export type ManagedJobDto = JobDetailDto & {
  version: number;
  createdAt: string;
  updatedAt: string;
  createdByUserId: string;
  readiness: {
    embedding: string;
    matching: string;
    reasonCode: string | null;
    updatedAt: string | null;
  };
  applicationCount: number;
  allowedActions: JobAction[];
};

type QueryValue = string | number | undefined | string[];
function queryString(values: Record<string, QueryValue>) {
  const query = new URLSearchParams();
  Object.entries(values).forEach(([key, value]) => {
    if (Array.isArray(value)) value.forEach((item) => query.append(key, item));
    else if (value !== undefined && value !== "") query.set(key, String(value));
  });
  const serialized = query.toString();
  return serialized ? `?${serialized}` : "";
}

export type PublicJobFilters = {
  q?: string;
  workMode?: WorkMode[];
  contractType?: ContractType[];
  city?: string;
  sort?: "publishedAt,asc" | "publishedAt,desc" | "title,asc" | "title,desc" | "applicationDeadline,asc" | "applicationDeadline,desc";
  page?: number;
  size?: number;
};
export type CompanyJobFilters = {
  q?: string;
  status?: JobStatus[];
  sort?: "createdAt,asc" | "createdAt,desc" | "title,asc" | "title,desc" | "applicationDeadline,asc" | "applicationDeadline,desc" | "status,asc" | "status,desc";
  page?: number;
  size?: number;
};

export const jobApi = {
  publicJobs: (filters: PublicJobFilters) =>
    apiRequest<Page<JobCardDto>>(`/jobs${queryString(filters)}`),
  detail: (jobId: string) => apiRequest<JobDetailDto | ManagedJobDto>(`/jobs/${jobId}`),
  companyJobs: (companyId: string, filters: CompanyJobFilters) =>
    apiRequest<Page<ManagedJobDto>>(
      `/companies/${companyId}/jobs${queryString(filters)}`,
    ),
  create: (input: JobInput) =>
    apiRequest<ManagedJobDto>("/jobs", {
      method: "POST",
      body: JSON.stringify(input),
    }),
  update: (jobId: string, input: JobInput & { version: number }) =>
    apiRequest<ManagedJobDto>(`/jobs/${jobId}`, {
      method: "PUT",
      body: JSON.stringify(input),
    }),
  publish: (jobId: string, version: number) =>
    apiRequest<ManagedJobDto>(`/jobs/${jobId}/publish`, {
      method: "POST",
      body: JSON.stringify({ version }),
    }),
  close: (jobId: string, version: number) =>
    apiRequest<ManagedJobDto>(`/jobs/${jobId}/close`, {
      method: "POST",
      body: JSON.stringify({ version }),
    }),
  archive: (jobId: string, version: number) =>
    apiRequest<void>(`/jobs/${jobId}?version=${version}`, { method: "DELETE" }),
};

export const publicJobsQueryKey = (filters?: PublicJobFilters) =>
  ["jobs", "public", filters ?? {}] as const;
export const jobDetailQueryKey = (jobId: string) => ["jobs", "detail", jobId] as const;
export const companyJobsQueryKey = (companyId: string, filters?: CompanyJobFilters) =>
  ["jobs", "company", companyId, filters ?? {}] as const;

export function isManagedJob(job: JobDetailDto | ManagedJobDto): job is ManagedJobDto {
  return "version" in job;
}
