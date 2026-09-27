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
import {
  DashboardPreviewProvider,
  type DashboardPreviewState,
} from "./dashboard-preview";
import { formatMessage, messages } from "./messages";

const candidateNav = [
  { path: "dashboard", label: messages.navigation.overview, icon: LayoutDashboard },
  { path: "recommended", label: messages.navigation.recommendedJobs, icon: Sparkles },
  { path: "jobs", label: messages.navigation.exploreJobs, icon: Search },
  { path: "favorites", label: messages.navigation.savedJobs, icon: Bookmark },
  { path: "applications", label: messages.navigation.myApplications, icon: BriefcaseBusiness },
  { path: "interviews", label: messages.navigation.interviews, icon: CalendarDays },
  { path: "profile", label: messages.navigation.myProfile, icon: UserRound },
  { path: "cvs", label: messages.navigation.myCvs, icon: FileText },
];
const recruiterNav = [
  { path: "dashboard", label: messages.navigation.overview, icon: LayoutDashboard },
  { path: "jobs", label: messages.navigation.companyJobs, icon: BriefcaseBusiness },
  { path: "applications", label: messages.navigation.applicationPipeline, icon: Users },
  { path: "interviews", label: messages.navigation.interviews, icon: CalendarDays },
  { path: "company", label: messages.navigation.companyProfile, icon: Building2 },
];
const adminNav = [
  { path: "dashboard", label: messages.navigation.overview, icon: LayoutDashboard },
  { path: "users", label: messages.navigation.userManagement, icon: Users },
  { path: "companies", label: messages.navigation.companyVerification, icon: Building2 },
  { path: "jobs", label: messages.navigation.jobModeration, icon: ShieldCheck },
];
function Shell({ role, children }: { role: Role; children: ReactNode }) {
  const { profile } = useDemo();
  const { session } = useAuth();
  const location = useLocation();
  const [state, setState] = useState<DashboardPreviewState>("Ready");
  const [drawer, setDrawer] = useState(false);
  const drawerRef = useRef<HTMLDialogElement>(null);
  const menuRef = useRef<HTMLButtonElement>(null);
  const nav =
    role === "candidate"
      ? candidateNav
      : role === "admin"
        ? adminNav
        : role === "company-admin"
          ? session?.permissions.includes("MANAGE_MEMBERS") ? [
              ...recruiterNav,
              { path: "members", label: messages.navigation.recruitingTeam, icon: Users },
            ] : recruiterNav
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
  const dashboardPreview =
    role !== "admin" && /\/dashboard\/?$/.test(location.pathname);
  const previewStates: DashboardPreviewState[] = dashboardPreview
    ? [
        "Ready",
        "Loading",
        "Empty",
        "Partial data",
        "AI unavailable",
        "Error",
      ]
    : ["Ready", "Loading", "Empty", "Error"];
  const navigation = (
    <>
      <Link
        className="brand"
        to={`/${role}/dashboard`}
        aria-label={messages.shell.brand}
      >
        <span className="brand-mark">
          <Sparkles size={21} />
        </span>
        {messages.shell.brand.slice(0, -2)}
        <span>{messages.shell.brand.slice(-2)}</span>
      </Link>
      <div className="workspace-label">
        {role === "candidate"
          ? messages.shell.candidateWorkspace
          : role === "admin"
            ? messages.shell.adminWorkspace
            : messages.shell.recruiterWorkspace}
      </div>
      <nav aria-label={messages.shell.mainNavigation}>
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
          <h4>{messages.shell.clarityTitle}</h4>
          <p>
            {role === "candidate"
              ? messages.shell.candidateTip
              : messages.shell.recruiterTip}
          </p>
          <Link
            className="text-link"
            to={`/${role}/${role === "candidate" ? "cvs/upload" : role === "admin" ? "companies" : "jobs/new"}`}
          >
            {role === "candidate"
              ? messages.shell.updateCv
              : role === "admin"
                ? messages.shell.reviewCompanies
                : messages.shell.createOpportunity}{" "}
            →
          </Link>
        </div>
        <NavLink to={`/${role}/settings`}>
          <Settings size={18} />
          {messages.shell.accountSettings}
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
        {messages.shell.skipToContent}
      </a>
      <aside className="sidebar">{navigation}</aside>
      <dialog
        aria-label={messages.shell.workspaceNavigation}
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
          aria-label={messages.shell.closeNavigation}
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
            aria-label={messages.shell.openNavigation}
            aria-expanded={drawer}
            onClick={() => setDrawer(true)}
          >
            <Menu size={22} />
          </button>
          <div className="breadcrumb">
            <span>{formatMessage(messages.shell.workspace, { role: roles[role] })}</span>
            <span>/</span>
            <strong>
              {nav.find((n) => location.pathname.includes(`/${n.path}`))
                ?.label ?? messages.common.account}
            </strong>
          </div>
          <div className="top-actions">
            <span className="demo-label">
              <span />
              {messages.shell.visualPrototype}
            </span>
            <Link
              className="icon-button notification-button"
              to={`/${role}/notifications`}
              aria-label={messages.shell.notifications}
            >
              <Bell size={21} />
            </Link>
            <Link
              className="avatar header-avatar"
              to={`/${role}/settings`}
              aria-label={messages.shell.accountSettings}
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
            {state === "Ready" ||
            (dashboardPreview &&
              ["Empty", "Partial data", "AI unavailable"].includes(state)) ? (
              <DashboardPreviewProvider state={state}>
                {children}
              </DashboardPreviewProvider>
            ) : state === "Loading" ? (
              <div
                role="status"
                aria-label={messages.shell.loadingPreview}
                className="skeleton-layout"
              >
                <div className="skeleton title" />
                <div className="skeleton hero" />
                <div className="stats-grid">
                  {[1, 2, 3, 4].map((i) => (
                    <div className="skeleton stat" key={i} />
                  ))}
                </div>
                <p>{messages.shell.loadingSample}</p>
              </div>
            ) : state === "Empty" ? (
              <Card>
                <Empty
                  title={messages.shell.emptyPreviewTitle}
                  description={messages.shell.emptyPreviewDescription}
                  action={
                    <Button onClick={() => setState("Ready")}>
                      {messages.shell.showSampleData}
                    </Button>
                  }
                />
              </Card>
            ) : (
              <Notice danger>
                {messages.shell.previewUnavailable}{" "}
                <Button variant="secondary" onClick={() => setState("Ready")}>
                  {messages.common.retry}
                </Button>
              </Notice>
            )}
            <footer className="page-footer">
              <span>{messages.shell.footer}</span>
              <label>
                {messages.shell.previewState}
                <select
                  value={state}
                  onChange={(e) =>
                    setState(e.target.value as DashboardPreviewState)
                  }
                >
                  {previewStates.map((s) => (
                    <option key={s}>{s}</option>
                  ))}
                </select>
              </label>
              <span>{messages.shell.demoReset}</span>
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
              element={
                role === "company-admin" ? (
                  <Company role={role} create />
                ) : (
                  <Navigate to={`/${role}/company`} replace />
                )
              }
            />
            <Route
              path="company/edit"
              element={
                role === "company-admin" ? (
                  <Company role={role} edit />
                ) : (
                  <Navigate to={`/${role}/company`} replace />
                )
              }
            />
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
              title={messages.shell.inaccessibleTitle}
              description={messages.shell.inaccessibleDescription}
              action={
                <ActionLink to={`/${role}/dashboard`}>
                  {messages.common.backToOverview}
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
        {messages.shell.restoringSession}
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
              title={messages.shell.pageNotFound}
              action={
                <ActionLink to="/candidate/dashboard">
                  {messages.shell.openPrototype}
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
        {messages.shell.restoringSession}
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
  const permissions = new Set(session.permissions);
  const companyCreate = /^\/company-admin\/company\/new\/?$/.test(location.pathname);
  const companyEdit = /^\/(?:recruiter|company-admin)\/company\/edit\/?$/.test(location.pathname);
  const companyProfile = /^\/(?:recruiter|company-admin)\/company\/?$/.test(location.pathname);
  const memberManagement = /^\/company-admin\/members(?:\/.*)?\/?$/.test(location.pathname);
  const recruiterAdminPath = /^\/recruiter\/(company\/(new|edit)|members(?:\/.*)?)\/?$/.test(location.pathname);
  if (authenticatedRole === "company-admin" && session.setupRequired && companyProfile) {
    return <Navigate to="/company-admin/company/new" replace />;
  }
  const companyPermissionDenied =
    (companyCreate && (!session.setupRequired || !permissions.has("CREATE_COMPANY"))) ||
    (companyEdit && !permissions.has("EDIT_COMPANY")) ||
    (memberManagement && !permissions.has("MANAGE_MEMBERS")) ||
    (companyProfile && (!session.membership || !session.membership.active));
  if (authenticatedRole !== role || recruiterAdminPath || companyPermissionDenied) {
    return (
      <main className="standalone">
        <h1 tabIndex={-1}>{messages.shell.accessDenied}</h1>
        <Notice danger>{messages.shell.accountUnavailable}</Notice>
        <ActionLink to={`/${authenticatedRole}/dashboard`}>
          {messages.common.backToOverview}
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
        aria-label={messages.common.dismissNotification}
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
