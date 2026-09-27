export type Role = "candidate" | "recruiter" | "company-admin" | "admin";
export type ApplicationStatus =
  | "Submitted"
  | "Under review"
  | "Shortlisted"
  | "Interview"
  | "Accepted"
  | "Rejected"
  | "Withdrawn";
export type Application = {
  id: string;
  jobId: string;
  name: string;
  status: ApplicationStatus;
  date: string;
  cvId: string;
  cv: string;
  coverLetter: string | null;
};
export type ApplicationHistoryEntry = {
  status: ApplicationStatus;
  date: string;
  actor: string;
  actorRole: "Candidate" | "Recruiter" | "Company administrator";
};
export const roles: Record<Role, string> = {
  candidate: "Candidate",
  recruiter: "Recruiter",
  "company-admin": "Company administrator",
  admin: "Platform administrator",
};
export type JobStatus = "Draft" | "Published" | "Closed" | "Archived";
export type JobSkill = {
  name: string;
  required: boolean;
  weight: number;
};
export type JobLanguage = {
  name: string;
  level: "Beginner" | "Intermediate" | "Advanced" | "Fluent" | "Native";
  required: boolean;
};
export type Job = {
  id: string;
  title: string;
  company: string;
  logo: string;
  city: string;
  mode: string;
  contract: string;
  salary: string;
  score: number;
  skills: string[];
  missing: string[];
  status: JobStatus;
  description: string;
  components: number[];
  country: string;
  minimumExperienceYears: number | null;
  educationLevel: string;
  applicationDeadline: string;
  publishedAt: string | null;
  optionalSkills: string[];
  skillRequirements: JobSkill[];
  languages: JobLanguage[];
};
export type CandidateSkill = {
  name: string;
  proficiencyLevel: "" | "BEGINNER" | "INTERMEDIATE" | "ADVANCED" | "EXPERT";
  yearsOfExperience: string;
};
export type CandidateExperience = {
  jobTitle: string;
  companyName: string;
  startDate: string;
  endDate: string;
  current: boolean;
  description: string;
};
export type CandidateEducation = {
  degree: string;
  fieldOfStudy: string;
  institution: string;
  level: "" | "NONE" | "SECONDARY" | "ASSOCIATE" | "BACHELOR" | "MASTER" | "DOCTORATE";
  startDate: string;
  endDate: string;
};
export type CandidateCertification = {
  name: string;
  issuer: string;
  issueDate: string;
  expirationDate: string;
  credentialUrl: string;
};
export type CandidateLanguage = {
  name: string;
  level: "BEGINNER" | "INTERMEDIATE" | "ADVANCED" | "FLUENT" | "NATIVE";
};
export type CandidateLocation = { city: string; country: string };
export type CandidateProfile = {
  name: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  title: string;
  city: string;
  country: string;
  summary: string;
  totalExperienceYears: string;
  educationLevel: CandidateEducation["level"];
  skills: CandidateSkill[];
  experiences: CandidateExperience[];
  education: CandidateEducation[];
  certifications: CandidateCertification[];
  languages: CandidateLanguage[];
  preferredJobTitles: { value: string }[];
  preferredLocations: CandidateLocation[];
  preferredWorkModes: ("ONSITE" | "REMOTE" | "HYBRID")[];
  preferredContractTypes: ("FULL_TIME" | "PART_TIME" | "CONTRACT" | "INTERNSHIP" | "TEMPORARY")[];
  visibility: "PRIVATE" | "DISCOVERABLE";
};
export const initialJobs: Job[] = [
  {
    id: "1",
    title: "Backend Java Developer",
    company: "Atlas Technologies",
    logo: "AT",
    city: "Casablanca",
    mode: "Hybrid",
    contract: "Full time",
    salary: "18,000–24,000 MAD / month",
    score: 95,
    skills: ["Java", "Spring Boot", "REST API", "MySQL", "Git"],
    missing: [],
    status: "Published",
    description:
      "Build reliable services that help thousands of businesses work better. Join a thoughtful engineering team, take ownership of backend features, and make a meaningful contribution from day one.",
    components: [100, 100, 100, 100, 100, 50],
    country: "Morocco",
    minimumExperienceYears: 2,
    educationLevel: "Bachelor’s degree or equivalent experience",
    applicationDeadline: "2026-10-30",
    publishedAt: "2026-09-20",
    optionalSkills: ["Docker"],
    skillRequirements: [
      { name: "Java", required: true, weight: 1 },
      { name: "Spring Boot", required: true, weight: 1 },
      { name: "REST API", required: true, weight: 1 },
      { name: "MySQL", required: true, weight: 1 },
      { name: "Git", required: true, weight: 1 },
      { name: "Docker", required: false, weight: 1 },
    ],
    languages: [{ name: "English", level: "Intermediate", required: true }],
  },
  {
    id: "2",
    title: "Full Stack Developer",
    company: "Nova Digital",
    logo: "N",
    city: "Rabat",
    mode: "Remote",
    contract: "Full time",
    salary: "16,000–22,000 MAD / month",
    score: 65,
    skills: ["Spring Boot", "PostgreSQL"],
    missing: ["React", "Docker"],
    status: "Published",
    description:
      "Bring useful digital products to life with a collaborative product team. Work across modern web interfaces and dependable backend services.",
    components: [40, 100, 100, 100, 100, 20],
    country: "Morocco",
    minimumExperienceYears: 2,
    educationLevel: "Bachelor’s degree",
    applicationDeadline: "2026-11-12",
    publishedAt: "2026-09-18",
    optionalSkills: ["Docker"],
    skillRequirements: [
      { name: "Spring Boot", required: true, weight: 1 },
      { name: "PostgreSQL", required: true, weight: 1 },
      { name: "React", required: true, weight: 1 },
      { name: "Docker", required: false, weight: 1 },
    ],
    languages: [
      { name: "French", level: "Advanced", required: true },
      { name: "English", level: "Intermediate", required: false },
    ],
  },
  {
    id: "3",
    title: "Python Data Analyst",
    company: "Dataflow",
    logo: "df",
    city: "Marrakech",
    mode: "Onsite",
    contract: "Full time",
    salary: "14,000–19,000 MAD / month",
    score: 25,
    skills: ["SQL"],
    missing: ["Python", "Pandas", "Power BI"],
    status: "Published",
    description:
      "Turn complex datasets into clear insights. Partner with analysts and product teams to help customers make informed decisions.",
    components: [20, 30, 50, 0, 100, 0],
    country: "Morocco",
    minimumExperienceYears: 1,
    educationLevel: "Bachelor’s degree",
    applicationDeadline: "2026-10-18",
    publishedAt: "2026-09-16",
    optionalSkills: ["Power BI"],
    skillRequirements: [
      { name: "SQL", required: true, weight: 1 },
      { name: "Python", required: true, weight: 1 },
      { name: "Pandas", required: true, weight: 1 },
      { name: "Power BI", required: false, weight: 1 },
    ],
    languages: [{ name: "French", level: "Advanced", required: true }],
  },
  {
    id: "4",
    title: "Software Engineer",
    company: "Atlas Technologies",
    logo: "AT",
    city: "Casablanca",
    mode: "Hybrid",
    contract: "Internship",
    salary: "6,000–8,000 MAD / month",
    score: 80,
    skills: ["Java", "Git", "REST API"],
    missing: ["Docker"],
    status: "Draft",
    description:
      "Learn alongside experienced engineers while building practical tools for our customers.",
    components: [80, 100, 100, 100, 100, 0],
    country: "Morocco",
    minimumExperienceYears: 0,
    educationLevel: "Bachelor’s degree in progress",
    applicationDeadline: "2026-11-30",
    publishedAt: null,
    optionalSkills: ["Docker"],
    skillRequirements: [
      { name: "Java", required: true, weight: 1 },
      { name: "Git", required: true, weight: 1 },
      { name: "REST API", required: false, weight: 1 },
      { name: "Docker", required: false, weight: 1 },
    ],
    languages: [{ name: "French", level: "Intermediate", required: false }],
  },
];
export const profileDefaults: CandidateProfile = {
  name: "Amine Bennani",
  firstName: "Amine",
  lastName: "Bennani",
  email: "amine.bennani@example.com",
  phone: "+212 612 345 678",
  title: "Backend Developer",
  city: "Casablanca",
  country: "MA",
  summary:
    "Backend developer with two years of experience building reliable Java applications. I enjoy turning complex problems into simple, well-crafted services.",
  totalExperienceYears: "2",
  educationLevel: "BACHELOR",
  skills: [
    { name: "Java", proficiencyLevel: "ADVANCED", yearsOfExperience: "2" },
    { name: "Spring Boot", proficiencyLevel: "ADVANCED", yearsOfExperience: "2" },
    { name: "REST API", proficiencyLevel: "ADVANCED", yearsOfExperience: "2" },
    { name: "MySQL", proficiencyLevel: "INTERMEDIATE", yearsOfExperience: "2" },
    { name: "Git", proficiencyLevel: "INTERMEDIATE", yearsOfExperience: "2" },
  ],
  experiences: [
    {
      jobTitle: "Backend Developer",
      companyName: "Inovia",
      startDate: "2024-01",
      endDate: "",
      current: true,
      description: "Built and maintained REST APIs for customer-facing applications.",
    },
  ],
  education: [
    {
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
      name: "Oracle Java Foundations",
      issuer: "Oracle",
      issueDate: "2024-05-01",
      expirationDate: "",
      credentialUrl: "",
    },
  ],
  languages: [
    { name: "Arabic", level: "NATIVE" },
    { name: "French", level: "ADVANCED" },
    { name: "English", level: "INTERMEDIATE" },
  ],
  preferredJobTitles: [{ value: "Backend Developer" }],
  preferredLocations: [{ city: "Casablanca", country: "MA" }],
  preferredWorkModes: ["HYBRID", "REMOTE"],
  preferredContractTypes: ["FULL_TIME"],
  visibility: "DISCOVERABLE",
};
export const initialApplications: Application[] = [
  {
    id: "1",
    jobId: "1",
    name: "Amine Bennani",
    status: "Interview",
    date: "18 Sep 2026",
    cvId: "1",
    cv: "Amine_Bennani_CV.pdf",
    coverLetter:
      "I’m excited by the opportunity to build reliable services with Atlas Technologies and contribute my Java and Spring Boot experience.",
  },
  {
    id: "2",
    jobId: "2",
    name: "Amine Bennani",
    status: "Under review",
    date: "16 Sep 2026",
    cvId: "1",
    cv: "Amine_Bennani_CV.pdf",
    coverLetter: null,
  },
];
export const candidates = [
  {
    id: "1",
    name: "Amine Bennani",
    title: "Backend Developer",
    city: "Casablanca",
    score: 95,
    experience: "2 years",
    experienceYears: 2,
    educationLevel: "Bachelor",
    applicationStatus: "Interview",
    matchedSkills: ["Java", "Spring Boot", "REST API", "MySQL", "Git"],
    missingRequiredSkills: [],
    missingOptionalSkills: ["Docker"],
    components: [100, 100, 100, 100, 100, 50],
    applicationId: "1",
    submittedCv: "Amine_Bennani_CV.pdf",
  },
  {
    id: "2",
    name: "Salma El Idrissi",
    title: "Java Developer",
    city: "Rabat",
    score: 88,
    experience: "3 years",
    experienceYears: 3,
    educationLevel: "Master",
    applicationStatus: "None",
    matchedSkills: ["Java", "Spring Boot", "REST API", "Git"],
    missingRequiredSkills: ["MySQL"],
    missingOptionalSkills: ["Docker"],
    components: [80, 100, 100, 100, 60, 70],
    applicationId: null,
    submittedCv: null,
  },
  {
    id: "3",
    name: "Youssef Alami",
    title: "Software Engineer",
    city: "Casablanca",
    score: 82,
    experience: "2 years",
    experienceYears: 2,
    educationLevel: "Bachelor",
    applicationStatus: "Under review",
    matchedSkills: ["Java", "REST API", "Git"],
    missingRequiredSkills: ["Spring Boot", "MySQL"],
    missingOptionalSkills: ["Docker"],
    components: [60, 100, 100, 100, 100, 50],
    applicationId: "3",
    submittedCv: "Youssef_Alami_CV.pdf",
  },
];
