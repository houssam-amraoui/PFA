import { apiBlobRequest, apiMultipartUpload, apiRequest } from "./auth-api";
import type {
  CandidateProfile,
  CertificationInput,
  EducationInput,
  EducationLevel,
  ExperienceInput,
  LanguageInput,
  Readiness,
  SkillInput,
} from "./candidate-api";

export type AnalysisStatus = "PENDING" | "PROCESSING" | "COMPLETED" | "FAILED";
export type CvAnalysisSummary = {
  id: string;
  attempt: number;
  status: AnalysisStatus;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
};
export type CvCapabilities = {
  canDownload: boolean;
  canSetPrimary: boolean;
  canReanalyze: boolean;
  canDelete: boolean;
  deleteBlockedReason: string | null;
};
export type CvView = {
  id: string;
  version: number;
  originalFilename: string;
  mimeType: string;
  sizeBytes: number;
  uploadedAt: string;
  primary: boolean;
  deletionState: "ACTIVE" | "PENDING";
  latestAnalysis: CvAnalysisSummary | null;
  lastCompletedAnalysisId: string | null;
  capabilities: CvCapabilities;
};
export type CvPage = {
  items: CvView[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};
export type UploadPolicy = {
  maxBytes: number;
  acceptedMimeTypes: string[];
  acceptedExtensions: string[];
};
export type PrimaryResponse = { cv: CvView; profileVersion: number };
export type ProfessionalInput = {
  headline: string | null;
  summary: string | null;
  totalExperienceYears: number | null;
  educationLevel: EducationLevel | null;
  skills: SkillInput[];
  experiences: ExperienceInput[];
  education: EducationInput[];
  certifications: CertificationInput[];
  languages: LanguageInput[];
};
export type AnalysisFailure = {
  code: string;
  message: string;
  retryable: boolean;
};
export type AnalysisView = CvAnalysisSummary & {
  cvId: string;
  result: ProfessionalInput | null;
  failure: AnalysisFailure | null;
  importedProfileVersion: number | null;
  readiness: {
    embedding: Readiness;
    matching: Readiness;
    reasonCode: string | null;
    updatedAt: string | null;
  };
};
export type AnalysisReview = {
  latest: AnalysisView;
  lastCompleted: AnalysisView | null;
  profileVersion: number;
  sourceAnalysisId: string | null;
};
export type CorrectionRequest = {
  cvId: string;
  analysisId: string;
  profileVersion: number;
  professional: ProfessionalInput;
};

export const cvKeys = {
  all: ["cvs"] as const,
  list: () => ["cvs", "list"] as const,
  detail: (id: string) => ["cvs", "detail", id] as const,
  analysis: (id: string, analysisId?: string | null) =>
    ["cvs", "analysis", id, analysisId ?? "latest"] as const,
  uploadPolicy: ["cvs", "upload-policy"] as const,
};
export const applicationCvOptionsQueryKey = ["applications", "cv-options"] as const;

export const cvApi = {
  uploadPolicy: () => apiRequest<UploadPolicy>("/cvs/upload-policy"),
  list: () => apiRequest<CvPage>("/cvs?sort=uploadedAt,desc"),
  detail: (id: string) => apiRequest<CvView>(`/cvs/${id}`),
  analysis: (id: string, analysisId?: string | null) =>
    apiRequest<AnalysisReview>(
      `/cvs/${id}/analysis${analysisId ? `?analysisId=${encodeURIComponent(analysisId)}` : ""}`,
    ),
  reanalyze: (cv: CvView) =>
    apiRequest<CvAnalysisSummary>(`/cvs/${cv.id}/reanalyze`, {
      method: "POST",
      body: JSON.stringify({ version: cv.version }),
    }),
  correctAnalysis: ({ cvId, ...request }: CorrectionRequest) =>
    apiRequest<CandidateProfile>(`/cvs/${cvId}/analysis`, {
      method: "PUT",
      body: JSON.stringify(request),
    }),
  upload: (file: File, onProgress: (percent: number) => void, signal: AbortSignal) =>
    apiMultipartUpload<CvView>("/cvs", file, onProgress, signal),
  setPrimary: (cv: CvView, profileVersion: number) =>
    apiRequest<PrimaryResponse>(`/cvs/${cv.id}/primary`, {
      method: "PATCH",
      body: JSON.stringify({ primary: true, version: cv.version, profileVersion }),
    }),
  download: (id: string) => apiBlobRequest(`/cvs/${id}/download`),
  delete: (cv: CvView) =>
    apiRequest<{ id: string; deletionState: "PENDING" }>(
      `/cvs/${cv.id}?version=${cv.version}`,
      { method: "DELETE" },
    ),
};
