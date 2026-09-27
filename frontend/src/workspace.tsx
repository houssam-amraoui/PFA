import { useState } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { z } from "zod";
import {
  ArrowRight,
  Plus,
  Users,
  BriefcaseBusiness,
  CalendarDays,
  Bell,
  Building2,
  FileText,
} from "lucide-react";
import { type Role } from "./data";
import { useDemo } from "./store";
import { useAuth } from "./auth-session";
import { ApiError } from "./auth-api";
import {
  companyApi,
  companyQueryKey,
  invitationsQueryKey,
  membersQueryKey,
  type CompanyInput,
  type CompanyView,
  type InvitationStatus,
  type MembershipRole,
} from "./company-api";
import { MatchScoreSummary } from "./jobs";
import {
  companyJobsQueryKey,
  jobApi,
  jobDetailQueryKey,
  type JobStatus as ApiJobStatus,
} from "./job-api";
import {
  matchingApi,
  matchingKeys,
  shouldPollMatching,
  type CandidateMatchFilters,
  type MatchScore,
} from "./matching-api";
import {
  ActionLink,
  Badge,
  Button,
  Card,
  EditorForm,
  Empty,
  Modal,
  Notice,
  PageHeader,
  Pagination,
  Score,
  SearchInput,
  SectionHeading,
  Skills,
} from "./ui";
import { useDashboardPreview } from "./dashboard-preview";
import { dashboardApi, dashboardKeys } from "./dashboard-api";
import {
  adminApi,
  adminKeys,
  type AdminCompany,
  type AdminJob,
  type AdminUser,
} from "./admin-api";
import {
  adminCompanies,
  adminUsers,
  type VerificationStatus as PrototypeVerificationStatus,
} from "./admin-data";
import { formatMessage, messages } from "./messages";

function dashboardEnumLabel(value: string) {
  return value
    .replaceAll("_", " ")
    .toLowerCase()
    .replace(/^./, (letter) => letter.toUpperCase());
}

function dashboardInterviewTime(value: string, timeZone: string) {
  const instant = new Date(value);
  try {
    return new Intl.DateTimeFormat("en-GB", {
      day: "numeric",
      month: "long",
      hour: "2-digit",
      minute: "2-digit",
      hour12: false,
      timeZone,
    }).format(instant);
  } catch {
    return "Schedule unavailable";
  }
}

export function WorkspaceDashboard({ role }: { role: Role }) {
  const { session } = useAuth();
  const preview = useDashboardPreview();
  const admin = role === "admin";
  const companyId = session?.membership?.companyId;
  const adminDashboard = useQuery({
    queryKey: adminKeys.dashboard,
    queryFn: adminApi.dashboard,
    enabled: admin,
  });
  const companyDashboard = useQuery({
    queryKey: dashboardKeys.company(companyId ?? "unavailable"),
    queryFn: () => dashboardApi.company(companyId!),
    enabled: !admin && Boolean(companyId && session?.membership?.active),
  });

  if (admin) {
    if (adminDashboard.isPending)
      return <p role="status">Loading platform overview…</p>;
    if (adminDashboard.isError) {
      const forbidden = adminDashboard.error instanceof ApiError && adminDashboard.error.status === 403;
      return (
        <Notice danger>
          {forbidden
            ? "You do not have permission to view platform administration."
            : "The platform overview could not be loaded."}{" "}
          {!forbidden && <Button variant="secondary" onClick={() => void adminDashboard.refetch()}>Retry</Button>}
        </Notice>
      );
    }
    const counts = adminDashboard.data;
    return (
      <>
        <PageHeader
          title="A clear view of your platform."
          subtitle="Review activity, support your community, and keep opportunities trustworthy."
        />
        <div className="stats-grid">
          {[
            { name: "Platform users", value: counts.users.total, path: "users", icon: Users },
            { name: "Companies", value: counts.companies.total, path: "companies", icon: Building2 },
            { name: "Jobs", value: counts.jobs.total, path: "jobs", icon: BriefcaseBusiness },
          ].map((metric) => (
            <Link className="card stat" to={`/admin/${metric.path}`} key={metric.name}>
              <div><span>{metric.name}</span><metric.icon size={20} /></div>
              <strong>{metric.value}</strong>
              <small>Current platform snapshot</small>
            </Link>
          ))}
          <Card className="stat">
            <div><span>Applications</span><FileText size={20} /></div>
            <strong>{counts.applications.total}</strong>
            <small>Current platform snapshot</small>
          </Card>
        </div>
        <div className="detail-grid">
          <div>
            <SectionHeading title="Needs your attention" to="/admin/companies" />
            <Card className="flush">
              {[
                { title: `${counts.companies.byVerification.PENDING ?? 0} pending companies`, meta: "Company verification queue", path: "companies?status=Pending" },
                { title: `${counts.jobs.byStatus.PUBLISHED ?? 0} published jobs`, meta: "Job moderation overview", path: "jobs?status=Published" },
                { title: `${counts.users.disabled} disabled users`, meta: "User account overview", path: "users?status=Disabled" },
              ].map((item) => (
                <Link className="activity-row" key={item.title} to={`/admin/${item.path}`}>
                  <span className="file-icon"><BriefcaseBusiness size={20} /></span>
                  <div className="grow"><strong>{item.title}</strong><span className="muted">{item.meta}</span></div>
                  <ArrowRight size={18} />
                </Link>
              ))}
            </Card>
          </div>
          <Card className="interview-card">
            <span className="eyebrow">COMMUNITY FIRST</span>
            <h2>Trust starts with the details.</h2>
            <p>Review company information and job content to help candidates explore with confidence.</p>
            <ActionLink secondary to="/admin/companies">Review companies<ArrowRight size={16} /></ActionLink>
          </Card>
        </div>
      </>
    );
  }

  const firstName = session?.user.firstName ?? "there";
  if (session?.setupRequired)
    return (
      <>
        <PageHeader
          title={`Good people build great things, ${firstName}.`}
          subtitle="Create your company workspace to start recruiting."
        />
        <Card>
          <Empty
            title="Your company workspace needs one more step"
            description="Create the company profile before adding jobs or reviewing applicants."
            action={<ActionLink to="/company-admin/company/new">Create company</ActionLink>}
          />
        </Card>
      </>
    );
  if (!companyId || !session?.membership?.active)
    return (
      <>
        <PageHeader
          title={`Good people build great things, ${firstName}.`}
          subtitle="Your company workspace is currently unavailable."
        />
        <Empty
          title="Company dashboard unavailable"
          description="An active company membership is required to view company summaries."
        />
      </>
    );
  if (companyDashboard.isPending)
    return (
      <>
        <PageHeader
          title={`Good people build great things, ${firstName}.`}
          subtitle="Your company activity is on its way."
        />
        <div role="status" aria-label="Loading dashboard" className="skeleton-layout">
          <div className="stats-grid">
            {[1, 2, 3, 4].map((item) => <div className="skeleton stat" key={item} />)}
          </div>
          <div className="skeleton hero" />
          <p>Loading your company dashboard…</p>
        </div>
      </>
    );
  if (companyDashboard.isError) {
    const inaccessible = companyDashboard.error instanceof ApiError && companyDashboard.error.status === 404;
    return (
      <>
        <PageHeader
          title={`Good people build great things, ${firstName}.`}
          subtitle="Your company activity is currently unavailable."
        />
        <Notice danger>
          {inaccessible
            ? "This company dashboard does not exist or is not available for your account."
            : "The company dashboard could not be loaded."}{" "}
          {!inaccessible && <Button variant="secondary" onClick={() => void companyDashboard.refetch()}>Retry</Button>}
        </Notice>
      </>
    );
  }

  const data = companyDashboard.data;
  const empty = preview === "Empty" || (
    data.jobs.total === 0 &&
    data.applications.total === 0 &&
    data.interviews.upcomingCount === 0 &&
    data.unreadNotificationCount === 0
  );
  const partial = preview === "Partial data";
  const aiUnavailable = preview === "AI unavailable" || data.jobs.recent.some(
    (job) => job.readiness.embedding === "FAILED" || job.readiness.matching === "FAILED",
  );
  if (empty)
    return (
      <>
        <PageHeader
          title={`Good people build great things, ${firstName}.`}
          subtitle={`Here’s what’s happening at ${data.company.name} today.`}
        />
        <Card>
          <Empty
            title="Your company dashboard is ready"
            description="Create a job to start tracking applications, interviews, and team notifications in one place."
            action={<ActionLink to={`/${role}/jobs/new`}>Create your first job</ActionLink>}
          />
        </Card>
      </>
    );
  const metrics = [
    {
      name: "Open opportunities",
      value: String(data.jobs.byStatus.PUBLISHED),
      path: "jobs",
      icon: BriefcaseBusiness,
      hint: "Published in your company workspace",
    },
    {
      name: "Applications",
      value: String(data.applications.total),
      path: "applications",
      icon: Users,
      hint: data.applications.newCount
        ? `${data.applications.newCount} new application${data.applications.newCount === 1 ? "" : "s"}`
        : "In your company workspace",
    },
    {
      name: "Upcoming interviews",
      value: String(data.interviews.upcomingCount),
      path: "interviews",
      icon: CalendarDays,
      hint: "In your company workspace",
    },
    {
      name: "Unread notifications",
      value: String(data.unreadNotificationCount),
      path: "notifications",
      icon: Bell,
      hint: "In your company workspace",
    },
  ];
  const recentActivity = [
    ...data.jobs.recent.slice(0, 2).map((job) => ({
      id: `job-${job.id}`,
      title: job.title,
      meta: `${dashboardEnumLabel(job.status)} · ${job.applicationCount} application${job.applicationCount === 1 ? "" : "s"}`,
      path: `jobs/${job.id}`,
      icon: BriefcaseBusiness,
    })),
    ...data.applications.recent.slice(0, 3).map((application) => ({
      id: `application-${application.id}`,
      title: application.candidate.displayName,
      meta: `${dashboardEnumLabel(application.currentStatus)} · ${application.job.title}`,
      path: `applications/${application.id}`,
      icon: Users,
    })),
  ].slice(0, 5);
  const nextInterview = data.interviews.upcoming[0];
  return (
    <>
      <PageHeader
        title={`Good people build great things, ${firstName}.`}
        subtitle={`Here’s what’s happening at ${data.company.name} today.`}
        action={<ActionLink to={`/${role}/jobs/new`}><Plus size={18} />Create job</ActionLink>}
      />
      {partial && (
        <Notice>
          Recent application activity could not be loaded. Job, interview, and
          notification summaries remain available.
        </Notice>
      )}
      {aiUnavailable && (
        <Notice>
          AI-assisted candidate matching is temporarily unavailable. Job,
          application, interview, and notification workflows remain available.
        </Notice>
      )}
      <div className="stats-grid">
          {metrics.map((m) => (
          <Link className="card stat" to={`/${role}/${m.path}`} key={m.name}>
            <div>
              <span>{m.name}</span>
              <m.icon size={20} />
            </div>
            <strong>{m.value}</strong>
            <small>{m.hint}</small>
          </Link>
        ))}
      </div>
      <div className="detail-grid">
        <div>
          <SectionHeading
            title="Your hiring, at a glance"
            to={`/${role}/jobs`}
          />
          <Card className="flush">
            {partial ? (
              <Empty
                title="Recent hiring activity is unavailable"
                description="The rest of your company dashboard remains available."
                action={<ActionLink to={`/${role}/applications`}>Open application pipeline</ActionLink>}
              />
            ) : recentActivity.length ? recentActivity.map((item) => (
              <Link
                className="activity-row"
                key={item.id}
                to={`/${role}/${item.path}`}
              >
                <span className="file-icon">
                  <item.icon size={20} />
                </span>
                <div className="grow">
                  <strong>{item.title}</strong>
                  <span className="muted">{item.meta}</span>
                </div>
                <ArrowRight size={18} />
              </Link>
            )) : <Empty title="No recent hiring activity" description="New jobs and applications will appear here." />}
          </Card>
        </div>
        <Card className="interview-card">
          <span className="eyebrow">
            UP NEXT
          </span>
          <h2>Meet your next teammate.</h2>
          <p>
            {nextInterview
              ? `${nextInterview.candidate.displayName} · ${nextInterview.job.title}\n${dashboardInterviewTime(nextInterview.scheduledAt, nextInterview.timeZone)} · ${nextInterview.timeZone}`
              : "No interviews are scheduled yet."}
          </p>
          <ActionLink
            secondary
            to={`/${role}/${nextInterview ? `interviews/${nextInterview.id}` : "interviews"}`}
          >
            {nextInterview ? "View interview" : "View interviews"}
            <ArrowRight size={16} />
          </ActionLink>
        </Card>
      </div>
    </>
  );
}
export function Company({
  role,
  edit = false,
  create = false,
}: {
  role: Role;
  edit?: boolean;
  create?: boolean;
}) {
  const { notify } = useDemo();
  const { session, refreshSession } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const companyId = session?.membership?.companyId;
  const permissions = session?.permissions ?? [];
  const companyQuery = useQuery({
    queryKey: companyQueryKey(companyId ?? "unavailable"),
    queryFn: () => companyApi.get(companyId!),
    enabled: !create && Boolean(companyId),
  });
  const createCompany = useMutation({ mutationFn: companyApi.create, retry: false });
  const updateCompany = useMutation({
    mutationFn: (input: CompanyInput & { version: number }) =>
      companyApi.update(companyId!, input),
    retry: false,
  });
  const [formError, setFormError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const company = companyQuery.data;
  const status = company?.verificationStatus ?? "PENDING";
  const canEdit = Boolean(company?.capabilities.canEdit && permissions.includes("EDIT_COMPANY"));
  const canManageMembers = Boolean(
    company?.capabilities.canManageMembers && permissions.includes("MANAGE_MEMBERS"),
  );
  const verificationMessage =
    status === "VERIFIED"
      ? "Your company is verified. Published opportunities can be shown to candidates."
      : status === "REJECTED"
        ? company?.verificationReason ||
          "Review the company details and update anything that needs clarification."
        : "Verification is pending. You can keep your profile current and prepare draft jobs while it is reviewed.";
  const statusLabel = status[0] + status.slice(1).toLowerCase();

  if (!create && !companyId)
    return <Empty title="Company unavailable" description="An active company membership is required." />;
  if (!create && companyQuery.isPending)
    return (
      <>
        <PageHeader title={edit ? "Edit company profile" : "Company profile"} subtitle="A place for your story, your people, and your opportunities." />
        <Card><p role="status">Loading company profile…</p></Card>
      </>
    );
  if (!create && companyQuery.isError) {
    const unavailable = companyQuery.error instanceof ApiError && [403, 404].includes(companyQuery.error.status);
    return (
      <>
        <PageHeader title={edit ? "Edit company profile" : "Company profile"} subtitle="A place for your story, your people, and your opportunities." />
        <Notice danger>
          {unavailable ? "This company profile is unavailable for your account." : "The company profile could not be loaded."}{" "}
          {!unavailable && <Button variant="secondary" onClick={() => void companyQuery.refetch()}>Retry</Button>}
        </Notice>
      </>
    );
  }

  const fields = [
    { name: "name", label: "Company name", required: true, rule: z.string().trim().min(1, "Company name is required.").max(200, "Use at most 200 characters.") },
    { name: "industry", label: "Industry", rule: z.string().trim().max(200, "Use at most 200 characters.") },
    { name: "city", label: "City", rule: z.string().trim().max(100, "Use at most 100 characters.") },
    { name: "country", label: "Country", help: "Use the two-letter country code, for example MA.", rule: z.string().trim().refine((value) => !value || /^[A-Za-z]{2}$/.test(value), "Use a two-letter country code.") },
    { name: "website", label: "Website", type: "url", rule: z.string().trim().max(2048, "Use at most 2048 characters.").refine((value) => {
      if (!value) return true;
      try { const url = new URL(value); return ["http:", "https:"].includes(url.protocol) && !url.username && !url.password; } catch { return false; }
    }, "Enter a valid HTTP(S) website.") },
    { name: "description", label: "About your company", type: "textarea", rule: z.string().trim().max(10000, "Use at most 10000 characters.") },
  ].map((field) => ({
    ...field,
    value: create ? "" : String(company?.[field.name as keyof CompanyView] ?? ""),
  }));

  const submit = async (values: Record<string, string>) => {
    setFormError("");
    setFieldErrors({});
    const optional = (value: string) => value.trim() || null;
    const input: CompanyInput = {
      name: values.name.trim(),
      industry: optional(values.industry),
      city: optional(values.city),
      country: values.country.trim() ? values.country.trim().toUpperCase() : null,
      website: optional(values.website),
      description: optional(values.description),
    };
    try {
      const saved = create
        ? await createCompany.mutateAsync(input)
        : await updateCompany.mutateAsync({ ...input, version: company!.version });
      queryClient.setQueryData(companyQueryKey(saved.id), saved);
      if (create) await refreshSession();
      notify(create ? "Company created and awaiting verification." : "Company profile saved.");
      navigate(`/${role}/company`);
    } catch (error) {
      if (create && !(error instanceof ApiError)) {
        try {
          const refreshed = await refreshSession();
          if (refreshed.membership) {
            await queryClient.invalidateQueries({ queryKey: companyQueryKey(refreshed.membership.companyId) });
            navigate(`/${role}/company`);
            return;
          }
        } catch {
          // Keep the entered values and explain how to reconcile the uncertain POST.
        }
      }
      if (error instanceof ApiError) {
        setFieldErrors(Object.fromEntries(error.fieldErrors.map((item) => [item.field, item.message])));
        if (error.code === "VERSION_CONFLICT") {
          await queryClient.invalidateQueries({ queryKey: companyQueryKey(companyId!) });
          setFormError("The company changed elsewhere. Review the refreshed profile before saving again.");
        } else setFormError(error.message);
      } else {
        setFormError(create
          ? "The creation result is uncertain. Check your company profile before trying again."
          : "The company profile could not be saved. Please try again.");
      }
    }
  };
  return (
    <>
      <PageHeader
        title={
          create
            ? "Introduce your company"
            : edit
              ? "Edit company profile"
              : company?.name ?? "Company profile"
        }
        subtitle="A place for your story, your people, and your opportunities."
        action={
          !edit &&
          !create &&
          canEdit && (
            <ActionLink to={`/${role}/company/edit`}>Edit company</ActionLink>
          )
        }
      />
      {edit || create ? (
        <Card className="form-card">
          <EditorForm
            key={create ? "create-company" : `company-${company?.version}`}
            fields={fields}
            cancelTo={`/${role}/company`}
            submit={create ? "Create company" : "Save company"}
            onSave={submit}
            submissionError={formError}
            fieldErrors={fieldErrors}
            submitting={createCompany.isPending || updateCompany.isPending}
            validate={(values, context) => {
              if (values.city.trim() && !values.country.trim()) context.addIssue({ code: "custom", path: ["country"], message: "Country is required when a city is provided." });
            }}
          />
        </Card>
      ) : (
        <div className="detail-grid">
          <Card>
            <div className="company-logo large">{company!.name.split(" ").slice(0, 2).map((part) => part[0]).join("")}</div>
            <h2>Building better, together.</h2>
            <p>{company!.description || "Company description not provided"}</p>
            <h3>Our industry</h3>
            <p>{company!.industry || "Industry not provided"}</p>
            <h3>Where we work</h3>
            <p>
              {[company!.city, company!.country].filter(Boolean).join(", ") ||
                "Location not provided"}
            </p>
            <h3>Website</h3>
            <p>{company!.website || "Website not provided"}</p>
            <ActionLink secondary to={`/${role}/jobs`}>
              View company jobs
            </ActionLink>
          </Card>
          <Card>
            <h3>Company verification</h3>
            <Badge>{statusLabel}</Badge>
            <p>{verificationMessage}</p>
            {canManageMembers && (
              <ActionLink secondary to={`/${role}/members`}>
                Manage recruiting team
              </ActionLink>
            )}
          </Card>
        </div>
      )}
    </>
  );
}
export function ManagedJobs({ role }: { role: Role }) {
  const { session } = useAuth();
  const [parameters, setParameters] = useSearchParams();
  const companyId = session?.membership?.companyId;
  const query = parameters.get("q") ?? "";
  const status = parameters.get("status") ?? "All statuses";
  const suppliedPage = Number(parameters.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const statuses: Record<string, ApiJobStatus> = {
    Draft: "DRAFT",
    Published: "PUBLISHED",
    Closed: "CLOSED",
    Archived: "ARCHIVED",
  };
  const filters = {
    q: query.trim() || undefined,
    status: statuses[status] ? [statuses[status]] : undefined,
    sort: "createdAt,desc" as const,
    page: page - 1,
    size: 3,
  };
  const jobsQuery = useQuery({
    queryKey: companyJobsQueryKey(companyId ?? "unavailable", filters),
    queryFn: () => jobApi.companyJobs(companyId!, filters),
    enabled: Boolean(companyId),
  });
  const update = (name: string, value: string) => {
    const next = new URLSearchParams(parameters);
    if (!value || value.startsWith("All ")) next.delete(name);
    else next.set(name, value);
    next.delete("page");
    setParameters(next);
  };
  if (!companyId)
    return <Empty title="Company jobs unavailable" description="An active company membership is required." />;
  return (
    <>
      <PageHeader
        title="Your opportunities"
        subtitle="Find the right people for the work that matters."
        action={
          <ActionLink to={`/${role}/jobs/new`}>
            <Plus size={18} />
            Create job
          </ActionLink>
        }
      />
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={(value) => update("q", value)}
          placeholder="Search company jobs"
        />
        <label>
          Status
          <select
            value={status}
            onChange={(event) => update("status", event.target.value)}
          >
            {["All statuses", "Draft", "Published", "Closed", "Archived"].map(
              (s) => (
                <option key={s}>{s}</option>
              ),
            )}
          </select>
        </label>
      </div>
      {jobsQuery.isPending ? (
        <Card><p role="status">Loading company jobs…</p></Card>
      ) : jobsQuery.isError ? (
        <Notice danger>
          Company jobs could not be loaded. <Button variant="secondary" onClick={() => void jobsQuery.refetch()}>Retry</Button>
        </Notice>
      ) : <Card className="flush">
        <div
          className="table-scroll"
          tabIndex={0}
          role="region"
          aria-label={messages.tables.companyJobs}
        >
          <table>
            <caption>Company job listings</caption>
            <thead>
              <tr>
                <th>Job title</th>
                <th>Location</th>
                <th>Status</th>
                <th>Deadline</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {jobsQuery.data.items.map((job) => (
                <tr key={job.id}>
                  <td>
                    <Link to={`/${role}/jobs/${job.id}`}>
                      <strong>{job.title}</strong>
                    </Link>
                    <small>{job.contractType?.replaceAll("_", " ").toLowerCase() ?? "Not specified"}</small>
                  </td>
                  <td>
                    {job.city ?? "Location flexible"}
                    <small>{job.workMode?.toLowerCase() ?? "Not specified"}</small>
                  </td>
                  <td>
                    <Badge>{job.status[0] + job.status.slice(1).toLowerCase()}</Badge>
                  </td>
                  <td>{job.applicationDeadline ? formatDate(job.applicationDeadline) : "Not set"}</td>
                  <td>
                    <Link className="text-link" to={`/${role}/jobs/${job.id}`}>
                      Manage
                      <ArrowRight size={16} />
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {!jobsQuery.data.items.length && <Empty />}
      </Card>}
      {jobsQuery.data && (
        <Pagination
          page={page}
          total={jobsQuery.data.totalElements}
          onChange={(nextPage) => {
            const next = new URLSearchParams(parameters);
            if (nextPage === 1) next.delete("page");
            else next.set("page", String(nextPage));
            setParameters(next);
          }}
        />
      )}
    </>
  );
}
export function Matches({
  role,
  detail = false,
}: {
  role: Role;
  detail?: boolean;
}) {
  const { id, candidateId } = useParams();
  const [parameters, setParameters] = useSearchParams();
  const [downloadError, setDownloadError] = useState("");
  const query = parameters.get("q") ?? "";
  const min = parameters.get("minScore") ?? "0";
  const location = parameters.get("city") ?? "All locations";
  const experience = parameters.get("minExperience") ?? "0";
  const education = parameters.get("educationLevel") ?? "All education levels";
  const applicationStatus = parameters.get("applicationStatus") ?? "All application statuses";
  const sort = parameters.get("sort") ?? "Best match";
  const suppliedPage = Number(parameters.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const filters: CandidateMatchFilters = {
    minScore: Number(min) || undefined,
    city: location === "All locations" ? undefined : location,
    minExperience: Number(experience) || undefined,
    educationLevel: education === "All education levels" ? undefined : [education === "Bachelor" ? "BACHELOR" : "MASTER"],
    applicationStatus: applicationStatus === "All application statuses" ? undefined : [applicationStatus === "None" ? "NONE" : applicationStatus === "Under review" ? "UNDER_REVIEW" : "INTERVIEW"],
    sort: sort === "Experience" ? "totalExperienceYears,desc" : sort === "Candidate name" ? "displayName,asc" : "totalScore,desc",
    page: page - 1,
    size: 3,
  };
  const jobQuery = useQuery({
    queryKey: jobDetailQueryKey(id ?? "unavailable"),
    queryFn: () => jobApi.detail(id!),
    enabled: Boolean(id),
  });
  const ranking = useQuery({
    queryKey: matchingKeys.candidateMatches(id ?? "unavailable", filters),
    queryFn: () => matchingApi.candidateMatches(id!, filters),
    enabled: Boolean(id && !detail),
    refetchInterval: (queryResult) => shouldPollMatching(queryResult.state.data?.readiness),
  });
  const detailQuery = useQuery({
    queryKey: matchingKeys.candidateMatchDetail(id ?? "unavailable", candidateId ?? "unavailable"),
    queryFn: () => matchingApi.candidateMatchDetail(id!, candidateId!),
    enabled: Boolean(id && candidateId && detail),
    refetchInterval: (queryResult) => {
      const state = queryResult.state.data?.match.state;
      return state === "PENDING" || state === "PROCESSING" ? 3000 : false;
    },
  });
  const download = useMutation({
    mutationFn: async ({ cvId, applicationId }: { cvId: string; applicationId: string }) =>
      matchingApi.downloadSubmittedCv(cvId, applicationId),
    onSuccess: (blob) => {
      setDownloadError("");
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = "submitted-cv";
      anchor.click();
      URL.revokeObjectURL(url);
    },
    onError: (error) => setDownloadError(error instanceof ApiError ? error.message : "The submitted CV could not be downloaded."),
  });
  const update = (name: string, value: string) => {
    const next = new URLSearchParams(parameters);
    if (!value || value === "0" || value.startsWith("All ") || (name === "sort" && value === "Best match")) next.delete(name);
    else next.set(name, value);
    next.delete("page");
    setParameters(next);
  };
  const hasFilters = Boolean(query) || min !== "0" || experience !== "0" || location !== "All locations" || education !== "All education levels" || applicationStatus !== "All application statuses" || sort !== "Best match";
  const clearFilters = () => setParameters({});

  if (detail) {
    if (detailQuery.isPending || jobQuery.isPending) return <><PageHeader title="Candidate match" subtitle="Review the candidate’s professional fit for this opportunity." /><Card><p role="status">Loading candidate match…</p></Card></>;
    if (detailQuery.isError || !detailQuery.data) {
      const missing = detailQuery.error instanceof ApiError && detailQuery.error.status === 404;
      return missing ? <Empty title="Match unavailable" description="This candidate is no longer available for discovery." /> : <Notice danger>Candidate match details could not be loaded. <Button variant="secondary" onClick={() => void detailQuery.refetch()}>Retry</Button></Notice>;
    }
    const result = detailQuery.data;
    const professional = result.candidate.professional;
    const score = result.match.score;
    const components = score ? matchComponentDetails(score) : [];
    const cvAccess = result.cvAccess;
    return (
      <>
        <PageHeader title={result.candidate.displayName} subtitle={`${professional.headline ?? "Professional profile"} · ${result.candidate.city ?? "Location not shared"} · ${professional.totalExperienceYears ?? "Unspecified"} years experience`} action={<ActionLink secondary to={`/${role}/jobs/${id}/matches`}>All matches</ActionLink>} />
        <div className="detail-grid">
          <div className="stack">
            <Card>
              <h2>Candidate profile</h2>
              <p>{professional.summary ?? "No professional summary provided."}</p>
              <Skills items={professional.skills.map((skill) => skill.name)} />
              <h3>Experience</h3>
              {professional.experiences.length ? professional.experiences.map((experienceItem) => <p key={experienceItem.id}>{experienceItem.jobTitle} · {experienceItem.companyName} · {experienceItem.startDate}–{experienceItem.current ? "Present" : experienceItem.endDate ?? "Not specified"}</p>) : <p className="muted">No experience details provided.</p>}
              <h3>Education</h3>
              {professional.education.length ? professional.education.map((educationItem) => <p key={educationItem.id}>{educationItem.degree} · {educationItem.institution}</p>) : <p className="muted">No education details provided.</p>}
              <h3>Certifications</h3>
              {professional.certifications.length ? professional.certifications.map((certification) => <p key={certification.id}>{certification.name}{certification.issuer ? ` · ${certification.issuer}` : ""}</p>) : <p className="muted">No certifications provided.</p>}
              <h3>Languages</h3>
              <p>{professional.languages.length ? professional.languages.map((language) => `${language.name} (${sentenceCase(language.level)})`).join(" · ") : "No languages provided."}</p>
            </Card>
            {score ? <MatchScoreSummary score={score.totalScore} components={components.map((component) => component.score ?? 0)} componentDetails={components} explanation={score.explanation} matchedSkills={score.matchedSkills.map((skill) => skill.name)} missingRequiredSkills={score.missingRequiredSkills.map((skill) => skill.name)} missingOptionalSkills={score.missingOptionalSkills.map((skill) => skill.name)} calculatedAt={score.calculatedAt} stale={score.stale} /> : <Notice>The candidate profile is available, but its match score is still being prepared.</Notice>}
          </div>
          <Card>
            <h3>Continue the conversation</h3>
            {result.latestApplication && <ActionLink to={`/${role}/applications/${result.latestApplication.id}`}>View application</ActionLink>}
            {cvAccess.canDownload && cvAccess.cvId && cvAccess.applicationId ? (
              <div className="stack">
                {downloadError && <Notice danger>{downloadError}</Notice>}
                <Button variant="secondary" disabled={download.isPending} onClick={() => download.mutate({ cvId: cvAccess.cvId!, applicationId: cvAccess.applicationId! })}><FileText size={16} />{download.isPending ? "Downloading submitted CV…" : "Download submitted CV"}</Button>
                <p className="caption muted">Access is authorized by this candidate’s application. This is the exact submitted CV and may differ from the analyzed source used for the match score.</p>
              </div>
            ) : <p>CV access is unavailable because this candidate has not submitted an application for this job. Match provenance alone does not grant document access.</p>}
          </Card>
        </div>
      </>
    );
  }

  const rows = (ranking.data?.items ?? []).filter((item) => !query.trim() || `${item.candidate.displayName} ${item.candidate.headline ?? ""}`.toLowerCase().includes(query.trim().toLowerCase()));
  const jobTitle = jobQuery.data?.title ?? "this opportunity";
  return (
    <>
      <PageHeader
        title="People with potential"
        subtitle={`Ranked candidate matches for ${jobTitle}.`}
      />
      {ranking.data && ["PENDING", "PROCESSING"].includes(ranking.data.readiness.matching) && <Notice>Candidate rankings are refreshing. Existing stored scores remain visible and stale scores are labeled.</Notice>}
      {ranking.data?.readiness.matching === "FAILED" && <Notice danger>Match updates are temporarily unavailable. Stored scores remain visible where available. <Button variant="secondary" onClick={() => void ranking.refetch()}>Retry</Button></Notice>}
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={(value) => update("q", value)}
          placeholder="Search candidates"
        />
        <label>
          Minimum match
          <select value={min} onChange={(e) => update("minScore", e.target.value)}>
            <option value="0">All matches</option>
            <option value="85">85% or higher</option>
            <option value="90">90% or higher</option>
          </select>
        </label>
        <label>
          Location
          <select
            value={location}
            onChange={(e) => update("city", e.target.value)}
          >
            <option>All locations</option>
            <option>Casablanca</option>
            <option>Rabat</option>
          </select>
        </label>
        <label>
          Minimum experience
          <select value={experience} onChange={(e) => update("minExperience", e.target.value)}>
            <option value="0">Any experience</option>
            <option value="2">2+ years</option>
            <option value="3">3+ years</option>
          </select>
        </label>
        <label>
          Education
          <select value={education} onChange={(e) => update("educationLevel", e.target.value)}>
            <option>All education levels</option>
            <option>Bachelor</option>
            <option>Master</option>
          </select>
        </label>
        <label>
          Application status
          <select
            value={applicationStatus}
            onChange={(e) => update("applicationStatus", e.target.value)}
          >
            <option>All application statuses</option>
            <option>None</option>
            <option>Under review</option>
            <option>Interview</option>
          </select>
        </label>
        <label>
          Sort by
          <select value={sort} onChange={(e) => update("sort", e.target.value)}>
            <option>Best match</option>
            <option>Experience</option>
            <option>Candidate name</option>
          </select>
        </label>
        <Button variant="ghost" onClick={clearFilters} disabled={!hasFilters}>
          Clear filters
        </Button>
      </div>
      {ranking.isPending ? <Card><p role="status">Loading candidate matches…</p></Card> : ranking.isError ? <Notice danger>Candidate matches could not be loaded. <Button variant="secondary" onClick={() => void ranking.refetch()}>Retry</Button></Notice> : ranking.data && <>
      <div className="section-heading"><h2>{ranking.data.totalElements} candidate matches</h2><span className="caption">{ranking.data.staleCount ? `${ranking.data.staleCount} score${ranking.data.staleCount === 1 ? "" : "s"} updating` : `${ranking.data.scoredCount} scored · ${ranking.data.unscoredCount} pending`}</span></div>
      <div className="stack">
        {rows.map((item) => {
          const c = item.candidate;
          const score = item.match.score;
          return score ? <Card key={item.id}>
            <div className="record-row">
              <span className="avatar large">
                {c.displayName
                  .split(" ")
                  .map((v) => v[0])
                  .slice(0, 2)
                  .join("")}
              </span>
              <div className="grow">
                <h3>
                  <Link to={`/${role}/jobs/${id}/matches/${c.id}`}>
                    {c.displayName}
                  </Link>
                </h3>
                <p>
                  {c.headline ?? "Professional profile"} · {c.city ?? "Location not shared"} · {c.totalExperienceYears ?? "Unspecified"} years
                </p>
                <div className="candidate-fit">
                  <Skills items={score.matchedSkills.slice(0, 3).map((skill) => skill.name)} />
                  {score.missingRequiredSkills.length > 0 && (
                    <Skills items={score.missingRequiredSkills.slice(0, 2).map((skill) => skill.name)} missing />
                  )}
                </div>
                <span className="caption muted">
                  {c.educationLevel ? sentenceCase(c.educationLevel) : "Education not specified"} · Application: {item.latestApplication ? sentenceCase(item.latestApplication.status) : "None"}{score.stale ? " · Score updating" : ""}
                </span>
              </div>
              <Score value={score.totalScore} />
              <ActionLink secondary to={`/${role}/jobs/${id}/matches/${c.id}`}>
                View match
              </ActionLink>
            </div>
          </Card> : null;
        })}
      </div>
      {!rows.length && (
        <Empty
          description="Try a different name, score, location, experience, education, or application status."
          action={hasFilters ? <Button variant="secondary" onClick={clearFilters}>Clear filters</Button> : undefined}
        />
      )}
      <Pagination page={page} total={ranking.data.totalElements} onChange={(nextPage) => { const next = new URLSearchParams(parameters); if (nextPage === 1) next.delete("page"); else next.set("page", String(nextPage)); setParameters(next); }} />
      </>}
    </>
  );
}

function matchComponentDetails(score: MatchScore) {
  return [score.components.skills, score.components.experience, score.components.education, score.components.locationAndWorkMode, score.components.language, score.components.semantic];
}

function sentenceCase(value: string) {
  return value.replaceAll("_", " ").toLowerCase().replace(/^./, (letter) => letter.toUpperCase());
}
function formatDate(value: string) {
  return new Intl.DateTimeFormat("en-GB", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(value));
}

function formatInvitationStatus(status: InvitationStatus) {
  return status[0] + status.slice(1).toLowerCase();
}

export function Members({
  detail = false,
  invite = false,
}: {
  detail?: boolean;
  invite?: boolean;
}) {
  const { id } = useParams();
  const { notify } = useDemo();
  const { session } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const [confirm, setConfirm] = useState(false);
  const [actionError, setActionError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const companyId = session?.membership?.companyId;
  const canManageMembers = session?.permissions.includes("MANAGE_MEMBERS") ?? false;
  const query = searchParams.get("q") ?? "";
  const activeValue = searchParams.get("active");
  const active = activeValue === "true" ? true : activeValue === "false" ? false : undefined;
  const roleValue = searchParams.get("role");
  const memberRole = roleValue === "RECRUITER" || roleValue === "COMPANY_ADMIN"
    ? roleValue as MembershipRole
    : undefined;
  const parsedPage = Number(searchParams.get("page") ?? "0");
  const page = Number.isInteger(parsedPage) && parsedPage >= 0 ? parsedPage : 0;
  const setFilter = (name: string, value?: string) => {
    const next = new URLSearchParams(searchParams);
    if (value) next.set(name, value); else next.delete(name);
    if (name !== "page") next.delete("page");
    setSearchParams(next);
  };
  const memberQuery = useQuery({
    queryKey: [...membersQueryKey(companyId ?? "unavailable"), "detail", id],
    queryFn: () => companyApi.member(companyId!, id!),
    enabled: detail && Boolean(companyId && id && canManageMembers),
  });
  const membersQuery = useQuery({
    queryKey: [...membersQueryKey(companyId ?? "unavailable"), { query, active, memberRole, page }],
    queryFn: () => companyApi.members(companyId!, {
      q: query.trim() || undefined,
      active,
      role: memberRole,
      sort: "createdAt,desc",
      page,
      size: 20,
    }),
    enabled: !detail && !invite && Boolean(companyId && canManageMembers),
  });
  const invitationsQuery = useQuery({
    queryKey: [...invitationsQueryKey(companyId ?? "unavailable"), { query }],
    queryFn: () => companyApi.invitations(companyId!, {
      q: query.trim() || undefined,
      sort: "createdAt,desc",
      page: 0,
      size: 100,
    }),
    enabled: !detail && !invite && Boolean(companyId && canManageMembers),
  });
  const companyQuery = useQuery({
    queryKey: companyQueryKey(companyId ?? "unavailable"),
    queryFn: () => companyApi.get(companyId!),
    enabled: detail && Boolean(companyId),
  });
  const inviteMember = useMutation({
    mutationFn: (email: string) => companyApi.invite(companyId!, email),
    retry: false,
  });
  const changeActive = useMutation({
    mutationFn: ({ memberId, active, version }: { memberId: string; active: boolean; version: number }) =>
      companyApi.updateMember(companyId!, memberId, { active, version }),
    retry: false,
  });

  if (!companyId || !canManageMembers)
    return <Empty title="Membership unavailable" description="Company membership management is not available for your account." />;

  if (invite)
    return (
      <>
        <PageHeader
          title="Grow your recruiting team"
          subtitle="Invite someone to help find your next great teammate."
        />
        <Card className="form-card">
          <EditorForm
            fields={[
              {
                name: "email",
                label: "Email address",
                type: "email",
                required: true,
                help: "The invitation will create a recruiter membership after acceptance.",
              },
            ]}
            submit="Send invitation"
            cancelTo="/company-admin/members"
            submissionError={actionError}
            fieldErrors={fieldErrors}
            submitting={inviteMember.isPending}
            onSave={async (values) => {
              setActionError("");
              setFieldErrors({});
              try {
                await inviteMember.mutateAsync(values.email.trim());
                await queryClient.invalidateQueries({ queryKey: invitationsQueryKey(companyId) });
                notify("Recruiter invitation created.");
                navigate("/company-admin/members");
              } catch (error) {
                await queryClient.invalidateQueries({ queryKey: invitationsQueryKey(companyId) });
                if (error instanceof ApiError) {
                  setFieldErrors(Object.fromEntries(error.fieldErrors.map((item) => [item.field, item.message])));
                  const messages: Record<string, string> = {
                    INVITATION_PENDING: "A pending invitation already exists for this email.",
                    MEMBERSHIP_EXISTS: "This account already belongs to a company.",
                    INVITATION_CONFLICT: "This account cannot be invited to this company.",
                  };
                  setActionError(messages[error.code] ?? error.message);
                } else {
                  setActionError("The invitation result is uncertain. Check the invitation list before trying again.");
                }
              }
            }}
          />
        </Card>
      </>
    );
  if (detail) {
    if (memberQuery.isPending)
      return <><PageHeader title="Recruiter membership" subtitle="Company membership" /><Card><p role="status">Loading membership…</p></Card></>;
    if (memberQuery.isError) {
      const missing = memberQuery.error instanceof ApiError && memberQuery.error.status === 404;
      return <Empty title="Membership unavailable" description={missing ? "This membership does not exist or is not available." : "The membership could not be loaded."} action={!missing ? <Button variant="secondary" onClick={() => void memberQuery.refetch()}>Retry</Button> : undefined} />;
    }
    const member = memberQuery.data;
    const memberName = `${member.user.firstName} ${member.user.lastName}`;
    const statusLabel = member.active ? "Active" : "Inactive";
    const roleLabel = member.role === "COMPANY_ADMIN" ? "Company administrator" : "Recruiter";
    return (
      <>
        <PageHeader title={memberName} subtitle={member.user.email} />
        {actionError && <Notice danger>{actionError}</Notice>}
        <Card className="form-card">
          <h2>{roleLabel}</h2>
          <Badge>{statusLabel}</Badge>
          <p>{companyQuery.data?.name ?? "Company"} · Company membership</p>
          <h3>Member since</h3>
          <p>{formatDate(member.createdAt)}</p>
          <div className="actions">
            <Button
              variant={member.active ? "danger" : "primary"}
              onClick={() => setConfirm(true)}
              disabled={!member.canChangeActive || changeActive.isPending}
            >
              {member.active
                ? "Deactivate member"
                : "Activate member"}
            </Button>
            <ActionLink secondary to="/company-admin/members">
              Back to team
            </ActionLink>
          </div>
          {!member.canChangeActive && (
            <Notice>
              {member.active
                ? "This membership cannot be deactivated because the company must keep at least one active administrator."
                : "This membership cannot be activated while the user account is disabled."}
            </Notice>
          )}
        </Card>
        {confirm && (
          <Modal
            title="Change membership status?"
            confirm={
              member.active
                ? "Deactivate member"
                : "Activate member"
            }
            onClose={() => setConfirm(false)}
            onConfirm={() => {
              setActionError("");
              void changeActive.mutateAsync({ memberId: member.id, active: !member.active, version: member.version })
                .then(async (updated) => {
                  queryClient.setQueryData([...membersQueryKey(companyId), "detail", id], updated);
                  setConfirm(false);
                  await queryClient.invalidateQueries({
                    predicate: (query) =>
                      query.queryKey[0] === "company"
                      && query.queryKey[1] === companyId
                      && query.queryKey[2] === "members"
                      && query.queryKey[3] !== "detail",
                  });
                  notify("Membership status updated.");
                })
                .catch(async (error: unknown) => {
                  await queryClient.invalidateQueries({ queryKey: membersQueryKey(companyId) });
                  if (error instanceof ApiError && error.code === "VERSION_CONFLICT") {
                    await memberQuery.refetch();
                    setActionError("The membership changed elsewhere. Review its current status before trying again.");
                  } else if (error instanceof ApiError && error.code === "LAST_COMPANY_ADMIN") {
                    await memberQuery.refetch();
                    setActionError("The last active company administrator cannot be deactivated.");
                  } else if (error instanceof ApiError) setActionError(error.message);
                  else setActionError("The membership status could not be updated. Please try again.");
                });
            }}
          >
            This changes whether the member can use the company workspace.
          </Modal>
        )}
      </>
    );
  }
  const matchingMembers = membersQuery.data?.items ?? [];
  const matchingInvitations = invitationsQuery.data?.items ?? [];
  return (
    <>
      <PageHeader
        title="Your recruiting team"
        subtitle="The people helping your company find its people."
        action={
          <ActionLink to="/company-admin/members/invite">
            <Plus size={16} />
            Invite recruiter
          </ActionLink>
        }
      />
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={(value) => {
            setFilter("q", value);
          }}
          placeholder="Search team members"
        />
        <label>
          Status
          <select
            value={activeValue ?? ""}
            onChange={(event) => {
              setFilter("active", event.target.value);
            }}
          >
            <option value="">All statuses</option>
            <option value="true">Active</option>
            <option value="false">Inactive</option>
          </select>
        </label>
        <label>
          Role
          <select
            value={memberRole ?? ""}
            onChange={(event) => {
              setFilter("role", event.target.value);
            }}
          >
            <option value="">All roles</option>
            <option value="RECRUITER">Recruiter</option>
            <option value="COMPANY_ADMIN">Company administrator</option>
          </select>
        </label>
      </div>
      {membersQuery.isError && <Notice danger>Team members could not be loaded. <Button variant="secondary" onClick={() => void membersQuery.refetch()}>Retry</Button></Notice>}
      <Card className="flush">
        {membersQuery.isPending && <p role="status">Loading team members…</p>}
        {matchingMembers.map((m) => (
            <Link
              className="activity-row"
              key={m.id}
              to={`/company-admin/members/${m.id}`}
            >
              <span className="avatar">{m.user.firstName.slice(0, 1)}</span>
              <div className="grow">
                <strong>{m.user.firstName} {m.user.lastName}</strong>
                <span>
                  {m.user.email} · {m.role === "COMPANY_ADMIN" ? "Company administrator" : "Recruiter"}
                </span>
              </div>
              <Badge>{m.active ? "Active" : "Inactive"}</Badge>
              <ArrowRight size={16} />
            </Link>
          ))}
        {!membersQuery.isPending && !membersQuery.isError && !matchingMembers.length && (
          <Empty
            title="No team members found"
            description="Try a different name, email, status, or role."
          />
        )}
      </Card>
      <Pagination
        page={page + 1}
        total={membersQuery.data?.totalElements ?? 0}
        size={20}
        onChange={(nextPage) => setFilter("page", String(nextPage - 1))}
      />
      <SectionHeading title="Recruiter invitations" />
      {invitationsQuery.isError && <Notice danger>Invitations could not be loaded. <Button variant="secondary" onClick={() => void invitationsQuery.refetch()}>Retry</Button></Notice>}
      <Card className="flush">
        {invitationsQuery.isPending && <p role="status">Loading invitations…</p>}
        {matchingInvitations.map((invitation) => (
          <div className="activity-row" key={invitation.id}>
            <span className="avatar">{invitation.email[0].toUpperCase()}</span>
            <div className="grow">
              <strong>{invitation.email}</strong>
              <span>
                Sent {formatDate(invitation.createdAt)} · Expires {formatDate(invitation.expiresAt)}
              </span>
            </div>
            <Badge>{formatInvitationStatus(invitation.status)}</Badge>
          </div>
        ))}
        {!invitationsQuery.isPending && !invitationsQuery.isError && !matchingInvitations.length && (
          <Empty
            title="No invitations found"
            description="Pending and previous recruiter invitations appear here."
          />
        )}
      </Card>
    </>
  );
}
function AdminRecordsPrototype({
  kind,
  detail = false,
}: {
  kind: "users" | "companies" | "jobs";
  detail?: boolean;
}) {
  const { id } = useParams();
  const {
    jobs,
    userStatus,
    setUserStatus,
    adminCompanyStatus,
    setAdminCompanyStatus,
    adminJobStatus,
    setAdminJobStatus,
    notify,
  } = useDemo();
  const [parameters, setParameters] = useSearchParams();
  const [confirm, setConfirm] = useState("");
  const query = parameters.get("q") ?? "";
  const statusFilter = parameters.get("status") ?? "";
  const roleFilter = parameters.get("role") ?? "";
  const suppliedPage = Number(parameters.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const pageSize = 3;
  const setFilter = (name: string, value: string) => {
    const next = new URLSearchParams(parameters);
    if (value) next.set(name, value);
    else next.delete(name);
    next.delete("page");
    setParameters(next);
  };
  const userRows = adminUsers.map((user) => ({
    id: user.id,
    title: user.name,
    description: `${user.email} · ${user.role}${user.company ? ` · ${user.company}` : ""}`,
    status: userStatus[user.id] ?? (user.enabled ? "Active" : "Disabled"),
    role: user.role,
  }));
  const companyRows = adminCompanies.map((company) => ({
    id: company.id,
    title: company.name,
    description: `${company.industry} · ${company.city}`,
    status: adminCompanyStatus[company.id] ?? company.status,
    role: "",
  }));
  const jobRows = jobs.map((job) => ({
    id: job.id,
    title: job.title,
    description: `${job.company} · ${job.city} · ${job.contract}`,
    status: adminJobStatus[job.id] ?? job.status,
    role: "",
  }));
  const rows = kind === "users" ? userRows : kind === "companies" ? companyRows : jobRows;
  const record = rows.find((row) => row.id === id);
  const title =
    kind === "users"
      ? "User management"
      : kind === "companies"
        ? "Company verification"
        : "Job moderation";
  if (detail) {
    if (!record) return <Empty title="Record unavailable" />;
    const user = kind === "users" ? adminUsers.find((item) => item.id === id) : undefined;
    const company = kind === "companies" ? adminCompanies.find((item) => item.id === id) : undefined;
    const job = kind === "jobs" ? jobs.find((item) => item.id === id) : undefined;
    const jobCompany = job
      ? adminCompanies.find((item) => item.name === job.company)
      : undefined;
    const companyStatus = company
      ? (adminCompanyStatus[company.id] ?? company.status)
      : undefined;
    const jobStatus = job ? (adminJobStatus[job.id] ?? job.status) : undefined;
    const actions = kind === "companies"
      ? companyStatus === "Pending"
        ? ["Verified", "Rejected"]
        : companyStatus === "Verified"
          ? ["Rejected"]
          : ["Verified"]
      : kind === "users"
        ? user?.canChangeEnabled
          ? [record.status === "Active" ? "Disabled" : "Active"]
          : []
        : jobStatus === "Published"
          ? ["Closed", "Archived"]
          : jobStatus === "Draft" || jobStatus === "Closed"
            ? ["Archived"]
            : [];
    return (
      <>
        <PageHeader
          title={record.title}
          subtitle={record.description}
          action={<Badge>{record.status}</Badge>}
        />
        <Card className="form-card">
          <h2>
            Review{" "}
            {kind === "companies"
              ? "company"
              : kind === "users"
                ? "account"
                : "job"}{" "}
            information
          </h2>
          <p>
            {company?.description ?? job?.description ??
              "Review identity and account state before making an administrative decision."}
          </p>
          <h3>Administrative context</h3>
          <dl className="metadata-list">
            {user && <>
              <div><dt>Email</dt><dd>{user.email}</dd></div>
              <div><dt>Role</dt><dd>{user.role}</dd></div>
              <div><dt>Company</dt><dd>{user.company ?? "No company membership"}</dd></div>
              <div><dt>Created</dt><dd>{user.createdAt}</dd></div>
            </>}
            {company && <>
              <div><dt>Website</dt><dd>{company.website}</dd></div>
              <div><dt>Location</dt><dd>{company.city}, {company.country}</dd></div>
              <div><dt>Members</dt><dd>{company.memberCount}</dd></div>
              <div><dt>Jobs</dt><dd>{company.jobCount}</dd></div>
            </>}
            {job && <>
              <div><dt>Company</dt><dd>{job.company}</dd></div>
              <div><dt>Company verification</dt><dd>{jobCompany ? (adminCompanyStatus[jobCompany.id] ?? jobCompany.status) : "Pending"}</dd></div>
              <div><dt>Work arrangement</dt><dd>{job.mode} · {job.city}, {job.country}</dd></div>
              <div><dt>Application deadline</dt><dd>{job.applicationDeadline}</dd></div>
            </>}
          </dl>
          {company?.verificationReason && companyStatus === "Rejected" && (
            <Notice>{company.verificationReason}</Notice>
          )}
          {user && !user.canChangeEnabled && (
            <Notice>This account cannot be disabled because platform administration safeguards must be preserved.</Notice>
          )}
          {kind === "jobs" && !actions.length && (
            <Notice>This archived job has no further moderation actions.</Notice>
          )}
          <div className="actions">
            {actions.map((status) => (
              <Button
                key={status}
                variant={
                  status === "Verified" || status === "Active"
                    ? "primary"
                    : "danger"
                }
                onClick={() => setConfirm(status)}
              >
                {status === "Verified"
                  ? "Verify company"
                  : status === "Rejected"
                    ? "Reject company"
                    : status === "Disabled"
                      ? "Disable account"
                      : status === "Active"
                        ? "Enable account"
                        : status === "Closed"
                          ? "Close job"
                          : "Archive job"}
              </Button>
            ))}
            <ActionLink secondary to={`/admin/${kind}`}>
              Back to list
            </ActionLink>
            {kind === "jobs" && (
              <ActionLink secondary to={`/admin/companies/${jobCompany?.id ?? "1"}`}>
                View company
              </ActionLink>
            )}
            {kind === "companies" && (
              <ActionLink secondary to="/admin/jobs">
                Review jobs
              </ActionLink>
            )}
          </div>
        </Card>
        {confirm && (
          <Modal
            title="Confirm administrative change"
            confirm="Confirm change"
            onClose={() => setConfirm("")}
            onConfirm={() => {
              if (kind === "users")
                setUserStatus({ ...userStatus, [id!]: confirm });
              else if (kind === "companies")
                setAdminCompanyStatus({
                  ...adminCompanyStatus,
                  [id!]: confirm as PrototypeVerificationStatus,
                });
              else
                setAdminJobStatus({
                  ...adminJobStatus,
                  [id!]: confirm as "Closed" | "Archived",
                });
              notify(`${record.title} is now ${confirm.toLowerCase()}.`);
            }}
          >
            This sample record will be marked “{confirm}”. No real account or
            content is affected.
          </Modal>
        )}
      </>
    );
  }
  const results = rows.filter(
    (r) =>
      `${r.title} ${r.description}`
        .toLowerCase()
        .includes(query.toLowerCase()) &&
      (!statusFilter || r.status === statusFilter) &&
      (!roleFilter || r.role === roleFilter),
  );
  const visibleResults = results.slice((page - 1) * pageSize, page * pageSize);
  const statuses = kind === "users"
    ? ["Active", "Disabled"]
    : kind === "companies"
      ? ["Pending", "Verified", "Rejected"]
      : ["Draft", "Published", "Closed", "Archived"];
  return (
    <>
      <PageHeader
        title={title}
        subtitle="Clear information. Considered decisions. A trusted community."
      />
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={(value) => setFilter("q", value)}
          placeholder={`Search ${kind}`}
        />
        <label>
          Status
          <select value={statusFilter} onChange={(e) => setFilter("status", e.target.value)}>
            <option value="">All statuses</option>
            {statuses.map((status) => <option key={status}>{status}</option>)}
          </select>
        </label>
        {kind === "users" && <label>
          Role
          <select value={roleFilter} onChange={(e) => setFilter("role", e.target.value)}>
            <option value="">All roles</option>
            {["Candidate", "Recruiter", "Company administrator", "Platform administrator"].map((role) => <option key={role}>{role}</option>)}
          </select>
        </label>}
      </div>
      <Card className="flush">
        <div
          className="table-scroll"
          tabIndex={0}
          role="region"
          aria-label={formatMessage(messages.tables.adminRecords, { title })}
        >
          <table>
            <caption>
              {title} · {results.length} records
            </caption>
            <thead>
              <tr>
                <th>Name</th>
                <th>Details</th>
                <th>Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {visibleResults.map((r) => (
                <tr key={r.id}>
                  <td>
                    <strong>{r.title}</strong>
                  </td>
                  <td>{r.description}</td>
                  <td>
                    <Badge>{r.status}</Badge>
                  </td>
                  <td>
                    <Link className="text-link" to={`/admin/${kind}/${r.id}`}>
                      Review
                      <ArrowRight size={16} />
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {!results.length && <Empty />}
      </Card>
      <Pagination
        page={page}
        total={results.length}
        size={pageSize}
        onChange={(nextPage) => {
          const next = new URLSearchParams(parameters);
          if (nextPage === 1) next.delete("page");
          else next.set("page", String(nextPage));
          setParameters(next);
        }}
      />
    </>
  );
}

type AdminKind = "users" | "companies" | "jobs";
type AdminAction = "ENABLE" | "DISABLE" | "VERIFIED" | "REJECTED" | "CLOSE" | "ARCHIVE";

function adminRoleLabel(role: AdminUser["role"]) {
  return role === "COMPANY_ADMIN" ? "Company administrator" : sentenceCase(role);
}

function adminErrorMessage(error: unknown) {
  if (!(error instanceof ApiError)) return "The request could not be completed. Please try again.";
  if (error.status === 403) return "You do not have permission to perform this platform administration action.";
  if (error.status === 409) return "This record changed since you opened it. The latest details have been loaded; review them before trying again.";
  return error.message;
}

export function AdminRecords({ kind, detail = false }: { kind: AdminKind; detail?: boolean }) {
  const { id } = useParams();
  const { notify } = useDemo();
  const queryClient = useQueryClient();
  const [parameters, setParameters] = useSearchParams();
  const [confirm, setConfirm] = useState<AdminAction | "">("");
  const [reason, setReason] = useState("");
  const [reasonError, setReasonError] = useState("");
  const query = parameters.get("q") ?? "";
  const statusFilter = parameters.get("status") ?? "";
  const roleFilter = parameters.get("role") ?? "";
  const suppliedPage = Number(parameters.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const pageSize = 3;
  const userFilters = {
    q: query || undefined,
    role: roleFilter ? [roleFilter.replaceAll(" ", "_").toUpperCase() as AdminUser["role"]] : undefined,
    enabled: statusFilter ? statusFilter === "Active" : undefined,
    page: page - 1,
    size: pageSize,
  };
  const companyFilters = {
    q: query || undefined,
    verificationStatus: statusFilter ? [statusFilter.toUpperCase() as AdminCompany["verificationStatus"]] : undefined,
    page: page - 1,
    size: pageSize,
  };
  const jobFilters = {
    q: query || undefined,
    status: statusFilter ? [statusFilter.toUpperCase() as AdminJob["status"]] : undefined,
    companyId: parameters.get("companyId") ?? undefined,
    page: page - 1,
    size: pageSize,
  };
  const usersQuery = useQuery({
    queryKey: adminKeys.users(userFilters),
    queryFn: () => adminApi.users(userFilters),
    enabled: !detail && kind === "users",
  });
  const companiesQuery = useQuery({
    queryKey: adminKeys.companies(companyFilters),
    queryFn: () => adminApi.companies(companyFilters),
    enabled: !detail && kind === "companies",
  });
  const jobsQuery = useQuery({
    queryKey: adminKeys.jobs(jobFilters),
    queryFn: () => adminApi.jobs(jobFilters),
    enabled: !detail && kind === "jobs",
  });
  const userQuery = useQuery({
    queryKey: adminKeys.user(id ?? "unavailable"),
    queryFn: () => adminApi.user(id!),
    enabled: detail && kind === "users" && Boolean(id),
  });
  const companyQuery = useQuery({
    queryKey: adminKeys.company(id ?? "unavailable"),
    queryFn: () => adminApi.company(id!),
    enabled: detail && kind === "companies" && Boolean(id),
  });
  const jobQuery = useQuery({
    queryKey: adminKeys.job(id ?? "unavailable"),
    queryFn: () => adminApi.job(id!),
    enabled: detail && kind === "jobs" && Boolean(id),
  });
  const activeDetailQuery = kind === "users" ? userQuery : kind === "companies" ? companyQuery : jobQuery;
  const activeListQuery = kind === "users" ? usersQuery : kind === "companies" ? companiesQuery : jobsQuery;
  const user = kind === "users" ? userQuery.data : undefined;
  const company = kind === "companies" ? companyQuery.data : undefined;
  const job = kind === "jobs" ? jobQuery.data : undefined;

  const mutation = useMutation({
    mutationFn: async ({ action, mutationReason }: { action: AdminAction; mutationReason: string }) => {
      if (user) return adminApi.changeUserEnabled(user.id, action === "ENABLE", mutationReason, user.version);
      if (company && (action === "VERIFIED" || action === "REJECTED"))
        return adminApi.decideCompany(company.id, action, mutationReason || null, company.version);
      if (job && (action === "CLOSE" || action === "ARCHIVE"))
        return adminApi.moderateJob(job.id, action, mutationReason, job.version);
      throw new Error("Administrative action is not available for this record.");
    },
    onSuccess: (updated) => {
      if (kind === "users") queryClient.setQueryData(adminKeys.user(id!), updated as AdminUser);
      else if (kind === "companies") queryClient.setQueryData(adminKeys.company(id!), updated as AdminCompany);
      else queryClient.setQueryData(adminKeys.job(id!), updated as AdminJob);
      void queryClient.invalidateQueries({ queryKey: ["admin"] });
      notify(`${"name" in updated ? updated.name : "firstName" in updated ? `${updated.firstName} ${updated.lastName}` : updated.title} was updated.`);
    },
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) void activeDetailQuery.refetch();
    },
  });

  const title = kind === "users" ? "User management" : kind === "companies" ? "Company verification" : "Job moderation";
  const setFilter = (name: string, value: string) => {
    const next = new URLSearchParams(parameters);
    if (value) next.set(name, value);
    else next.delete(name);
    next.delete("page");
    setParameters(next);
  };
  const closeConfirmation = () => {
    setConfirm("");
    setReason("");
    setReasonError("");
  };

  if (detail) {
    if (activeDetailQuery.isPending) return <p role="status">Loading record…</p>;
    if (activeDetailQuery.isError) {
      const forbidden = activeDetailQuery.error instanceof ApiError && activeDetailQuery.error.status === 403;
      const missing = activeDetailQuery.error instanceof ApiError && activeDetailQuery.error.status === 404;
      return (
        <Notice danger>
          {forbidden
            ? "You do not have permission to view platform administration."
            : missing
              ? "This administrative record is no longer available."
              : "The administrative record could not be loaded."}{" "}
          {!forbidden && !missing && <Button variant="secondary" onClick={() => void activeDetailQuery.refetch()}>Retry</Button>}
        </Notice>
      );
    }
    const recordTitle = user ? `${user.firstName} ${user.lastName}` : company?.name ?? job!.title;
    const recordStatus = user
      ? user.enabled ? "Active" : "Disabled"
      : company ? sentenceCase(company.verificationStatus) : sentenceCase(job!.status);
    const recordDescription = user
      ? `${user.email} · ${adminRoleLabel(user.role)}${user.membership ? ` · ${user.membership.companyName}` : ""}`
      : company
        ? `${company.industry ?? "Industry not provided"} · ${company.city ?? "Location not provided"}`
        : `${job!.company.name} · ${job!.city ?? "Location not provided"} · ${job!.contractType ? sentenceCase(job!.contractType) : "Contract not specified"}`;
    const actions: AdminAction[] = user
      ? user.canChangeEnabled ? [user.enabled ? "DISABLE" : "ENABLE"] : []
      : company
        ? company.allowedDecisions
        : job!.allowedActions;
    const actionLabel = (action: AdminAction) => ({
      ENABLE: "Enable account",
      DISABLE: "Disable account",
      VERIFIED: "Verify company",
      REJECTED: "Reject company",
      CLOSE: "Close job",
      ARCHIVE: "Archive job",
    })[action];
    return (
      <>
        <PageHeader title={recordTitle} subtitle={recordDescription} action={<Badge>{recordStatus}</Badge>} />
        {mutation.isError && <Notice danger>{adminErrorMessage(mutation.error)}</Notice>}
        <Card className="form-card">
          <h2>Review {kind === "companies" ? "company" : kind === "users" ? "account" : "job"} information</h2>
          <p>{company?.description ?? job?.description ?? "Review identity and account state before making an administrative decision."}</p>
          <h3>Administrative context</h3>
          <dl className="metadata-list">
            {user && <>
              <div><dt>Email</dt><dd>{user.email}</dd></div>
              <div><dt>Role</dt><dd>{adminRoleLabel(user.role)}</dd></div>
              <div><dt>Company</dt><dd>{user.membership?.companyName ?? "No company membership"}</dd></div>
              <div><dt>Created</dt><dd>{formatDate(user.createdAt)}</dd></div>
            </>}
            {company && <>
              <div><dt>Website</dt><dd>{company.website ?? "Not provided"}</dd></div>
              <div><dt>Location</dt><dd>{[company.city, company.country].filter(Boolean).join(", ") || "Not provided"}</dd></div>
              <div><dt>Members</dt><dd>{company.memberCount}</dd></div>
              <div><dt>Jobs</dt><dd>{company.jobCount}</dd></div>
            </>}
            {job && <>
              <div><dt>Company</dt><dd>{job.company.name}</dd></div>
              <div><dt>Company verification</dt><dd>{sentenceCase(job.companyVerification)}</dd></div>
              <div><dt>Work arrangement</dt><dd>{job.workMode ? sentenceCase(job.workMode) : "Not specified"} · {[job.city, job.country].filter(Boolean).join(", ") || "Location not provided"}</dd></div>
              <div><dt>Application deadline</dt><dd>{job.applicationDeadline ? formatDate(job.applicationDeadline) : "No deadline"}</dd></div>
            </>}
          </dl>
          {company?.verificationReason && company.verificationStatus === "REJECTED" && <Notice>{company.verificationReason}</Notice>}
          {job?.moderation.reason && <Notice>Last moderation reason: {job.moderation.reason}</Notice>}
          {user && !user.canChangeEnabled && <Notice>This account cannot be disabled because platform administration safeguards must be preserved.</Notice>}
          {kind === "jobs" && !actions.length && <Notice>This archived job has no further moderation actions.</Notice>}
          <div className="actions">
            {actions.map((action) => (
              <Button
                key={action}
                variant={action === "VERIFIED" || action === "ENABLE" ? "primary" : "danger"}
                onClick={() => {
                  mutation.reset();
                  setConfirm(action);
                  setReason("");
                  setReasonError("");
                }}
              >
                {actionLabel(action)}
              </Button>
            ))}
            <ActionLink secondary to={`/admin/${kind}`}>Back to list</ActionLink>
            {job && <ActionLink secondary to={`/admin/companies/${job.company.id}`}>View company</ActionLink>}
            {company && <ActionLink secondary to={`/admin/jobs?companyId=${company.id}`}>Review jobs</ActionLink>}
          </div>
        </Card>
        {confirm && (
          <Modal
            title="Confirm administrative change"
            confirm={mutation.isPending ? "Saving…" : "Confirm change"}
            confirmVariant={confirm === "VERIFIED" || confirm === "ENABLE" ? "primary" : "danger"}
            onClose={closeConfirmation}
            onConfirm={() => {
              const requiresReason = confirm !== "VERIFIED";
              if (requiresReason && !reason.trim()) {
                setReasonError("Enter a reason for this administrative action.");
                return false;
              }
              mutation.mutate({ action: confirm, mutationReason: reason.trim() });
            }}
          >
            <span>{recordTitle} will be marked “{actionLabel(confirm)}”. This change is recorded in the administrative audit trail.</span>
            <label>
              Reason {confirm === "VERIFIED" ? "(optional)" : "(required)"}
              <textarea
                value={reason}
                maxLength={1000}
                onChange={(event) => {
                  setReason(event.target.value);
                  if (event.target.value.trim()) setReasonError("");
                }}
                aria-describedby={reasonError ? "admin-reason-error" : undefined}
              />
            </label>
            {reasonError && <span id="admin-reason-error" className="field-error" role="alert">{reasonError}</span>}
          </Modal>
        )}
      </>
    );
  }

  if (activeListQuery.isPending) return <p role="status">Loading {kind}…</p>;
  if (activeListQuery.isError) {
    const forbidden = activeListQuery.error instanceof ApiError && activeListQuery.error.status === 403;
    return (
      <Notice danger>
        {forbidden
          ? "You do not have permission to view platform administration."
          : `The ${title.toLowerCase()} records could not be loaded.`}{" "}
        {!forbidden && <Button variant="secondary" onClick={() => void activeListQuery.refetch()}>Retry</Button>}
      </Notice>
    );
  }
  const records = kind === "users" ? usersQuery.data! : kind === "companies" ? companiesQuery.data! : jobsQuery.data!;
  const rows = kind === "users"
    ? (usersQuery.data?.items ?? []).map((item) => ({
        id: item.id,
        title: `${item.firstName} ${item.lastName}`,
        description: `${item.email} · ${adminRoleLabel(item.role)}${item.membership ? ` · ${item.membership.companyName}` : ""}`,
        status: item.enabled ? "Active" : "Disabled",
      }))
    : kind === "companies"
      ? (companiesQuery.data?.items ?? []).map((item) => ({
          id: item.id,
          title: item.name,
          description: `${item.industry ?? "Industry not provided"} · ${item.city ?? "Location not provided"}`,
          status: sentenceCase(item.verificationStatus),
        }))
      : (jobsQuery.data?.items ?? []).map((item) => ({
          id: item.id,
          title: item.title,
          description: `${item.company.name} · ${item.city ?? "Location not provided"} · ${item.contractType ? sentenceCase(item.contractType) : "Contract not specified"}`,
          status: sentenceCase(item.status),
        }));
  const statuses = kind === "users" ? ["Active", "Disabled"] : kind === "companies" ? ["Pending", "Verified", "Rejected"] : ["Draft", "Published", "Closed", "Archived"];
  return (
    <>
      <PageHeader title={title} subtitle="Clear information. Considered decisions. A trusted community." />
      <div className="filter-bar">
        <SearchInput value={query} onChange={(value) => setFilter("q", value)} placeholder={`Search ${kind}`} />
        <label>
          Status
          <select value={statusFilter} onChange={(event) => setFilter("status", event.target.value)}>
            <option value="">All statuses</option>
            {statuses.map((status) => <option key={status}>{status}</option>)}
          </select>
        </label>
        {kind === "users" && <label>
          Role
          <select value={roleFilter} onChange={(event) => setFilter("role", event.target.value)}>
            <option value="">All roles</option>
            {["Candidate", "Recruiter", "Company administrator", "Platform administrator"].map((role) => <option key={role}>{role}</option>)}
          </select>
        </label>}
      </div>
      <Card className="flush">
        <div
          className="table-scroll"
          tabIndex={0}
          role="region"
          aria-label={formatMessage(messages.tables.adminRecords, { title })}
        >
          <table>
            <caption>{title} · {records.totalElements} records</caption>
            <thead><tr><th>Name</th><th>Details</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>
              {rows.map((record) => (
                <tr key={record.id}>
                  <td><strong>{record.title}</strong></td>
                  <td>{record.description}</td>
                  <td><Badge>{record.status}</Badge></td>
                  <td><Link className="text-link" to={`/admin/${kind}/${record.id}`}>Review<ArrowRight size={16} /></Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {!rows.length && <Empty />}
      </Card>
      <Pagination
        page={page}
        total={records.totalElements}
        size={pageSize}
        onChange={(nextPage) => {
          const next = new URLSearchParams(parameters);
          if (nextPage === 1) next.delete("page");
          else next.set("page", String(nextPage));
          setParameters(next);
        }}
      />
    </>
  );
}
