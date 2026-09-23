export type Role = "candidate" | "recruiter" | "company-admin" | "admin";
export const roles: Record<Role, string> = {
  candidate: "Candidate",
  recruiter: "Recruiter",
  "company-admin": "Company administrator",
  admin: "Platform administrator",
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
  status: string;
  description: string;
  components: number[];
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
export const initialApplications = [
  {
    id: "1",
    jobId: "1",
    name: "Amine Bennani",
    status: "Interview",
    date: "18 Sep 2026",
    cv: "Amine_Bennani_CV.pdf",
  },
  {
    id: "2",
    jobId: "2",
    name: "Amine Bennani",
    status: "Under review",
    date: "16 Sep 2026",
    cv: "Amine_Bennani_CV.pdf",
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
  },
  {
    id: "2",
    name: "Salma El Idrissi",
    title: "Java Developer",
    city: "Rabat",
    score: 88,
    experience: "3 years",
  },
  {
    id: "3",
    name: "Youssef Alami",
    title: "Software Engineer",
    city: "Casablanca",
    score: 82,
    experience: "2 years",
  },
];
