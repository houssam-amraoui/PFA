import { useEffect, useRef, useState, type ReactNode } from "react";
import {
  Link,
  NavLink,
  Navigate,
  Route,
  Routes,
  useLocation,
} from "react-router-dom";
import {
  Bell,
  Bookmark,
  BriefcaseBusiness,
  Building2,
  CalendarDays,
  ChevronDown,
  FileText,
  LayoutDashboard,
  Menu,
  Search,
  Settings,
  ShieldCheck,
  Sparkles,
  UserRound,
  Users,
  X,
} from "lucide-react";
import { roles, type Role } from "./data";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { DemoProvider, useDemo } from "./store";
import { ActionLink, Button, Card, Empty, Notice } from "./ui";
import {
  CandidateDashboard,
  CvDetail,
  CvList,
  CvUpload,
  Profile,
} from "./candidate";
import { JobDetail, JobEditor, JobList } from "./jobs";
import {
  ApplicationDetail,
  Applications,
  Apply,
  Interviews,
} from "./workflows";
import {
  AdminRecords,
  Company,
  ManagedJobs,
  Matches,
  Members,
  WorkspaceDashboard,
} from "./workspace";
import { Auth, Notifications, Settings as AccountSettings } from "./shared";
import {
  AuthProvider,
  useAuth,
} from "./auth-session";
import { routeRole, sessionDestination } from "./auth";
import type { SessionView } from "./auth-api";

const candidateNav = [
  { path: "dashboard", label: "Overview", icon: LayoutDashboard },
  { path: "recommended", label: "Recommended jobs", icon: Sparkles },
  { path: "jobs", label: "Explore jobs", icon: Search },
  { path: "favorites", label: "Saved jobs", icon: Bookmark },
  { path: "applications", label: "My applications", icon: BriefcaseBusiness },
  { path: "interviews", label: "Interviews", icon: CalendarDays },
  { path: "profile", label: "My profile", icon: UserRound },
  { path: "cvs", label: "My CVs", icon: FileText },
];
const recruiterNav = [
  { path: "dashboard", label: "Overview", icon: LayoutDashboard },
  { path: "jobs", label: "Company jobs", icon: BriefcaseBusiness },
  { path: "applications", label: "Application pipeline", icon: Users },
  { path: "interviews", label: "Interviews", icon: CalendarDays },
  { path: "company", label: "Company profile", icon: Building2 },
];
const adminNav = [
  { path: "dashboard", label: "Overview", icon: LayoutDashboard },
  { path: "users", label: "User management", icon: Users },
  { path: "companies", label: "Company verification", icon: Building2 },
  { path: "jobs", label: "Job moderation", icon: ShieldCheck },
];
function Shell({ role, children }: { role: Role; children: ReactNode }) {
  const { profile } = useDemo();
  const { session } = useAuth();
  const location = useLocation();
  const [state, setState] = useState("Ready");
  const [drawer, setDrawer] = useState(false);
  const drawerRef = useRef<HTMLDialogElement>(null);
  const menuRef = useRef<HTMLButtonElement>(null);
  const nav =
    role === "candidate"
      ? candidateNav
      : role === "admin"
        ? adminNav
        : role === "company-admin"
          ? [
              ...recruiterNav,
              { path: "members", label: "Recruiting team", icon: Users },
            ]
          : recruiterNav;
  useEffect(() => {
    setDrawer(false);
    setState("Ready");
    document.querySelector<HTMLElement>("main h1")?.focus();
    window.scrollTo(0, 0);
  }, [location.pathname]);
  useEffect(() => {
    if (drawer) drawerRef.current?.showModal();
    else if (drawerRef.current?.open) {
      drawerRef.current.close();
      menuRef.current?.focus();
    }
  }, [drawer]);
  const identity = session
    ? `${session.user.firstName} ${session.user.lastName}`
    : role === "candidate"
      ? profile.name
      : "RecruitAI user";
  const navigation = (
    <>
      <Link className="brand" to={`/${role}/dashboard`}>
        <span className="brand-mark">
          <Sparkles size={21} />
        </span>
        Recruit<span>AI</span>
      </Link>
      <div className="workspace-label">
        {role === "candidate"
          ? "YOUR NEXT CHAPTER"
          : role === "admin"
            ? "PLATFORM WORKSPACE"
            : "ATLAS TECHNOLOGIES"}
      </div>
      <nav aria-label="Main navigation">
        {nav.map((item, i) => (
          <NavLink
            className={i === 6 ? "nav-section" : ""}
            key={item.path}
            to={`/${role}/${item.path}`}
          >
            <item.icon size={19} />
            <span>{item.label}</span>
            {item.path === "recommended" && (
              <span className="nav-count">3</span>
            )}
          </NavLink>
        ))}
      </nav>
      <div className="sidebar-bottom">
        <div className="sidebar-tip">
          <span className="mini-spark">
            <Sparkles size={18} />
          </span>
          <h4>A little clarity goes a long way.</h4>
          <p>
            {role === "candidate"
              ? "Your next opportunity starts with your story."
              : "Make space for people with potential."}
          </p>
          <Link
            className="text-link"
            to={`/${role}/${role === "candidate" ? "cvs/upload" : role === "admin" ? "companies" : "jobs/new"}`}
          >
            {role === "candidate"
              ? "Update your CV"
              : role === "admin"
                ? "Review companies"
                : "Create an opportunity"}{" "}
            →
          </Link>
        </div>
        <NavLink to={`/${role}/settings`}>
          <Settings size={18} />
          Account settings
        </NavLink>
        <Link className="account" to={`/${role}/settings`}>
          <span className="avatar">
            {identity
              .split(" ")
              .slice(0, 2)
              .map((s) => s[0])
              .join("")}
          </span>
          <span>
            <strong>{identity}</strong>
            <small>{roles[role]}</small>
          </span>
          <ChevronDown size={16} />
        </Link>
      </div>
    </>
  );
  return (
    <>
      <a className="skip-link" href="#main">
        Skip to content
      </a>
      <aside className="sidebar">{navigation}</aside>
      <dialog
        aria-label="Workspace navigation"
        className="mobile-drawer"
        ref={drawerRef}
        onCancel={(e) => {
          e.preventDefault();
          setDrawer(false);
        }}
      >
        <Button
          variant="ghost"
          onClick={() => setDrawer(false)}
          aria-label="Close navigation"
        >
          <X size={22} />
        </Button>
        {navigation}
      </dialog>
      <div className="workspace">
        <header className="topbar">
          <button
            ref={menuRef}
            className="icon-button menu-toggle"
            aria-label="Open navigation"
            aria-expanded={drawer}
            onClick={() => setDrawer(true)}
          >
            <Menu size={22} />
          </button>
          <div className="breadcrumb">
            <span>{roles[role]} workspace</span>
            <span>/</span>
            <strong>
              {nav.find((n) => location.pathname.includes(`/${n.path}`))
                ?.label ?? "Account"}
            </strong>
          </div>
          <div className="top-actions">
            <span className="demo-label">
              <span />
              Visual prototype
            </span>
            <Link
              className="icon-button notification-button"
              to={`/${role}/notifications`}
              aria-label="Notifications"
            >
              <Bell size={21} />
            </Link>
            <Link
              className="avatar header-avatar"
              to={`/${role}/settings`}
              aria-label="Account settings"
            >
              {identity
                .split(" ")
                .slice(0, 2)
                .map((s) => s[0])
                .join("")}
            </Link>
          </div>
        </header>
        <main id="main" tabIndex={-1}>
          <div className="page-content">
            {state === "Ready" ? (
              children
            ) : state === "Loading" ? (
              <div
                role="status"
                aria-label="Loading preview"
                className="skeleton-layout"
              >
                <div className="skeleton title" />
                <div className="skeleton hero" />
                <div className="stats-grid">
                  {[1, 2, 3, 4].map((i) => (
                    <div className="skeleton stat" key={i} />
                  ))}
                </div>
                <p>Loading sample content…</p>
              </div>
            ) : state === "Empty" ? (
              <Card>
                <Empty
                  title="Nothing here just yet"
                  description="This is a first-use preview. Return to the sample data to explore this screen."
                  action={
                    <Button onClick={() => setState("Ready")}>
                      Show sample data
                    </Button>
                  }
                />
              </Card>
            ) : (
              <Notice danger>
                Sample content is temporarily unavailable. Your demo changes are
                still here.{" "}
                <Button variant="secondary" onClick={() => setState("Ready")}>
                  Retry
                </Button>
              </Notice>
            )}
            <footer className="page-footer">
              <span>Made for your next chapter.</span>
              <label>
                Preview screen state
                <select
                  value={state}
                  onChange={(e) => setState(e.target.value)}
                >
                  {["Ready", "Loading", "Empty", "Error"].map((s) => (
                    <option key={s}>{s}</option>
                  ))}
                </select>
              </label>
              <span>Demo data · Resets on refresh</span>
            </footer>
          </div>
        </main>
      </div>
    </>
  );
}
function RoleRoutes({ role }: { role: Role }) {
  const candidate = role === "candidate";
  const admin = role === "admin";
  return (
    <Shell role={role}>
      <Routes>
        <Route index element={<Navigate to="dashboard" replace />} />
        <Route
          path="dashboard"
          element={
            candidate ? (
              <CandidateDashboard />
            ) : (
              <WorkspaceDashboard role={role} />
            )
          }
        />
        <Route path="notifications" element={<Notifications role={role} />} />
        <Route path="settings" element={<AccountSettings role={role} />} />
        {candidate ? (
          <>
            <Route path="profile" element={<Profile />} />
            <Route path="profile/edit" element={<Profile edit />} />
            <Route path="cvs" element={<CvList />} />
            <Route path="cvs/upload" element={<CvUpload />} />
            <Route path="cvs/:id" element={<CvDetail />} />
            <Route path="cvs/:id/analysis" element={<Profile analysis />} />
            <Route
              path="recommended"
              element={<JobList mode="recommended" />}
            />
            <Route path="favorites" element={<JobList mode="favorites" />} />
            <Route path="jobs" element={<JobList />} />
            <Route path="jobs/:id/apply" element={<Apply />} />
          </>
        ) : admin ? (
          <>
            {(["users", "companies", "jobs"] as const).map((kind) => (
              <Route key={kind} path={kind}>
                <Route index element={<AdminRecords kind={kind} />} />
                <Route
                  path=":id"
                  element={<AdminRecords kind={kind} detail />}
                />
              </Route>
            ))}
          </>
        ) : (
          <>
            <Route path="company" element={<Company role={role} />} />
            <Route
              path="company/new"
              element={<Company role={role} create />}
            />
            <Route path="company/edit" element={<Company role={role} edit />} />
            <Route path="jobs" element={<ManagedJobs role={role} />} />
            <Route path="jobs/new" element={<JobEditor role={role} />} />
            <Route path="jobs/:id/edit" element={<JobEditor role={role} />} />
            <Route path="jobs/:id/matches" element={<Matches role={role} />} />
            <Route
              path="jobs/:id/matches/:candidateId"
              element={<Matches role={role} detail />}
            />
            <Route
              path="applications/:id/schedule"
              element={<Interviews role={role} edit />}
            />
            <Route
              path="interviews/:id/edit"
              element={<Interviews role={role} detail edit />}
            />
            {role === "company-admin" && (
              <>
                <Route path="members" element={<Members />} />
                <Route path="members/invite" element={<Members invite />} />
                <Route path="members/:id" element={<Members detail />} />
              </>
            )}
          </>
        )}
        {!admin && (
          <>
            <Route path="jobs/:id" element={<JobDetail role={role} />} />
            <Route path="applications" element={<Applications role={role} />} />
            <Route
              path="applications/:id"
              element={<ApplicationDetail role={role} />}
            />
            <Route path="interviews" element={<Interviews role={role} />} />
            <Route
              path="interviews/:id"
              element={<Interviews role={role} detail />}
            />
          </>
        )}
        <Route
          path="*"
          element={
            <Empty
              title="This page is unavailable"
              description="Return to your workspace to keep exploring."
              action={
                <ActionLink to={`/${role}/dashboard`}>
                  Back to overview
                </ActionLink>
              }
            />
          }
        />
      </Routes>
    </Shell>
  );
}
function AppRoutes() {
  const location = useLocation();
  const { session, restoring } = useAuth();
  useEffect(() => {
    document.querySelector<HTMLElement>("main h1")?.focus();
  }, [location.pathname]);
  if (restoring)
    return (
      <main className="standalone" role="status">
        Restoring your session…
      </main>
    );
  return (
    <Routes>
      <Route
        path="/"
        element={
          <Navigate
            to={session ? sessionDestination(session) : "/sign-in"}
            replace
          />
        }
      />
      {(
        [
          "sign-in",
          "register",
          "verify",
          "forgot-password",
          "reset-password",
        ] as const
      ).map((screen) => (
        <Route
          key={screen}
          path={`/${screen}`}
          element={<Auth key={screen} screen={screen} />}
        />
      ))}
      {(Object.keys(roles) as Role[]).map((role) => (
        <Route
          key={role}
          path={`/${role}/*`}
          element={
            <RequireSession role={role}>
              <RoleRoutes key={`${role}-${location.pathname}`} role={role} />
            </RequireSession>
          }
        />
      ))}
      <Route
        path="*"
        element={
          <div className="standalone">
            <Empty
              title="Page not found"
              action={
                <ActionLink to="/candidate/dashboard">
                  Open prototype
                </ActionLink>
              }
            />
          </div>
        }
      />
    </Routes>
  );
}
function RequireSession({
  role,
  children,
}: {
  role: Role;
  children: ReactNode;
}) {
  const { session, restoring } = useAuth();
  const location = useLocation();
  if (restoring)
    return (
      <main className="standalone" role="status">
        Restoring your session…
      </main>
    );
  if (!session || !session.user.enabled) {
    return (
      <Navigate
        to="/sign-in"
        replace
        state={{
          returnTo: location.pathname + location.search + location.hash,
        }}
      />
    );
  }
  const authenticatedRole = routeRole(session.user.role);
  if (!session.user.emailVerified)
    return (
      <Navigate
        to={`/verify?verification=enabled&role=${authenticatedRole}`}
        replace
      />
    );
  const companyAdminOnly =
    /^\/recruiter\/(company\/(new|edit)|members(?:\/.*)?)\/?$/.test(
      location.pathname,
    );
  if (authenticatedRole !== role || companyAdminOnly) {
    return (
      <main className="standalone">
        <h1 tabIndex={-1}>Access denied</h1>
        <Notice danger>This page is not available for your account.</Notice>
        <ActionLink to={`/${authenticatedRole}/dashboard`}>
          Back to overview
        </ActionLink>
      </main>
    );
  }
  return children;
}
function Toast() {
  const { toast, setToast } = useDemo();
  return toast ? (
    <div className="toast" role="status">
      <span>{toast}</span>
      <Button
        variant="ghost"
        aria-label="Dismiss notification"
        onClick={() => setToast("")}
      >
        <X size={16} />
      </Button>
    </div>
  ) : null;
}
export default function App({
  initialSession,
}: {
  initialSession?: SessionView | null;
}) {
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
      }),
  );
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider initialSession={initialSession}>
        <DemoProvider>
          <AppRoutes />
          <Toast />
        </DemoProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
