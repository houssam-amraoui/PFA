import { apiRequest, type ApiRole } from "./auth-api";
import type { VerificationStatus, Page } from "./company-api";
import type {
  ContractType,
  EducationLevel,
  JobLanguageView,
  JobSkillView,
  JobStatus,
  WorkMode,
} from "./job-api";

export type AdminDashboard = {
  asOf: string;
  users: { total: number; enabled: number; disabled: number; byRole: Record<ApiRole, number> };
  companies: { total: number; byVerification: Record<VerificationStatus, number> };
  jobs: { total: number; byStatus: Record<JobStatus, number> };
  applications: { total: number; byStatus: Record<string, number> };
  unreadNotificationCount: number;
};

export type AdminUser = {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  role: ApiRole;
  enabled: boolean;
  emailVerified: boolean;
  version: number;
  createdAt: string;
  updatedAt: string;
  membership: {
    id: string;
    companyId: string;
    companyName: string;
    active: boolean;
  } | null;
  canChangeEnabled: boolean;
};

export type AdminCompany = {
  id: string;
  name: string;
  description: string | null;
  industry: string | null;
  website: string | null;
  city: string | null;
  country: string | null;
  logoUrl: string | null;
  version: number;
  verificationStatus: VerificationStatus;
  verificationReason: string | null;
  verifiedAt: string | null;
  createdAt: string;
  updatedAt: string;
  memberCount: number;
  jobCount: number;
  allowedDecisions: Exclude<VerificationStatus, "PENDING">[];
};

export type AdminJob = {
  id: string;
  title: string;
  company: { id: string; name: string; logoUrl: string | null };
  city: string | null;
  country: string | null;
  workMode: WorkMode | null;
  contractType: ContractType | null;
  minimumExperienceYears: number | null;
  status: JobStatus;
  applicationDeadline: string | null;
  publishedAt: string | null;
  eligibility: { canApply: false; reasonCode: string | null };
  favorite: null;
  description: string | null;
  educationLevel: EducationLevel | null;
  skills: JobSkillView[];
  languages: JobLanguageView[];
  currentApplication: null;
  version: number;
  createdAt: string;
  updatedAt: string;
  companyVerification: VerificationStatus;
  moderation: { lastAction: "CLOSE" | "ARCHIVE" | null; reason: string | null; actedAt: string | null };
  allowedActions: ("CLOSE" | "ARCHIVE")[];
};

type QueryValue = string | number | boolean | undefined | string[];
function queryString(values: Record<string, QueryValue>) {
  const query = new URLSearchParams();
  Object.entries(values).forEach(([key, value]) => {
    if (Array.isArray(value)) value.forEach((item) => query.append(key, item));
    else if (value !== undefined && value !== "") query.set(key, String(value));
  });
  const serialized = query.toString();
  return serialized ? `?${serialized}` : "";
}

export type AdminUserFilters = {
  q?: string;
  role?: ApiRole[];
  enabled?: boolean;
  page?: number;
  size?: number;
};
export type AdminCompanyFilters = {
  q?: string;
  verificationStatus?: VerificationStatus[];
  page?: number;
  size?: number;
};
export type AdminJobFilters = {
  q?: string;
  status?: JobStatus[];
  companyId?: string;
  verificationStatus?: VerificationStatus[];
  page?: number;
  size?: number;
};

export const adminKeys = {
  dashboard: ["admin", "dashboard"] as const,
  users: (filters: AdminUserFilters) => ["admin", "users", filters] as const,
  user: (id: string) => ["admin", "user", id] as const,
  companies: (filters: AdminCompanyFilters) => ["admin", "companies", filters] as const,
  company: (id: string) => ["admin", "company", id] as const,
  jobs: (filters: AdminJobFilters) => ["admin", "jobs", filters] as const,
  job: (id: string) => ["admin", "job", id] as const,
};

export const adminApi = {
  dashboard: () => apiRequest<AdminDashboard>("/admin/dashboard"),
  users: (filters: AdminUserFilters) =>
    apiRequest<Page<AdminUser>>(`/admin/users${queryString(filters)}`),
  user: (id: string) => apiRequest<AdminUser>(`/admin/users/${id}`),
  changeUserEnabled: (id: string, enabled: boolean, reason: string, version: number) =>
    apiRequest<AdminUser>(`/admin/users/${id}/enabled`, {
      method: "PATCH",
      body: JSON.stringify({ enabled, reason, version }),
    }),
  companies: (filters: AdminCompanyFilters) =>
    apiRequest<Page<AdminCompany>>(`/admin/companies${queryString(filters)}`),
  company: (id: string) => apiRequest<AdminCompany>(`/admin/companies/${id}`),
  decideCompany: (id: string, status: "VERIFIED" | "REJECTED", reason: string | null, version: number) =>
    apiRequest<AdminCompany>(`/admin/companies/${id}/verification`, {
      method: "PATCH",
      body: JSON.stringify({ status, reason, version }),
    }),
  jobs: (filters: AdminJobFilters) =>
    apiRequest<Page<AdminJob>>(`/admin/jobs${queryString(filters)}`),
  job: (id: string) => apiRequest<AdminJob>(`/admin/jobs/${id}`),
  moderateJob: (id: string, action: "CLOSE" | "ARCHIVE", reason: string, version: number) =>
    apiRequest<AdminJob>(`/admin/jobs/${id}/${action.toLowerCase()}`, {
      method: "POST",
      body: JSON.stringify({ reason, version }),
    }),
};
