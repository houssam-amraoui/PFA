import { apiBlobRequest, apiRequest } from "./auth-api";
import type {
  EducationLevel,
  LanguageLevel,
  ProficiencyLevel,
  Readiness,
} from "./candidate-api";
import type {
  ContractType,
  JobCardDto,
  WorkMode,
} from "./job-api";

export type ScoreComponent = {
  applicable: boolean;
  score: number | null;
  effectiveWeight: number;
  evidence: string;
};

export type MatchScore = {
  id: string;
  totalScore: number;
  components: {
    skills: ScoreComponent;
    experience: ScoreComponent;
    education: ScoreComponent;
    locationAndWorkMode: ScoreComponent;
    language: ScoreComponent;
    semantic: ScoreComponent;
  };
  matchedSkills: { id: string; name: string }[];
  missingRequiredSkills: { id: string; name: string }[];
  missingOptionalSkills: { id: string; name: string }[];
  explanation: string;
  calculatedAt: string;
  stale: boolean;
  sourceCvId: string;
  sourceAnalysisId: string;
  profileRevision: number;
  jobRevision: number;
  scoringVersion: string;
};

export type MatchAvailability = {
  state: Readiness;
  reasonCode: string | null;
  score: MatchScore | null;
};

export type Recommendation = {
  id: string;
  job: JobCardDto;
  match: MatchAvailability;
};

export type Ranking<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  readiness: {
    embedding: Readiness;
    matching: Readiness;
    reasonCode: string | null;
    updatedAt: string | null;
  };
  eligibleCount: number;
  scoredCount: number;
  staleCount: number;
  unscoredCount: number;
  asOf: string;
};

export type CandidateMatchCard = {
  id: string;
  candidate: {
    id: string;
    displayName: string;
    headline: string | null;
    city: string | null;
    country: string | null;
    totalExperienceYears: number | null;
    educationLevel: EducationLevel | null;
  };
  match: MatchAvailability;
  latestApplication: { id: string; status: string } | null;
};

export type ProfessionalView = {
  headline: string | null;
  summary: string | null;
  totalExperienceYears: number | null;
  educationLevel: EducationLevel | null;
  skills: {
    id: string;
    name: string;
    proficiencyLevel: ProficiencyLevel | null;
    yearsOfExperience: number | null;
    source: string;
  }[];
  experiences: {
    id: string;
    jobTitle: string;
    companyName: string;
    startDate: string;
    endDate: string | null;
    current: boolean;
    description: string | null;
  }[];
  education: {
    id: string;
    degree: string;
    fieldOfStudy: string | null;
    institution: string;
    level: EducationLevel | null;
    startDate: string | null;
    endDate: string | null;
  }[];
  certifications: {
    id: string;
    name: string;
    issuer: string | null;
    issueDate: string | null;
    expirationDate: string | null;
    credentialUrl: string | null;
  }[];
  languages: { id: string; name: string; level: LanguageLevel }[];
};

export type CandidateMatchDetail = {
  candidate: {
    id: string;
    displayName: string;
    city: string | null;
    country: string | null;
    professional: ProfessionalView;
  };
  match: MatchAvailability;
  latestApplication: { id: string; status: string } | null;
  cvAccess: {
    canDownload: boolean;
    cvId: string | null;
    applicationId: string | null;
  };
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

export type RecommendationFilters = {
  q?: string;
  workMode?: WorkMode[];
  contractType?: ContractType[];
  city?: string;
  minScore?: number;
  sort?: "totalScore,desc" | "totalScore,asc" | "publishedAt,desc" | "publishedAt,asc" | "title,asc" | "title,desc";
  page?: number;
  size?: number;
};

export type CandidateMatchFilters = {
  minScore?: number;
  city?: string;
  country?: string;
  minExperience?: number;
  maxExperience?: number;
  educationLevel?: EducationLevel[];
  applicationStatus?: string[];
  sort?: "totalScore,desc" | "totalScore,asc" | "totalExperienceYears,desc" | "totalExperienceYears,asc" | "displayName,asc" | "displayName,desc";
  page?: number;
  size?: number;
};

export const matchingApi = {
  recommendations: (filters: RecommendationFilters) =>
    apiRequest<Ranking<Recommendation>>(
      `/candidates/me/recommendations${queryString(filters)}`,
    ),
  candidateMatch: (jobId: string) =>
    apiRequest<MatchAvailability>(`/candidates/me/matches/${jobId}`),
  candidateMatches: (jobId: string, filters: CandidateMatchFilters) =>
    apiRequest<Ranking<CandidateMatchCard>>(
      `/jobs/${jobId}/candidate-matches${queryString(filters)}`,
    ),
  candidateMatchDetail: (jobId: string, candidateId: string) =>
    apiRequest<CandidateMatchDetail>(
      `/jobs/${jobId}/candidate-matches/${candidateId}`,
    ),
  downloadSubmittedCv: (cvId: string, applicationId: string) =>
    apiBlobRequest(
      `/cvs/${cvId}/download?applicationId=${encodeURIComponent(applicationId)}`,
    ),
};

export const matchingKeys = {
  all: ["matching"] as const,
  recommendations: (filters?: RecommendationFilters) =>
    ["matching", "recommendations", filters ?? {}] as const,
  candidateMatch: (jobId: string) =>
    ["matching", "candidate", jobId] as const,
  candidateMatches: (jobId: string, filters?: CandidateMatchFilters) =>
    ["matching", "job", jobId, filters ?? {}] as const,
  candidateMatchDetail: (jobId: string, candidateId: string) =>
    ["matching", "job", jobId, "candidate", candidateId] as const,
};

export function shouldPollMatching(
  readiness: { embedding: Readiness; matching: Readiness } | undefined,
) {
  return readiness &&
    (["PENDING", "PROCESSING"] as Readiness[]).some(
      (state) => readiness.embedding === state || readiness.matching === state,
    )
    ? 3000
    : false;
}
