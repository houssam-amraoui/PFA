import { createContext, useContext, useState, type ReactNode } from "react";
import {
  initialJobs,
  initialApplications,
  profileDefaults,
  type Job,
} from "./data";
export type Cv = {
  id: string;
  name: string;
  size: string;
  status: string;
  primary: boolean;
};
export type Interview = {
  id: string;
  title: string;
  date: string;
  time: string;
  zone: string;
  mode: string;
  location: string;
  instructions: string;
  response: string;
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
      size: "248 KB",
      status: "Completed",
      primary: true,
    },
    {
      id: "2",
      name: "Amine_Bennani_2025.docx",
      size: "184 KB",
      status: "Completed",
      primary: false,
    },
  ]);
  const [interviews, setInterviews] = useState<Interview[]>([
    {
      id: "1",
      title: "Backend Java Developer",
      date: "2026-09-24",
      time: "10:00",
      zone: "Africa/Casablanca",
      mode: "Video",
      location: "Demo meeting room",
      instructions:
        "A 45-minute conversation with Sara and the engineering team. We’ll talk through your experience and a recent project.",
      response: "Pending",
    },
  ]);
  const [company, setCompany] = useState({
    name: "Atlas Technologies",
    industry: "Software & technology",
    city: "Casablanca",
    website: "https://example.com",
    description:
      "We build thoughtful software that helps ambitious businesses grow. Our team values curiosity, craftsmanship, and learning together.",
    status: "Verified",
  });
  const [members, setMembers] = useState([
    {
      id: "1",
      name: "Sara El Mansouri",
      email: "sara@example.com",
      role: "Company administrator",
      status: "Active",
    },
    {
      id: "2",
      name: "Omar Benali",
      email: "omar@example.com",
      role: "Recruiter",
      status: "Active",
    },
  ]);
  const [userStatus, setUserStatus] = useState<Record<string, string>>({});
  const [notes, setNotes] = useState<Record<string, string>>({
    "1": "Strong Java experience. Explore API design decisions during the technical interview.",
  });
  const [read, setRead] = useState<string[]>([]);
  const [toast, setToast] = useState("");
  const [history, setHistory] = useState<Record<string, string[]>>({
    "1": [
      "Submitted · 18 Sep 2026",
      "Under review · 19 Sep 2026",
      "Interview · 20 Sep 2026",
    ],
    "2": ["Submitted · 16 Sep 2026", "Under review · 18 Sep 2026"],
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
    userStatus,
    setUserStatus,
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
