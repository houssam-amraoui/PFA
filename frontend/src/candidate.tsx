import { useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  ArrowRight,
  Check,
  FileText,
  UploadCloud,
  Sparkles,
  BriefcaseBusiness,
  CalendarDays,
  Download,
  Trash2,
} from "lucide-react";
import { useDemo } from "./store";
import { ApiError } from "./auth-api";
import { candidateApi, candidateProfileQueryKey } from "./candidate-api";
import {
  applicationCvOptionsQueryKey,
  cvApi,
  cvKeys,
  type CvView,
} from "./cv-api";
import {
  ActionLink,
  Badge,
  Button,
  Card,
  Empty,
  Modal,
  Notice,
  PageHeader,
  SectionHeading,
} from "./ui";
import { JobCard } from "./jobs";
import { toViewJob } from "./jobs";
import { CandidateProfileScreen } from "./candidate-profile";
import { useDashboardPreview } from "./dashboard-preview";
import { dashboardApi, dashboardKeys } from "./dashboard-api";
import { useAuth } from "./auth-session";
import type { ApplicationStatus } from "./application-api";

function formatBytes(bytes: number) {
  if (bytes >= 1024 * 1024)
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  return `${Math.ceil(bytes / 1024)} KB`;
}

function formatCvDate(value: string) {
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
  }).format(new Date(value));
}

function cvFormat(cv: CvView) {
  return cv.mimeType === "application/pdf" ? "PDF" : "DOCX";
}

function analysisStatus(cv: CvView) {
  const value = cv.latestAnalysis?.status ?? "PENDING";
  return value.charAt(0) + value.slice(1).toLowerCase();
}

function errorMessage(error: unknown, fallback: string) {
  return error instanceof ApiError ? error.message : fallback;
}

function dashboardStatusLabel(status: ApplicationStatus) {
  return status
    .replaceAll("_", " ")
    .toLowerCase()
    .replace(/^./, (value) => value.toUpperCase());
}

function dashboardDate(value: string) {
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
  }).format(new Date(value));
}

function interviewTime(value: string, timeZone: string) {
  const date = new Date(value);
  try {
    return {
      date: new Intl.DateTimeFormat("en-GB", {
        weekday: "short",
        day: "numeric",
        month: "long",
        timeZone,
      }).format(date),
      time: new Intl.DateTimeFormat("en-GB", {
        hour: "2-digit",
        minute: "2-digit",
        hour12: false,
        timeZone,
      }).format(date),
    };
  } catch {
    return { date: dashboardDate(value), time: "Time unavailable" };
  }
}

export function CandidateDashboard() {
  const { session } = useAuth();
  const preview = useDashboardPreview();
  const dashboard = useQuery({
    queryKey: dashboardKeys.candidate,
    queryFn: dashboardApi.candidate,
  });
  const firstName = session?.user.firstName ?? "there";

  if (dashboard.isPending)
    return (
      <>
        <PageHeader
          title={`A new chapter starts here, ${firstName}.`}
          subtitle="Your experience has potential. Let’s find where it belongs."
        />
        <div role="status" aria-label="Loading dashboard" className="skeleton-layout">
          <div className="skeleton hero" />
          <div className="stats-grid">
            {[1, 2, 3, 4].map((item) => <div className="skeleton stat" key={item} />)}
          </div>
          <p>Loading your dashboard…</p>
        </div>
      </>
    );
  if (dashboard.isError)
    return (
      <>
        <PageHeader
          title={`A new chapter starts here, ${firstName}.`}
          subtitle="Your experience has potential. Let’s find where it belongs."
        />
        <Notice danger>
          Your dashboard could not be loaded. Your workspace is still available
          from the navigation.{" "}
          <Button variant="secondary" onClick={() => void dashboard.refetch()}>
            Retry
          </Button>
        </Notice>
      </>
    );

  const data = dashboard.data;
  const firstUse =
    data.profile.missingSections.length === 3 &&
    data.cvs.total === 0 &&
    data.recommendations.scoredCount === 0 &&
    data.applications.total === 0 &&
    data.interviews.upcomingCount === 0;
  const empty = preview === "Empty" || firstUse;
  const partial = preview === "Partial data";
  const readiness = data.recommendations.readiness;
  const aiUnavailable =
    preview === "AI unavailable" ||
    readiness.embedding === "FAILED" ||
    readiness.matching === "FAILED";
  const aiPending =
    !aiUnavailable &&
    [readiness.embedding, readiness.matching].some((state) =>
      ["PENDING", "PROCESSING"].includes(state),
    );
  const topRecommendations = data.recommendations.top.slice(0, 2).map((item) => {
    const job = toViewJob(item.job);
    const score = item.match.score;
    return {
      ...job,
      score: score?.totalScore ?? 0,
      skills: score?.matchedSkills.map((skill) => skill.name) ?? [],
      missing: score?.missingRequiredSkills.map((skill) => skill.name) ?? [],
    };
  });
  const topScore = data.recommendations.top[0]?.match.score?.totalScore;
  const activeApplications = Object.entries(data.applications.byStatus).reduce(
    (total, [status, count]) =>
      ["REJECTED", "WITHDRAWN"].includes(status) ? total : total + count,
    0,
  );
  const missingSections = new Set(data.profile.missingSections);
  const profileProgress = 100 - missingSections.size * 20;
  const nextInterview = data.interviews.upcoming[0];
  const nextInterviewTime = nextInterview
    ? interviewTime(nextInterview.scheduledAt, nextInterview.timeZone)
    : null;
  const initials = `${session?.user.firstName?.[0] ?? ""}${session?.user.lastName?.[0] ?? ""}`;

  if (empty)
    return (
      <>
        <PageHeader
          title={`A new chapter starts here, ${firstName}.`}
          subtitle="Your experience has potential. Let’s find where it belongs."
        />
        <Card>
          <Empty
            title="Your dashboard is ready for a first step"
            description="Complete your profile and add a CV to unlock AI-assisted recommendations. Applications and interviews will appear here as your journey grows."
            action={<ActionLink to="/candidate/profile/edit">Complete my profile</ActionLink>}
          />
        </Card>
      </>
    );
  return (
    <>
      <PageHeader
        title={`A new chapter starts here, ${firstName}.`}
        subtitle="Your experience has potential. Let’s find where it belongs."
        action={
          <ActionLink secondary to="/candidate/profile">
            View my profile
            <ArrowRight size={16} />
          </ActionLink>
        }
      />
      {partial && (
        <Notice>
          Application activity could not be loaded. Your profile, CVs,
          recommendations, and interviews are still available.
        </Notice>
      )}
      {aiUnavailable && (
        <Notice>
          AI-assisted recommendations are temporarily unavailable. You can
          still update your profile, manage CVs, explore jobs, and review your
          applications and interviews.
        </Notice>
      )}
      {aiPending && (
        <Notice>
          AI-assisted recommendations are being refreshed. Your profile, CVs,
          applications, interviews, and notifications remain available.
        </Notice>
      )}
      <section className="welcome-banner">
        <div>
          <span className="eyebrow">
            <Sparkles size={16} />
            YOUR NEXT MOVE, MADE CLEARER
          </span>
          <h2>
            Great work starts with
            <br />
            the right connection.
          </h2>
          <p>
            {aiUnavailable
              ? "Keep exploring opportunities while AI-assisted matching recovers."
              : data.cvs.completed > 0
                ? "Your CV is ready. Explore opportunities matched to your skills, experience, and what you want to do next."
                : "Add and review a CV to unlock recommendations tailored to your experience."}
          </p>
          <ActionLink
            to={aiUnavailable ? "/candidate/jobs" : "/candidate/recommended"}
          >
            {aiUnavailable ? "Explore jobs" : "Explore my matches"}
            <ArrowRight size={16} />
          </ActionLink>
        </div>
        <div className="match-art" aria-hidden="true">
          <div className="orbit orbit-one" />
          <div className="orbit orbit-two" />
          <div className="art-score">
            <Sparkles size={24} />
            <strong>
              {aiUnavailable || topScore === undefined ? "—" : <><span className="sr-only">Match score </span>{Math.round(topScore)}<span>%</span></>}
            </strong>
            <span>
              {aiUnavailable
                ? "Matching unavailable"
                : topScore === undefined
                  ? "Matches are being prepared"
                  : "Your next possibility"}
            </span>
          </div>
          <div className="floating-tag tag-java">
            <Check size={15} />
            Java
          </div>
          <div className="floating-tag tag-spring">
            <Check size={15} />
            Spring Boot
          </div>
          <div className="floating-tag tag-match">
            <span className="green-dot" />
            {aiUnavailable ? "Jobs are still available" : "Great fit for you"}
          </div>
        </div>
      </section>
      <div className="stats-grid">
        {[
          {
            label: "Recommended jobs",
            value: aiUnavailable ? "—" : String(data.recommendations.scoredCount),
            icon: Sparkles,
            to: aiUnavailable ? "/candidate/jobs" : "/candidate/recommended",
            hint: aiUnavailable
              ? "Matching temporarily unavailable"
              : "Matched to your experience",
          },
          {
            label: "Active applications",
            value: String(activeApplications),
            icon: BriefcaseBusiness,
            to: "/candidate/applications",
            hint: "Your next step is taking shape",
          },
          {
            label: "Upcoming interview",
            value: String(data.interviews.upcomingCount),
            icon: CalendarDays,
            to: "/candidate/interviews",
            hint: nextInterviewTime?.date ?? "No interviews scheduled",
          },
          {
            label: "Analyzed CVs",
            value: String(data.cvs.completed),
            icon: FileText,
            to: "/candidate/cvs",
            hint: `${data.cvs.total} CV${data.cvs.total === 1 ? "" : "s"} in your workspace`,
          },
        ].map((s) => (
          <Link className="card stat" key={s.label} to={s.to}>
            <div>
              <span>{s.label}</span>
              <s.icon size={19} />
            </div>
            <strong>{s.value}</strong>
            <small>{s.hint}</small>
          </Link>
        ))}
      </div>
      <div className="dashboard-grid">
        <div>
          <SectionHeading
            title="A good fit for your next step"
            to="/candidate/recommended"
            label="All recommendations"
          />
          {aiUnavailable ? (
            <Card className="dashboard-state-card">
              <Empty
                title="Recommendations are taking a pause"
                description="Your jobs, CVs, and application activity remain available while AI-assisted matching recovers."
                action={<ActionLink to="/candidate/jobs">Explore all jobs</ActionLink>}
              />
            </Card>
          ) : topRecommendations.length ? (
            <div className="dashboard-jobs">
              {topRecommendations.map((job) => (
                <JobCard job={job} key={job.id} compact />
              ))}
            </div>
          ) : (
            <Card className="dashboard-state-card">
              <Empty
                title={aiPending ? "Recommendations are being prepared" : "No recommendations yet"}
                description={aiPending ? "You can explore all published jobs while matching finishes." : "Complete your profile and review a CV to improve your recommendations."}
                action={<ActionLink to="/candidate/jobs">Explore all jobs</ActionLink>}
              />
            </Card>
          )}
          <SectionHeading
            title="Your application journey"
            to="/candidate/applications"
          />
          <Card className="flush">
            {partial ? (
              <Empty
                title="Application activity is unavailable"
                description="Your other dashboard summaries are still up to date. Try the application list again in a moment."
                action={<ActionLink to="/candidate/applications">Open applications</ActionLink>}
              />
            ) : data.applications.recent.length ? data.applications.recent.slice(0, 2).map((application) => (
              <Link
                className="activity-row"
                key={application.id}
                to={`/candidate/applications/${application.id}`}
              >
                <div className="company-logo small">
                  {application.job.company.name.split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase()}
                </div>
                <div className="grow">
                  <strong>{application.job.title}</strong>
                  <span className="muted">
                    {application.job.company.name} · {dashboardDate(application.submittedAt)}
                  </span>
                </div>
                <Badge>{dashboardStatusLabel(application.currentStatus)}</Badge>
                <ArrowRight size={16} />
              </Link>
            )) : (
              <Empty
                title="No applications yet"
                description="When you apply for a role, its latest status will appear here."
                action={<ActionLink to="/candidate/jobs">Explore jobs</ActionLink>}
              />
            )}
          </Card>
        </div>
        <aside className="stack">
          <Card>
            <div className="section-heading">
              <h3>Your profile, at a glance</h3>
              <span className="avatar">{initials}</span>
            </div>
            <div className="progress-label">
              <strong>{missingSections.size ? "Looking good" : "Ready to go"}</strong>
              <span>{profileProgress}% complete</span>
            </div>
            <progress value={profileProgress} max={100} aria-label={`Profile ${profileProgress}% complete`} />
            <p className="muted">A little more detail can open more doors.</p>
            <div className={`check-row ${missingSections.has("BASICS") ? "muted" : ""}`}>
              {missingSections.has("BASICS") ? <span className="empty-dot" /> : <Check size={16} />}
              Personal details
            </div>
            <div className={`check-row ${data.cvs.completed ? "" : "muted"}`}>
              {data.cvs.completed ? <Check size={16} /> : <span className="empty-dot" />}
              CV uploaded and analyzed
            </div>
            <div className={`check-row ${missingSections.has("PREFERENCES") ? "muted" : ""}`}>
              {missingSections.has("PREFERENCES") ? <span className="empty-dot" /> : <Check size={16} />}
              Review your job preferences
            </div>
            <Link className="text-link" to="/candidate/profile/edit">
              Complete my profile
              <ArrowRight size={16} />
            </Link>
            {data.unreadNotificationCount > 0 && (
              <Link className="text-link" to="/candidate/notifications">
                Review {data.unreadNotificationCount} unread notification{data.unreadNotificationCount === 1 ? "" : "s"}
                <ArrowRight size={16} />
              </Link>
            )}
          </Card>
          <Card className="interview-card">
            <span className="eyebrow">ON THE HORIZON</span>
            <h3>Let’s meet your next team.</h3>
            {nextInterview && nextInterviewTime ? (
              <>
                <p>
                  {nextInterview.job.title}
                  <br />
                  <strong>{nextInterview.company.name}</strong>
                </p>
                <div className="date-block">
                  <CalendarDays size={20} />
                  <div>
                    <strong>{nextInterviewTime.date}</strong>
                    <span>{nextInterviewTime.time} · {nextInterview.timeZone}</span>
                  </div>
                </div>
                <ActionLink secondary to={`/candidate/interviews/${nextInterview.id}`}>
                  View invitation
                  <ArrowRight size={16} />
                </ActionLink>
              </>
            ) : (
              <div>
                <p>No interviews are scheduled yet.</p>
                <ActionLink secondary to="/candidate/interviews">
                  View interviews
                  <ArrowRight size={16} />
                </ActionLink>
              </div>
            )}
          </Card>
        </aside>
      </div>
    </>
  );
}
export function Profile({
  edit = false,
  analysis = false,
}: {
  edit?: boolean;
  analysis?: boolean;
}) {
  return <CandidateProfileScreen edit={edit} analysis={analysis} />;
}
export function CvList() {
  const { notify } = useDemo();
  const queryClient = useQueryClient();
  const cvsQuery = useQuery({ queryKey: cvKeys.list(), queryFn: cvApi.list });
  const profileQuery = useQuery({ queryKey: candidateProfileQueryKey, queryFn: candidateApi.profile });
  const [deleting, setDeleting] = useState("");
  const [actionError, setActionError] = useState("");
  const primaryMutation = useMutation({
    mutationFn: (cv: CvView) => {
      if (!profileQuery.data) throw new Error("Candidate profile is not available.");
      return cvApi.setPrimary(cv, profileQuery.data.version);
    },
    onSuccess: async () => {
      setActionError("");
      notify("Primary CV updated.");
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: cvKeys.all }),
        queryClient.invalidateQueries({ queryKey: candidateProfileQueryKey }),
        queryClient.invalidateQueries({ queryKey: applicationCvOptionsQueryKey }),
      ]);
    },
    onError: async (error) => {
      setActionError(errorMessage(error, "The primary CV could not be updated. Please try again."));
      if (error instanceof ApiError && error.status === 409)
        await Promise.all([
          queryClient.invalidateQueries({ queryKey: cvKeys.all }),
          queryClient.invalidateQueries({ queryKey: candidateProfileQueryKey }),
        ]);
    },
  });
  const deleteMutation = useMutation({
    mutationFn: cvApi.delete,
    onSuccess: async () => {
      setActionError("");
      notify("CV deletion started.");
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: cvKeys.all }),
        queryClient.invalidateQueries({ queryKey: candidateProfileQueryKey }),
        queryClient.invalidateQueries({ queryKey: applicationCvOptionsQueryKey }),
      ]);
    },
    onError: async (error) => {
      setActionError(
        error instanceof ApiError && error.code === "CV_RETAINED_BY_APPLICATION"
          ? "This CV is retained by an application and cannot be deleted."
          : errorMessage(error, "The CV could not be deleted. Please try again."),
      );
      if (error instanceof ApiError && error.status === 409)
        await queryClient.invalidateQueries({ queryKey: cvKeys.all });
    },
  });
  const cvs = cvsQuery.data?.items ?? [];
  const selected = cvs.find((cv) => cv.id === deleting);
  return (
    <>
      <PageHeader
        title="Your CVs"
        subtitle="Your story, in your words. Keep the right version ready."
        action={
          <ActionLink to="/candidate/cvs/upload">
            <UploadCloud size={18} />
            Upload CV
          </ActionLink>
        }
      />
      <Notice>
        Your primary CV is used for recommendations. Choose a different
        version when applying.
      </Notice>
      {actionError && <Notice danger>{actionError}</Notice>}
      {cvsQuery.isPending && <Notice>Loading your CVs…</Notice>}
      {cvsQuery.isError && (
        <Notice danger>
          Your CVs could not be loaded. <Button variant="ghost" onClick={() => void cvsQuery.refetch()}>Try again</Button>
        </Notice>
      )}
      <div className="stack">
        {cvs.map((cv) => (
          <Card key={cv.id}>
            <div className="record-row">
              <span className="file-icon">
                <FileText size={24} />
              </span>
              <div className="grow">
                <h3>
                  <Link to={`/candidate/cvs/${cv.id}`}>{cv.originalFilename}</Link>
                </h3>
                <p className="muted">
                  {cvFormat(cv)} · {formatBytes(cv.sizeBytes)} · Added{" "}
                  {formatCvDate(cv.uploadedAt)}
                </p>
                <Badge>{analysisStatus(cv)}</Badge>{" "}
                {cv.primary && <Badge>Primary</Badge>}
              </div>
              <div className="actions">
                <ActionLink secondary to={`/candidate/cvs/${cv.id}`}>
                  View CV
                </ActionLink>
                {!cv.primary && (
                  <Button
                    variant="ghost"
                    disabled={!profileQuery.data || primaryMutation.isPending}
                    onClick={() => primaryMutation.mutate(cv)}
                  >
                    Set primary
                  </Button>
                )}
                <Button
                  variant="danger"
                  disabled={!cv.capabilities.canDelete || deleteMutation.isPending}
                  title={cv.capabilities.deleteBlockedReason ?? "Delete CV"}
                  onClick={() => setDeleting(cv.id)}
                >
                  Delete
                </Button>
              </div>
            </div>
            {cv.capabilities.deleteBlockedReason && (
              <p className="caption muted">
                {cv.capabilities.deleteBlockedReason} It cannot be deleted.
              </p>
            )}
          </Card>
        ))}
        {!cvsQuery.isPending && !cvsQuery.isError && !cvs.length && (
          <Empty
            title="Your story starts here"
            description="Add a CV to explore the analysis and matching experience."
            action={
              <ActionLink to="/candidate/cvs/upload">Upload CV</ActionLink>
            }
          />
        )}
      </div>
      {deleting && (
        <Modal
          title="Delete this CV?"
          confirm="Delete CV"
          onClose={() => setDeleting("")}
          onConfirm={() => {
            if (selected) deleteMutation.mutate(selected);
          }}
        >
          {`This permanently removes ${selected?.originalFilename ?? "this CV"}. Its analysis will no longer be available.`}
        </Modal>
      )}
    </>
  );
}
export function CvUpload() {
  const { notify } = useDemo();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [file, setFile] = useState<File>();
  const [error, setError] = useState("");
  const [progress, setProgress] = useState(0);
  const abortController = useRef<AbortController | null>(null);
  const policyQuery = useQuery({ queryKey: cvKeys.uploadPolicy, queryFn: cvApi.uploadPolicy });
  const uploadMutation = useMutation({
    mutationFn: ({ selected, signal }: { selected: File; signal: AbortSignal }) =>
      cvApi.upload(selected, setProgress, signal),
    onSuccess: async (cv) => {
      setProgress(100);
      notify("Upload complete. Analysis is pending.");
      await queryClient.invalidateQueries({ queryKey: cvKeys.list() });
      navigate(`/candidate/cvs/${cv.id}`);
    },
    onError: (failure) => {
      setError(
        failure instanceof DOMException && failure.name === "AbortError"
          ? "Upload cancelled. Your file was not submitted."
          : errorMessage(failure, "The CV could not be uploaded. Please try again."),
      );
      setProgress(0);
    },
    onSettled: () => { abortController.current = null; },
  });
  useEffect(
    () => () => {
      abortController.current?.abort();
    },
    [],
  );
  function choose(next?: File) {
    if (!next) return;
    const extension = next.name.split(".").pop()?.toLowerCase();
    if (!next.size) {
      setError("Choose a non-empty PDF or DOCX file.");
      setFile(undefined);
    } else if (extension !== "pdf" && extension !== "docx") {
      setError("Choose a PDF or DOCX file.");
      setFile(undefined);
    } else if (!policyQuery.data) {
      setError("Upload requirements are still loading. Please try again.");
      setFile(undefined);
    } else if (next.type && !policyQuery.data.acceptedMimeTypes.includes(next.type)) {
      setError("Choose a PDF or DOCX file.");
      setFile(undefined);
    } else if (next.size > policyQuery.data.maxBytes) {
      setError(`This file is larger than ${formatBytes(policyQuery.data.maxBytes)}. Choose a smaller CV.`);
      setFile(undefined);
    } else {
      setError("");
      setFile(next);
    }
  }
  function startUpload() {
    if (!file || uploadMutation.isPending) return;
    setError("");
    setProgress(0);
    const controller = new AbortController();
    abortController.current = controller;
    uploadMutation.mutate({ selected: file, signal: controller.signal });
  }
  return (
    <>
      <PageHeader
        title="Let your experience speak"
        subtitle="Add your CV and preview the AI-assisted analysis journey."
      />
      <Card className="form-card">
        <Notice>Your original document is stored privately and can be accessed only by authorized users.</Notice>
        {policyQuery.isPending && <Notice>Loading upload requirements…</Notice>}
        {policyQuery.isError && <Notice danger>Upload requirements could not be loaded. <Button variant="ghost" onClick={() => void policyQuery.refetch()}>Try again</Button></Notice>}
        <div
          className="upload-zone"
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            choose(e.dataTransfer.files[0]);
          }}
        >
          <UploadCloud size={40} />
          <h2>{file ? file.name : "Drop your CV here"}</h2>
          <p>PDF or DOCX · Up to {policyQuery.data ? formatBytes(policyQuery.data.maxBytes) : "the configured limit"}</p>
          <label className="button secondary">
            Choose file
            <input
              className="file-input"
              type="file"
              accept=".pdf,.docx"
              disabled={!policyQuery.data || uploadMutation.isPending}
              aria-label="Choose CV file"
              onChange={(e) => choose(e.target.files?.[0])}
            />
          </label>
        </div>
        {error && <Notice danger>{error}</Notice>}
        {uploadMutation.isPending && (
          <div className="upload-progress" role="status" aria-live="polite">
            <div className="progress-label">
              <strong>Uploading {file?.name}</strong>
              <span>{progress}%</span>
            </div>
            <progress
              value={progress}
              max={100}
              aria-label="CV upload progress"
            />
            <p className="muted">
              Keep this page open until the upload finishes.
            </p>
          </div>
        )}
        <div className="form-actions">
          {uploadMutation.isPending ? (
            <Button variant="secondary" onClick={() => abortController.current?.abort()}>Cancel upload</Button>
          ) : (
            <ActionLink secondary to="/candidate/cvs">Cancel</ActionLink>
          )}
          <Button
            disabled={!file || uploadMutation.isPending || !policyQuery.data}
            onClick={startUpload}
          >
            {uploadMutation.isPending ? "Uploading CV…" : "Upload CV"}
            <ArrowRight size={16} />
          </Button>
        </div>
      </Card>
    </>
  );
}
export function CvDetail() {
  const { id } = useParams();
  const { notify } = useDemo();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [deleting, setDeleting] = useState(false);
  const [actionError, setActionError] = useState("");
  const cvQuery = useQuery({
    queryKey: cvKeys.detail(id ?? ""),
    queryFn: () => cvApi.detail(id!),
    enabled: Boolean(id),
  });
  const profileQuery = useQuery({ queryKey: candidateProfileQueryKey, queryFn: candidateApi.profile });
  const primaryMutation = useMutation({
    mutationFn: (cv: CvView) => cvApi.setPrimary(cv, profileQuery.data!.version),
    onSuccess: async (response) => {
      setActionError("");
      queryClient.setQueryData(cvKeys.detail(response.cv.id), response.cv);
      notify("Primary CV updated.");
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: cvKeys.list() }),
        queryClient.invalidateQueries({ queryKey: candidateProfileQueryKey }),
        queryClient.invalidateQueries({ queryKey: applicationCvOptionsQueryKey }),
      ]);
    },
    onError: async (failure) => {
      setActionError(errorMessage(failure, "The primary CV could not be updated. Please try again."));
      if (failure instanceof ApiError && failure.status === 409)
        await Promise.all([cvQuery.refetch(), profileQuery.refetch()]);
    },
  });
  const deleteMutation = useMutation({
    mutationFn: cvApi.delete,
    onSuccess: async () => {
      notify("CV deletion started.");
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: cvKeys.all }),
        queryClient.invalidateQueries({ queryKey: candidateProfileQueryKey }),
        queryClient.invalidateQueries({ queryKey: applicationCvOptionsQueryKey }),
      ]);
      navigate("/candidate/cvs");
    },
    onError: async (failure) => {
      setActionError(
        failure instanceof ApiError && failure.code === "CV_RETAINED_BY_APPLICATION"
          ? "This CV is retained by an application and cannot be deleted."
          : errorMessage(failure, "The CV could not be deleted. Please try again."),
      );
      if (failure instanceof ApiError && failure.status === 409) await cvQuery.refetch();
    },
  });
  const downloadMutation = useMutation({
    mutationFn: async (cv: CvView) => ({ cv, blob: await cvApi.download(cv.id) }),
    onSuccess: ({ cv, blob }) => {
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = cv.originalFilename;
      anchor.click();
      URL.revokeObjectURL(url);
      notify("CV download started.");
    },
    onError: (failure) => setActionError(errorMessage(failure, "The CV could not be downloaded. Please try again.")),
  });
  if (cvQuery.isPending)
    return (
      <>
        <PageHeader title="CV details" subtitle="Loading your document metadata and available actions." />
        <Notice>Loading CV details…</Notice>
      </>
    );
  if (!cvQuery.data)
    return (
      <Empty
        title="CV unavailable"
        description={cvQuery.isError ? "This CV could not be loaded. It may no longer be available." : undefined}
        action={<ActionLink to="/candidate/cvs">Back to CVs</ActionLink>}
      />
    );
  const cv = cvQuery.data;
  const status = analysisStatus(cv);
  return (
    <>
      <PageHeader
        title={cv.originalFilename}
        subtitle={`${cvFormat(cv)} · ${formatBytes(cv.sizeBytes)} · Uploaded ${formatCvDate(cv.uploadedAt)}`}
        action={
          <ActionLink secondary to="/candidate/cvs">
            All CVs
          </ActionLink>
        }
      />
      {actionError && <Notice danger>{actionError}</Notice>}
      {cv.deletionState === "PENDING" && <Notice>This CV is being deleted and is no longer available for use.</Notice>}
      <div className="detail-grid">
        <Card>
          <div className="section-heading">
            <h2>CV analysis</h2>
            <Badge>{status}</Badge>
          </div>
          {status === "Completed" ? (
            <>
              <h3>Your experience, brought together.</h3>
              <p>
                Analysis is complete. Review the AI-assisted suggestions before
                adding them to your profile.
              </p>
              <ActionLink to={`/candidate/cvs/${cv.id}/analysis`}>
                Review extracted details
                <ArrowRight size={16} />
              </ActionLink>
            </>
          ) : status === "Failed" ? (
            <>
              <Notice danger>
                The AI provider is temporarily unavailable. Your CV is still
                available, and you can continue using non-AI features.
              </Notice>
              <ActionLink secondary to={`/candidate/cvs/${cv.id}/analysis`}>
                View retry options
              </ActionLink>
            </>
          ) : (
            <>
              <p>
                {status === "Pending"
                  ? "Your CV is waiting for analysis."
                  : "Reviewing experience, education, and skills…"}
              </p>
              <progress
                max={100}
                aria-label="Analysis progress"
              />
              <p className="muted">
                You can keep exploring jobs while analysis continues.
              </p>
              <ActionLink secondary to={`/candidate/cvs/${cv.id}/analysis`}>
                View analysis status
              </ActionLink>
            </>
          )}
        </Card>
        <Card>
          <FileText size={32} />
          <h3>Your original document</h3>
          <dl className="metadata-list">
            <div>
              <dt>Format</dt>
              <dd>{cvFormat(cv)}</dd>
            </div>
            <div>
              <dt>File size</dt>
              <dd>{formatBytes(cv.sizeBytes)}</dd>
            </div>
            <div>
              <dt>Uploaded</dt>
              <dd>{formatCvDate(cv.uploadedAt)}</dd>
            </div>
            <div>
              <dt>Primary CV</dt>
              <dd>{cv.primary ? "Yes" : "No"}</dd>
            </div>
          </dl>
          <div className="stack">
            <Button
              variant="secondary"
              disabled={!cv.capabilities.canDownload || downloadMutation.isPending}
              onClick={() => downloadMutation.mutate(cv)}
            >
              <Download size={17} />
              Download CV
            </Button>
            <Button
              variant="secondary"
              disabled={cv.primary || !cv.capabilities.canSetPrimary || !profileQuery.data || primaryMutation.isPending}
              onClick={() => primaryMutation.mutate(cv)}
            >
              {cv.primary ? "Primary CV" : "Set as primary"}
            </Button>
            <Button
              variant="danger"
              disabled={!cv.capabilities.canDelete || deleteMutation.isPending}
              title={cv.capabilities.deleteBlockedReason ?? "Delete CV"}
              onClick={() => setDeleting(true)}
            >
              <Trash2 size={17} />
              Delete CV
            </Button>
            {cv.capabilities.deleteBlockedReason && (
              <p className="caption muted">
                {cv.capabilities.deleteBlockedReason} It cannot be deleted.
              </p>
            )}
          </div>
        </Card>
      </div>
      {deleting && (
        <Modal
          title="Delete this CV?"
          confirm="Delete CV"
          onClose={() => setDeleting(false)}
          onConfirm={() => deleteMutation.mutate(cv)}
        >
          {`This permanently removes ${cv.originalFilename}. Its analysis will no longer be available.`}
        </Modal>
      )}
    </>
  );
}
