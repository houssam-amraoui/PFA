export type AdminUserRole =
  | "Candidate"
  | "Recruiter"
  | "Company administrator"
  | "Platform administrator";

export type AdminUserRecord = {
  id: string;
  name: string;
  email: string;
  role: AdminUserRole;
  company: string | null;
  createdAt: string;
  enabled: boolean;
  canChangeEnabled: boolean;
};

export type VerificationStatus = "Pending" | "Verified" | "Rejected";

export type AdminCompanyRecord = {
  id: string;
  name: string;
  industry: string;
  city: string;
  country: string;
  website: string;
  description: string;
  status: VerificationStatus;
  verificationReason: string | null;
  createdAt: string;
  memberCount: number;
  jobCount: number;
};

export const adminUsers: AdminUserRecord[] = [
  {
    id: "1",
    name: "Amine Bennani",
    email: "amine.bennani@example.com",
    role: "Candidate",
    company: null,
    createdAt: "12 Sep 2026",
    enabled: true,
    canChangeEnabled: true,
  },
  {
    id: "2",
    name: "Sara El Mansouri",
    email: "sara@example.com",
    role: "Company administrator",
    company: "Atlas Technologies",
    createdAt: "12 Jan 2026",
    enabled: true,
    canChangeEnabled: true,
  },
  {
    id: "3",
    name: "Omar Benali",
    email: "omar@example.com",
    role: "Recruiter",
    company: "Atlas Technologies",
    createdAt: "03 Mar 2026",
    enabled: false,
    canChangeEnabled: true,
  },
  {
    id: "4",
    name: "Nadia Karim",
    email: "nadia.karim@example.com",
    role: "Platform administrator",
    company: null,
    createdAt: "04 Jan 2026",
    enabled: true,
    canChangeEnabled: false,
  },
];

export const adminCompanies: AdminCompanyRecord[] = [
  {
    id: "1",
    name: "Atlas Technologies",
    industry: "Software & technology",
    city: "Casablanca",
    country: "Morocco",
    website: "https://example.com",
    description:
      "We build thoughtful software that helps ambitious businesses grow. Our team values curiosity, craftsmanship, and learning together.",
    status: "Pending",
    verificationReason: null,
    createdAt: "10 Sep 2026",
    memberCount: 3,
    jobCount: 2,
  },
  {
    id: "2",
    name: "Nova Digital",
    industry: "Digital products",
    city: "Rabat",
    country: "Morocco",
    website: "https://nova.example.com",
    description:
      "A product studio helping local businesses design and deliver useful digital services.",
    status: "Verified",
    verificationReason: null,
    createdAt: "18 Aug 2026",
    memberCount: 2,
    jobCount: 1,
  },
  {
    id: "3",
    name: "Dataflow",
    industry: "Data & analytics",
    city: "Marrakech",
    country: "Morocco",
    website: "https://dataflow.example.com",
    description:
      "An analytics consultancy turning operational data into practical decisions.",
    status: "Rejected",
    verificationReason: "The submitted company website could not be verified.",
    createdAt: "02 Sep 2026",
    memberCount: 1,
    jobCount: 1,
  },
];

export const adminPlatformCounts = {
  users: 248,
  companies: 32,
  jobs: 86,
  applications: 412,
};
