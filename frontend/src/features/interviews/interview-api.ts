import { apiRequest } from "../auth/auth-api";
import type { Page } from "../company/company-api";

export type InterviewMode = "ONSITE" | "PHONE" | "VIDEO";
export type CandidateResponse = "PENDING" | "ACCEPTED" | "DECLINED";

export type InterviewInput = {
  scheduledAt: string;
  timeZone: string;
  mode: InterviewMode;
  locationOrUrl: string;
  instructions: string | null;
};

export type InterviewView = InterviewInput & {
  id: string;
  version: number;
  applicationId: string;
  job: { id: string; title: string };
  company: { id: string; name: string };
  candidate: { id: string; displayName: string };
  candidateResponse: CandidateResponse;
  createdAt: string;
  updatedAt: string;
  canRespond: boolean;
  canEdit: boolean;
};

export type InterviewListFilters = {
  applicationId?: string;
  jobId?: string;
  response?: CandidateResponse[];
  from?: string;
  to?: string;
  sort?: "scheduledAt,asc" | "scheduledAt,desc" | "createdAt,asc" | "createdAt,desc";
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

export const interviewKeys = {
  all: ["interviews"] as const,
  lists: ["interviews", "list"] as const,
  list: (filters: InterviewListFilters) => ["interviews", "list", filters] as const,
  detail: (id: string) => ["interviews", "detail", id] as const,
};

export const interviewApi = {
  list: (filters: InterviewListFilters) =>
    apiRequest<Page<InterviewView>>(`/interviews${queryString(filters)}`),
  detail: (id: string) => apiRequest<InterviewView>(`/interviews/${id}`),
  schedule: (applicationId: string, input: InterviewInput, applicationVersion: number) =>
    apiRequest<InterviewView>(`/applications/${applicationId}/interviews`, {
      method: "POST",
      body: JSON.stringify({ ...input, applicationVersion }),
    }),
  update: (interview: InterviewView, input: InterviewInput) =>
    apiRequest<InterviewView>(`/interviews/${interview.id}`, {
      method: "PUT",
      body: JSON.stringify({ ...input, version: interview.version }),
    }),
  respond: (interview: InterviewView, response: Exclude<CandidateResponse, "PENDING">) =>
    apiRequest<InterviewView>(`/interviews/${interview.id}/response`, {
      method: "PATCH",
      body: JSON.stringify({ response, version: interview.version }),
    }),
};
