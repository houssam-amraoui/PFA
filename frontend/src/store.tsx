import { createContext, useContext, useState, type ReactNode } from "react";
import {
  initialJobs,
  initialApplications,
  profileDefaults,
  type ApplicationHistoryEntry,
  type Job,
} from "./data";
export type Cv = {
  id: string;
  name: string;
  sizeBytes: number;
  mimeType:
    | "application/pdf"
    | "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
  uploadedAt: string;
  status: "Pending" | "Processing" | "Completed" | "Failed";
  primary: boolean;
  deleteBlockedReason: string | null;
};
export type Interview = {
  id: string;
  applicationId: string;
  jobId: string;
  title: string;
  companyName: string;
  candidateName: string;
  date: string;
  time: string;
  zone: string;
  mode: "Video" | "Onsite" | "Phone";
  location: string;
  instructions: string;
  response: "Pending" | "Accepted" | "Declined";
};
export type CompanyProfile = {
  name: string;
  industry: string;
  city: string;
  country: string;
  website: string;
  description: string;
  status: "Pending" | "Verified" | "Rejected";
  verificationReason: string;
};
export type CompanyMember = {
  id: string;
  name: string;
  email: string;
  role: "Recruiter" | "Company administrator";
  status: "Active" | "Inactive";
  joinedAt: string;
  canChangeActive: boolean;
};
export type CompanyInvitation = {
  id: string;
  email: string;
  status: "Pending" | "Accepted" | "Expired" | "Revoked";
  createdAt: string;
  expiresAt: string;
};
function useDemoState() {
  const [jobs, setJobs] = useState<Job[]>(initialJobs);
  const [favorites, setFavorites] = useState<string[]>(["1"]);
  const [applications, setApplications] = useState(initialApplications);
  const [profile, setProfile] = useState(profileDefaults);
  const [cvs, setCvs] = useState<Cv[]>([
    {
      id: "1",
      name: "Amine_Bennani_CV.pdf",
      sizeBytes: 253_952,
      mimeType: "application/pdf",
      uploadedAt: "2026-09-20T10:30:00Z",
      status: "Completed",
      primary: true,
      deleteBlockedReason: "Retained for your existing sample applications.",
    },
    {
      id: "2",
      name: "Amine_Bennani_2025.docx",
      sizeBytes: 188_416,
      mimeType:
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
      uploadedAt: "2026-09-18T14:15:00Z",
      status: "Completed",
      primary: false,
      deleteBlockedReason: null,
    },
  ]);
  const [interviews, setInterviews] = useState<Interview[]>(() => {
    const dateAfter = (days: number) => {
      const value = new Date();
      value.setDate(value.getDate() + days);
      return `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, "0")}-${String(value.getDate()).padStart(2, "0")}`;
    };
    return [
      {
        id: "1",
        applicationId: "1",
        jobId: "1",
        title: "Backend Java Developer",
        companyName: "Atlas Technologies",
        candidateName: "Amine Bennani",
        date: dateAfter(7),
        time: "10:00",
        zone: "Africa/Casablanca",
        mode: "Video",
        location: "https://meet.example.com/backend-interview",
        instructions:
          "A 45-minute conversation with Sara and the engineering team. We’ll talk through your experience and a recent project.",
        response: "Pending",
      },
      {
        id: "2",
        applicationId: "2",
        jobId: "2",
        title: "Full Stack Developer",
        companyName: "Atlas Technologies",
        candidateName: "Nadia Karim",
        date: dateAfter(14),
        time: "14:30",
        zone: "Europe/Paris",
        mode: "Phone",
        location: "+33 1 84 80 20 20, access code 2048",
        instructions: "Please be ready to discuss a project you shipped recently.",
        response: "Accepted",
      },
      {
        id: "3",
        applicationId: "3",
        jobId: "1",
        title: "Backend Java Developer",
        companyName: "Atlas Technologies",
        candidateName: "Youssef Alaoui",
        date: dateAfter(-7),
        time: "09:00",
        zone: "Africa/Casablanca",
        mode: "Onsite",
        location: "12 Boulevard Zerktouni, Casablanca",
        instructions: "Ask for Sara at reception when you arrive.",
        response: "Declined",
      },
    ];
  });
  const [company, setCompany] = useState<CompanyProfile>({
    name: "Atlas Technologies",
    industry: "Software & technology",
    city: "Casablanca",
    country: "MA",
    website: "https://example.com",
    description:
      "We build thoughtful software that helps ambitious businesses grow. Our team values curiosity, craftsmanship, and learning together.",
    status: "Verified",
    verificationReason: "",
  });
  const [members, setMembers] = useState<CompanyMember[]>([
    {
      id: "1",
      name: "Sara El Mansouri",
      email: "sara@example.com",
      role: "Company administrator",
      status: "Active",
      joinedAt: "12 Jan 2026",
      canChangeActive: false,
    },
    {
      id: "2",
      name: "Omar Benali",
      email: "omar@example.com",
      role: "Recruiter",
      status: "Active",
      joinedAt: "03 Mar 2026",
      canChangeActive: true,
    },
    {
      id: "3",
      name: "Leila Amrani",
      email: "leila@example.com",
      role: "Recruiter",
      status: "Inactive",
      joinedAt: "18 Apr 2026",
      canChangeActive: true,
    },
  ]);
  const [invitations, setInvitations] = useState<CompanyInvitation[]>([
    {
      id: "invitation-1",
      email: "nadia@example.com",
      status: "Pending",
      createdAt: "22 Sep 2026",
      expiresAt: "29 Sep 2026",
    },
  ]);
  const [userStatus, setUserStatus] = useState<Record<string, string>>({});
  const [adminCompanyStatus, setAdminCompanyStatus] = useState<
    Record<string, "Pending" | "Verified" | "Rejected">
  >({});
  const [adminJobStatus, setAdminJobStatus] = useState<
    Record<string, "Draft" | "Published" | "Closed" | "Archived">
  >({});
  const [notes, setNotes] = useState<Record<string, string>>({
    "1": "Strong Java experience. Explore API design decisions during the technical interview.",
  });
  const [read, setRead] = useState<string[]>([]);
  const [toast, setToast] = useState("");
  const [history, setHistory] = useState<
    Record<string, ApplicationHistoryEntry[]>
  >({
    "1": [
      {
        status: "Submitted",
        date: "18 Sep 2026",
        actor: "Amine Bennani",
        actorRole: "Candidate",
      },
      {
        status: "Under review",
        date: "19 Sep 2026",
        actor: "Sara El Mansouri",
        actorRole: "Recruiter",
      },
      {
        status: "Interview",
        date: "20 Sep 2026",
        actor: "Sara El Mansouri",
        actorRole: "Recruiter",
      },
    ],
    "2": [
      {
        status: "Submitted",
        date: "16 Sep 2026",
        actor: "Amine Bennani",
        actorRole: "Candidate",
      },
      {
        status: "Under review",
        date: "18 Sep 2026",
        actor: "Nadia Karim",
        actorRole: "Recruiter",
      },
    ],
  });
  const notify = (message: string) => setToast(message);
  const toggleFavorite = (id: string) =>
    setFavorites((values) =>
      values.includes(id) ? values.filter((v) => v !== id) : [...values, id],
    );
  return {
    jobs,
    setJobs,
    favorites,
    toggleFavorite,
    applications,
    setApplications,
    profile,
    setProfile,
    cvs,
    setCvs,
    interviews,
    setInterviews,
    company,
    setCompany,
    members,
    setMembers,
    invitations,
    setInvitations,
    userStatus,
    setUserStatus,
    adminCompanyStatus,
    setAdminCompanyStatus,
    adminJobStatus,
    setAdminJobStatus,
    notes,
    setNotes,
    read,
    setRead,
    toast,
    setToast,
    notify,
    history,
    setHistory,
  };
}
const DemoContext = createContext<ReturnType<typeof useDemoState> | null>(null);
export function DemoProvider({ children }: { children: ReactNode }) {
  return (
    <DemoContext.Provider value={useDemoState()}>
      {children}
    </DemoContext.Provider>
  );
}
export function useDemo() {
  const value = useContext(DemoContext);
  if (!value) throw new Error("DemoProvider is required");
  return value;
}
