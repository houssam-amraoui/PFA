import { apiRequest } from "./auth-api";

export type ProfileVisibility = "PRIVATE" | "DISCOVERABLE";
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
export type ProficiencyLevel =
  | "BEGINNER"
  | "INTERMEDIATE"
  | "ADVANCED"
  | "EXPERT";
export type LanguageLevel =
  | "BEGINNER"
  | "INTERMEDIATE"
  | "ADVANCED"
  | "FLUENT"
  | "NATIVE";
export type Readiness = "NOT_READY" | "PENDING" | "PROCESSING" | "READY" | "FAILED";

export type SkillInput = {
  name: string;
  proficiencyLevel: ProficiencyLevel | null;
  yearsOfExperience: number | null;
};
export type ExperienceInput = {
  jobTitle: string;
  companyName: string;
  startDate: string;
  endDate: string | null;
  current: boolean;
  description: string | null;
};
export type EducationInput = {
  degree: string;
  fieldOfStudy: string | null;
  institution: string;
  level: EducationLevel | null;
  startDate: string | null;
  endDate: string | null;
};
export type CertificationInput = {
  name: string;
  issuer: string | null;
  issueDate: string | null;
  expirationDate: string | null;
  credentialUrl: string | null;
};
export type LanguageInput = { name: string; level: LanguageLevel };
export type LocationInput = { city: string | null; country: string };

export type UpdateCandidateProfileRequest = {
  firstName: string;
  lastName: string;
  city: string | null;
  country: string | null;
  phone: string | null;
  headline: string | null;
  summary: string | null;
  totalExperienceYears: number | null;
  educationLevel: EducationLevel | null;
  skills: SkillInput[];
  experiences: ExperienceInput[];
  education: EducationInput[];
  certifications: CertificationInput[];
  languages: LanguageInput[];
  preferredJobTitles: string[];
  preferredLocations: LocationInput[];
  preferredWorkModes: WorkMode[];
  preferredContractTypes: ContractType[];
  profileVisibility: ProfileVisibility;
  version: number;
};

export type CandidateProfile = Omit<UpdateCandidateProfileRequest, "version" | "skills" | "experiences" | "education" | "certifications" | "languages"> & {
  id: string;
  userId: string;
  email: string;
  version: number;
  skills: (SkillInput & { id: string; source: "MANUAL" | "AI_REVIEWED" | "AI" })[];
  experiences: (ExperienceInput & { id: string })[];
  education: (EducationInput & { id: string })[];
  certifications: (CertificationInput & { id: string })[];
  languages: (LanguageInput & { id: string })[];
  primaryCvId: string | null;
  sourceAnalysisId: string | null;
  readiness: {
    embedding: Readiness;
    matching: Readiness;
    reasonCode: string | null;
    updatedAt: string | null;
  };
  updatedAt: string;
};

export const candidateProfileQueryKey = ["candidate", "profile"] as const;

export const candidateApi = {
  profile: () => apiRequest<CandidateProfile>("/candidates/me"),
  updateProfile: (request: UpdateCandidateProfileRequest) =>
    apiRequest<CandidateProfile>("/candidates/me", {
      method: "PUT",
      body: JSON.stringify(request),
    }),
};
