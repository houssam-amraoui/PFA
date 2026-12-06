import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Link,
  useNavigate,
  useParams,
  useSearchParams,
} from "react-router-dom";
import {
  ArrowRight,
  CalendarDays,
  Clock,
  Video,
  MapPin,
  Phone,
  Check,
  FileText,
} from "lucide-react";
import { z } from "zod";
import { useDemo } from "../../shared/prototype-store";
import { type Role } from "../../shared/data";
import { ApiError } from "../auth/auth-api";
import { useAuth } from "../auth/auth-session";
import { cvApi } from "../cv/cv-api";
import { jobApi, companyJobsQueryKey, jobDetailQueryKey } from "../jobs/job-api";
import {
  applicationApi,
  applicationKeys,
  isRecruiterApplication,
  type ApplicationStatus,
  type CandidateApplication,
  type NoteView,
  type RecruiterApplication,
  type RecruiterApplicationCard,
} from "./application-api";
import {
  interviewApi,
  interviewKeys,
  type CandidateResponse,
  type InterviewInput,
  type InterviewMode,
  type InterviewView,
} from "../interviews/interview-api";
import {
  ActionLink,
  Badge,
  Button,
  Card,
  EditorForm,
  Empty,
  Modal,
  Notice,
  Pagination,
  PageHeader,
  SearchInput,
  type Field,
} from "../../components/ui";
import { messages } from "../../shared/messages";

const applicationStatuses: ApplicationStatus[] = [
  "SUBMITTED",
  "UNDER_REVIEW",
  "SHORTLISTED",
  "INTERVIEW",
  "ACCEPTED",
  "REJECTED",
  "WITHDRAWN",
];

function statusLabel(status: ApplicationStatus) {
  return status.replaceAll("_", " ").toLowerCase().replace(/^./, (value) => value.toUpperCase());
}

function roleLabel(role: string) {
  return role.replaceAll("_", " ").toLowerCase().replace(/^./, (value) => value.toUpperCase());
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(value));
}

function formatDateTime(value: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

function safeMessage(error: unknown, fallback: string) {
  return error instanceof ApiError ? error.message : fallback;
}

function dateAfterToday(days: number) {
  const value = new Date();
  value.setDate(value.getDate() + days);
  return `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, "0")}-${String(value.getDate()).padStart(2, "0")}`;
}

function zonedMinute(zone: string, instant = new Date()) {
  try {
    const parts = new Intl.DateTimeFormat("en-CA", {
      timeZone: zone,
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
      hourCycle: "h23",
    }).formatToParts(instant);
    const part = (type: Intl.DateTimeFormatPartTypes) =>
      parts.find((item) => item.type === type)?.value ?? "";
    return `${part("year")}-${part("month")}-${part("day")}T${part("hour")}:${part("minute")}`;
  } catch {
    return "";
  }
}

function isSafeMeetingUrl(value: string) {
  try {
    const url = new URL(value);
    return (url.protocol === "https:" || url.protocol === "http:")
      && !url.username
      && !url.password;
  } catch {
    return false;
  }
}

function interviewLabel(value: string) {
  return value.toLowerCase().replace(/^./, (first) => first.toUpperCase());
}

function offsetMinutesAt(zone: string, instant: Date) {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: zone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hourCycle: "h23",
  }).formatToParts(instant);
  const part = (type: Intl.DateTimeFormatPartTypes) =>
    Number(parts.find((item) => item.type === type)?.value);
  const renderedAsUtc = Date.UTC(
    part("year"),
    part("month") - 1,
    part("day"),
    part("hour"),
    part("minute"),
    part("second"),
  );
  return Math.round((renderedAsUtc - instant.getTime()) / 60_000);
}

function scheduledAtWithOffset(date: string, time: string, zone: string) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(date);
  const timeMatch = /^(\d{2}):(\d{2})$/.exec(time);
  if (!match || !timeMatch) return null;
  try {
    const localAsUtc = Date.UTC(
      Number(match[1]),
      Number(match[2]) - 1,
      Number(match[3]),
      Number(timeMatch[1]),
      Number(timeMatch[2]),
    );
    let offset = offsetMinutesAt(zone, new Date(localAsUtc));
    let instant = new Date(localAsUtc - offset * 60_000);
    const resolvedOffset = offsetMinutesAt(zone, instant);
    if (resolvedOffset !== offset) {
      offset = resolvedOffset;
      instant = new Date(localAsUtc - offset * 60_000);
    }
    if (zonedMinute(zone, instant) !== `${date}T${time}`) return null;
    const sign = offset >= 0 ? "+" : "-";
    const absolute = Math.abs(offset);
    const suffix = `${sign}${String(Math.floor(absolute / 60)).padStart(2, "0")}:${String(absolute % 60).padStart(2, "0")}`;
    return { value: `${date}T${time}:00${suffix}`, instant };
  } catch {
    return null;
  }
}

function localInterviewParts(interview: InterviewView) {
  const local = zonedMinute(interview.timeZone, new Date(interview.scheduledAt));
  return { date: local.slice(0, 10), time: local.slice(11, 16) };
}

export function Apply() {
  const { id } = useParams();
  const { showToast } = useDemo();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [submissionError, setSubmissionError] = useState("");
  const jobQuery = useQuery({
    queryKey: jobDetailQueryKey(id ?? "unavailable"),
    queryFn: () => jobApi.detail(id!),
    enabled: Boolean(id),
  });
  const cvsQuery = useQuery({
    queryKey: ["cvs", "list"],
    queryFn: cvApi.list,
  });
  const submit = useMutation({
    mutationFn: ({ cvId, coverLetter }: { cvId: string; coverLetter: string | null }) =>
      applicationApi.submit(id!, cvId, coverLetter),
    retry: false,
  });
  if (jobQuery.isPending || cvsQuery.isPending)
    return <><PageHeader title="Submit application" subtitle="Choose the CV that best represents you." /><Card><p role="status">Loading application form…</p></Card></>;
  if (jobQuery.isError || cvsQuery.isError || !jobQuery.data)
    return <><PageHeader title="Submit application" subtitle="Choose the CV that best represents you." /><Notice danger>Application details could not be loaded. <Button variant="secondary" onClick={() => { void jobQuery.refetch(); void cvsQuery.refetch(); }}>Retry</Button></Notice></>;
  const job = jobQuery.data;
  const cvs = cvsQuery.data?.items ?? [];
  return (
    <>
      <PageHeader title={`Apply to ${job.company.name}`} subtitle={job.title} />
      <Card className="form-card">
        {cvs.length ? (
          <EditorForm
            fields={[
              {
                name: "cv",
                label: "Choose your CV",
                required: true,
                options: cvs.map((c) => c.originalFilename),
                value: cvs.find((c) => c.primary)?.originalFilename ?? cvs[0].originalFilename,
              },
              {
                name: "letter",
                label: "Cover letter (optional)",
                type: "textarea",
                help: "Tell the team why this opportunity interests you.",
                rule: z
                  .string()
                  .max(5000, "Keep your cover letter to 5,000 characters or fewer."),
              },
            ]}
            submit="Submit application"
            cancelTo={`/candidate/jobs/${id}`}
            submitting={submit.isPending}
            submissionError={submissionError}
            onSave={async (v) => {
              setSubmissionError("");
              const selectedCv = cvs.find((cv) => cv.originalFilename === v.cv);
              if (!selectedCv) return;
              try {
                const application = await submit.mutateAsync({ cvId: selectedCv.id, coverLetter: v.letter.trim() || null });
                await queryClient.invalidateQueries({ queryKey: applicationKeys.all });
                showToast("Application submitted.");
                navigate(`/candidate/applications/${application.id}`);
              } catch (error) {
                if (error instanceof ApiError && error.status === 0) {
                  try {
                    const existing = await applicationApi.candidateList({ jobId: id, size: 1 });
                    if (existing.items[0]) {
                      navigate(`/candidate/applications/${existing.items[0].id}`);
                      return;
                    }
                  } catch {
                    // Preserve the original uncertain-submission message.
                  }
                }
                setSubmissionError(
                  error instanceof ApiError && error.code === "DUPLICATE_APPLICATION"
                    ? "You already have an active application for this job. Open My applications to review it."
                    : safeMessage(error, "The application could not be submitted. Please try again."),
                );
              }
            }}
          />
        ) : (
          <Empty
            title="Add a CV first"
            action={
              <ActionLink to="/candidate/cvs/upload">Upload CV</ActionLink>
            }
          />
        )}
      </Card>
    </>
  );
}
export function Applications({ role }: { role: Role }) {
  const { session } = useAuth();
  const [params, setParams] = useSearchParams();
  const candidate = role === "candidate";
  const query = params.get("q") ?? "";
  const status = params.get("status") ?? "All statuses";
  const selectedJob = params.get("job") ?? "All jobs";
  const suppliedPage = Number(params.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const companyId = session?.membership?.companyId;
  const filters = {
    q: query.trim() || undefined,
    status: status === "All statuses" ? undefined : [status as ApplicationStatus],
    jobId: selectedJob === "All jobs" ? undefined : selectedJob,
    sort: "submittedAt,desc" as const,
    page: page - 1,
    size: 3,
  };
  const applicationsQuery = useQuery({
    queryKey: candidate
      ? applicationKeys.candidateList(filters)
      : applicationKeys.companyList(companyId ?? "unavailable", filters),
    queryFn: () => candidate
      ? applicationApi.candidateList(filters)
      : applicationApi.companyList(companyId!, filters),
    enabled: candidate || Boolean(companyId),
  });
  const jobsFilters = { sort: "createdAt,desc" as const, page: 0, size: 100 };
  const jobsQuery = useQuery({
    queryKey: companyJobsQueryKey(companyId ?? "unavailable", jobsFilters),
    queryFn: () => jobApi.companyJobs(companyId!, jobsFilters),
    enabled: !candidate && Boolean(companyId),
  });
  const companyJobs = jobsQuery.data?.items ?? [];
  const setFilter = (name: string, value: string, defaultValue: string) => {
    const next = new URLSearchParams(params);
    if (!value || value === defaultValue) next.delete(name);
    else next.set(name, value);
    next.delete("page");
    setParams(next, { replace: true });
  };
  const results = applicationsQuery.data?.items ?? [];
  return (
    <>
      <PageHeader
        title={candidate ? "Your applications" : "Application pipeline"}
        subtitle={
          candidate
            ? "Every step forward, all in one place."
            : "Good people. Clear next steps. Keep your hiring moving."
        }
      />
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={(value) => setFilter("q", value, "")}
          placeholder={
            candidate ? "Search applications" : "Search candidate or job"
          }
        />
        {!candidate && (
          <label>
            Job
            <select
              value={selectedJob}
              onChange={(event) =>
                setFilter("job", event.target.value, "All jobs")
              }
            >
              <option value="All jobs">All jobs</option>
              {companyJobs.map((job) => (
                <option key={job.id} value={job.id}>
                  {job.title}
                </option>
              ))}
            </select>
          </label>
        )}
        <label>
          Status
          <select
            value={status}
            onChange={(event) =>
              setFilter("status", event.target.value, "All statuses")
            }
          >
            {(["All statuses", ...applicationStatuses] as const).map((s) => (
              <option key={s} value={s}>{s === "All statuses" ? s : statusLabel(s)}</option>
            ))}
          </select>
        </label>
        {(query || status !== "All statuses" || selectedJob !== "All jobs") && (
          <Button variant="ghost" onClick={() => setParams({}, { replace: true })}>
            Clear filters
          </Button>
        )}
      </div>
      {!candidate && (
        <div className="pipeline-summary">
          {(["SUBMITTED", "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW"] as ApplicationStatus[]).map(
            (s) => (
              <Button
                key={s}
                variant="secondary"
                onClick={() => setFilter("status", s, "All statuses")}
              >
                {statusLabel(s)}
                <Badge>
                  {results.filter((application) => application.currentStatus === s).length}
                </Badge>
              </Button>
            ),
          )}
        </div>
      )}
      {applicationsQuery.isPending ? <Card><p role="status">Loading applications…</p></Card> : applicationsQuery.isError ? (
        <Notice danger>Applications could not be loaded. <Button variant="secondary" onClick={() => void applicationsQuery.refetch()}>Retry</Button></Notice>
      ) : <Card className="flush">
        <div
          className="table-scroll"
          tabIndex={0}
          role="region"
          aria-label={messages.tables.applications}
        >
          <table>
            <caption>
              {candidate ? "Application tracking" : "Company applications"} ·{" "}
              {applicationsQuery.data?.totalElements ?? 0} records
            </caption>
            <thead>
              <tr>
                {!candidate && <th>Candidate</th>}
                <th>Opportunity</th>
                <th>Applied</th>
                <th>Status</th>
                <th>
                  <span className="sr-only">Open application</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {results.map((a) => (
                <tr key={a.id}>
                  {!candidate && (
                    <td>
                      <strong>{(a as RecruiterApplicationCard).candidate.displayName}</strong>
                    </td>
                  )}
                  <td>
                    <strong>{a.job.title}</strong>
                    <small>{a.job.company.name}</small>
                  </td>
                  <td>{formatDate(a.submittedAt)}</td>
                  <td>
                    <Badge>{statusLabel(a.currentStatus)}</Badge>
                  </td>
                  <td>
                    <Link
                      className="text-link"
                      aria-label={`View application for ${a.job.title}`}
                      to={`/${role}/applications/${a.id}`}
                    >
                      View
                      <ArrowRight size={16} />
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {!results.length && (
          <Empty
            title="No applications match these filters"
            description="Try another candidate, job, or application status."
            action={
              <Button onClick={() => setParams({}, { replace: true })}>
                Clear filters
              </Button>
            }
          />
        )}
      </Card>}
      {applicationsQuery.data && (
        <Pagination page={page} total={applicationsQuery.data.totalElements} size={3} onChange={(nextPage) => {
          const next = new URLSearchParams(params);
          if (nextPage === 1) next.delete("page"); else next.set("page", String(nextPage));
          setParams(next);
        }} />
      )}
    </>
  );
}
function NoteEditor({ applicationId, note }: { applicationId: string; note: NoteView }) {
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState(false);
  const [content, setContent] = useState(note.content);
  const [error, setError] = useState("");
  const update = useMutation({
    mutationFn: () => applicationApi.updateNote(applicationId, note, content.trim()),
    onSuccess: async () => {
      setEditing(false);
      await queryClient.invalidateQueries({ queryKey: applicationKeys.notes(applicationId) });
    },
    onError: async (failure) => {
      setError(safeMessage(failure, "The note could not be updated."));
      if (failure instanceof ApiError && failure.code === "VERSION_CONFLICT")
        await queryClient.invalidateQueries({ queryKey: applicationKeys.notes(applicationId) });
    },
  });
  return (
    <div className="record-row">
      <div>
        <strong>{note.author.displayName}</strong>
        <small>{formatDateTime(note.updatedAt)}</small>
        {editing ? (
          <label className="field" htmlFor={`private-note-${note.id}`}>Edit private note<textarea id={`private-note-${note.id}`} rows={3} value={content} onChange={(event) => { setContent(event.target.value); setError(""); }} /></label>
        ) : <p>{note.content}</p>}
        {error && <small className="field-error">{error}</small>}
      </div>
      {note.canEdit && <div className="actions">{editing ? <><Button variant="secondary" onClick={() => { setEditing(false); setContent(note.content); setError(""); }}>Cancel</Button><Button disabled={update.isPending || !content.trim() || content.trim().length > 5000} onClick={() => update.mutate()}>Save changes</Button></> : <Button variant="secondary" onClick={() => setEditing(true)}>Edit note</Button>}</div>}
    </div>
  );
}

export function ApplicationDetail({ role }: { role: Role }) {
  const { id } = useParams();
  const candidate = role === "candidate";
  const { showToast } = useDemo();
  const queryClient = useQueryClient();
  const [confirm, setConfirm] = useState<ApplicationStatus | null>(null);
  const [newStatus, setNewStatus] = useState<ApplicationStatus>("SUBMITTED");
  const [actionError, setActionError] = useState("");
  const [note, setNote] = useState("");
  const [noteError, setNoteError] = useState("");
  const detailQuery = useQuery({
    queryKey: applicationKeys.detail(id ?? "unavailable"),
    queryFn: () => applicationApi.detail(id!),
    enabled: Boolean(id),
  });
  const historyQuery = useQuery({
    queryKey: applicationKeys.history(id ?? "unavailable"),
    queryFn: () => applicationApi.history(id!),
    enabled: Boolean(id),
  });
  const notesQuery = useQuery({
    queryKey: applicationKeys.notes(id ?? "unavailable"),
    queryFn: () => applicationApi.notes(id!),
    enabled: Boolean(id && !candidate),
  });
  const refreshApplication = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: applicationKeys.detail(id!) }),
      queryClient.invalidateQueries({ queryKey: applicationKeys.history(id!) }),
      queryClient.invalidateQueries({ queryKey: applicationKeys.all }),
    ]);
  };
  const withdraw = useMutation({
    mutationFn: (application: CandidateApplication) => applicationApi.withdraw(application),
    onSuccess: async () => { setConfirm(null); showToast("Application withdrawn."); await refreshApplication(); },
    onError: async (error) => {
      setConfirm(null);
      setActionError(error instanceof ApiError && error.code === "INVALID_APPLICATION_TRANSITION" ? "This application can no longer be withdrawn." : safeMessage(error, "The application could not be withdrawn."));
      if (error instanceof ApiError && ["VERSION_CONFLICT", "INVALID_APPLICATION_TRANSITION"].includes(error.code)) await refreshApplication();
    },
  });
  const updateStatus = useMutation({
    mutationFn: ({ application, status }: { application: RecruiterApplication; status: ApplicationStatus }) => applicationApi.updateStatus(application, status),
    onSuccess: async () => { setConfirm(null); showToast("Application status updated."); await refreshApplication(); },
    onError: async (error) => {
      setConfirm(null);
      setActionError(error instanceof ApiError && error.code === "INVALID_APPLICATION_TRANSITION" ? "That status transition is no longer available." : safeMessage(error, "The application status could not be updated."));
      if (error instanceof ApiError && ["VERSION_CONFLICT", "INVALID_APPLICATION_TRANSITION"].includes(error.code)) await refreshApplication();
    },
  });
  const createNote = useMutation({
    mutationFn: (content: string) => applicationApi.createNote(id!, content),
    onSuccess: async () => { setNote(""); showToast("Private note saved."); await queryClient.invalidateQueries({ queryKey: applicationKeys.notes(id!) }); },
    onError: (error) => setNoteError(safeMessage(error, "The private note could not be saved.")),
  });
  const download = useMutation({
    mutationFn: (application: RecruiterApplication) => applicationApi.downloadSubmittedCv(application),
    onSuccess: (blob, application) => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = application.cv.originalFilename;
      link.click();
      URL.revokeObjectURL(url);
    },
    onError: (error) => setActionError(safeMessage(error, "The submitted CV could not be downloaded.")),
  });
  const application = detailQuery.data;
  const recruiterApplication = application && isRecruiterApplication(application) ? application : null;
  useEffect(() => {
    if (recruiterApplication?.allowedStatusTransitions[0]) setNewStatus(recruiterApplication.allowedStatusTransitions[0]);
  }, [recruiterApplication?.currentStatus, recruiterApplication?.version]);
  if (detailQuery.isPending || historyQuery.isPending)
    return <><PageHeader title="Application details" subtitle="Review application progress." /><Card><p role="status">Loading application…</p></Card></>;
  if (detailQuery.isError || historyQuery.isError || !application || (candidate === isRecruiterApplication(application))) {
    const unavailable = detailQuery.error instanceof ApiError && detailQuery.error.status === 404;
    return unavailable ? <Empty title="Application unavailable" action={<ActionLink to={`/${role}/applications`}>Back to applications</ActionLink>} /> : <Notice danger>Application details could not be loaded. <Button variant="secondary" onClick={() => { void detailQuery.refetch(); void historyQuery.refetch(); }}>Retry</Button></Notice>;
  }
  const title = candidate ? application.job.title : recruiterApplication!.candidate.displayName;
  const summary = candidate
    ? "You’ve taken the first step. Follow your progress here."
    : recruiterApplication!.candidateProfile.professional.summary
      ?? recruiterApplication!.candidateProfile.professional.headline
      ?? "No professional summary was provided.";
  return (
    <>
      <PageHeader title={title} subtitle={`${application.job.title}${candidate ? ` at ${application.job.company.name}` : ""} · Applied ${formatDate(application.submittedAt)}`} action={<Badge>{statusLabel(application.currentStatus)}</Badge>} />
      {actionError && <Notice danger>{actionError}</Notice>}
      <div className="detail-grid">
        <div className="stack">
          <Card>
            <h2>{candidate ? "Your application" : "Candidate overview"}</h2>
            <p>{summary}</p>
            <div className="actions">
              <ActionLink secondary to={`/${role}/jobs/${application.job.id}`}>View job</ActionLink>
              {candidate ? <ActionLink secondary to={`/candidate/cvs/${application.cv.id}`}><FileText size={16} />{application.cv.originalFilename}</ActionLink> : <Button variant="secondary" disabled={download.isPending} onClick={() => download.mutate(recruiterApplication!)}><FileText size={16} />{download.isPending ? "Downloading CV…" : "Download submitted CV"}</Button>}
            </div>
          </Card>
          <Card><h2>Cover letter</h2><p>{application.coverLetter ?? "No cover letter was included with this application."}</p></Card>
          <Card>
            <h2>Application timeline</h2>
            <ol className="timeline">
              {(historyQuery.data?.items ?? []).map((step) => (
                <li key={step.id}><span className="timeline-icon"><Check size={14} /></span><div><strong>{statusLabel(step.toStatus)}</strong><p>{formatDateTime(step.changedAt)} · Changed by {step.actor.displayName} ({roleLabel(step.actor.role)})</p>{step.note && <p>{step.note}</p>}</div></li>
              ))}
            </ol>
          </Card>
          {!candidate && (
            <Card>
              <h2>Private recruiter notes</h2>
              <p className="muted">Visible only to authorized recruiters and company administrators.</p>
              <label className="field" htmlFor="new-private-note">Internal note<textarea id="new-private-note" rows={4} value={note} onChange={(event) => { setNote(event.target.value); setNoteError(""); }} aria-invalid={Boolean(noteError)} aria-describedby="private-note-error" /><small id="private-note-error" className={noteError ? "field-error" : "muted"}>{noteError || "Up to 5,000 characters. Never visible to candidates."}</small></label>
              <Button disabled={createNote.isPending} onClick={() => {
                const content = note.trim();
                if (!content) return setNoteError("Enter a private note before saving.");
                if (content.length > 5000) return setNoteError("Keep the private note to 5,000 characters or fewer.");
                createNote.mutate(content);
              }}>{createNote.isPending ? "Saving note…" : "Save note"}</Button>
              {notesQuery.isPending ? <p role="status">Loading private notes…</p> : notesQuery.isError ? <Notice danger>Private notes could not be loaded. <Button variant="secondary" onClick={() => void notesQuery.refetch()}>Retry</Button></Notice> : <div className="stack">{notesQuery.data?.items.map((item) => <NoteEditor key={item.id} applicationId={id!} note={item} />)}{notesQuery.data?.items.length === 0 && <p className="muted">No private notes yet.</p>}</div>}
            </Card>
          )}
        </div>
        <aside className="stack"><Card><h3>Next steps</h3>{candidate ? <><p>Keep an eye on your interview invitations and application updates.</p><ActionLink secondary to="/candidate/interviews">View invitations</ActionLink>{(application as CandidateApplication).canWithdraw && <div className="spaced"><Button variant="danger" onClick={() => setConfirm("WITHDRAWN")}>Withdraw application</Button></div>}</> : <>{recruiterApplication!.allowedStatusTransitions.length ? <><label className="field">Preview status<select value={newStatus} onChange={(event) => setNewStatus(event.target.value as ApplicationStatus)}>{recruiterApplication!.allowedStatusTransitions.map((status) => <option key={status} value={status}>{statusLabel(status)}</option>)}</select></label><Button onClick={() => setConfirm(newStatus)}>Update status</Button></> : <Notice>This application is complete. Its status can no longer be changed.</Notice>}{recruiterApplication!.canScheduleInterview && <div className="spaced"><ActionLink secondary to={`/${role}/applications/${id}/schedule`}>Schedule interview</ActionLink></div>}</>}</Card></aside>
      </div>
      {confirm && <Modal title={confirm === "WITHDRAWN" ? "Withdraw your application?" : "Update application status?"} confirm={confirm === "WITHDRAWN" ? "Withdraw application" : "Confirm status"} onClose={() => setConfirm(null)} onConfirm={() => {
        setActionError("");
        if (confirm === "WITHDRAWN") withdraw.mutate(application as CandidateApplication);
        else updateStatus.mutate({ application: recruiterApplication!, status: confirm });
      }}>{confirm === "WITHDRAWN" ? "This removes the application from the active hiring process. You cannot undo this change." : `Change this application from “${statusLabel(application.currentStatus)}” to “${statusLabel(confirm)}”? The candidate will see the new status in their timeline.`}</Modal>}
    </>
  );
}
export function Interviews({
  role,
  detail = false,
  edit = false,
}: {
  role: Role;
  detail?: boolean;
  edit?: boolean;
}) {
  const { id } = useParams();
  const { session } = useAuth();
  const { showToast } = useDemo();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const responseFilter = params.get("response") ?? "All responses";
  const dateFilter = params.get("date") ?? "Upcoming";
  const jobFilter = params.get("job") ?? "All jobs";
  const suppliedPage = Number(params.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const [confirm, setConfirm] = useState("");
  const [submissionError, setSubmissionError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [actionError, setActionError] = useState("");
  const [dateCutoff] = useState(() => new Date().toISOString());
  const candidate = role === "candidate";
  const companyId = session?.membership?.companyId;
  const detailQuery = useQuery({
    queryKey: interviewKeys.detail(id ?? "unavailable"),
    queryFn: () => interviewApi.detail(id!),
    enabled: Boolean(id && detail),
  });
  const applicationQuery = useQuery({
    queryKey: applicationKeys.detail(id ?? "unavailable"),
    queryFn: () => applicationApi.detail(id!),
    enabled: Boolean(id && edit && !detail),
  });
  const listFilters = {
    response: responseFilter === "All responses"
      ? undefined
      : [responseFilter.toUpperCase() as CandidateResponse],
    jobId: !candidate && jobFilter !== "All jobs" ? jobFilter : undefined,
    from: dateFilter === "Upcoming" ? dateCutoff : undefined,
    to: dateFilter === "Past" ? dateCutoff : undefined,
    sort: (dateFilter === "Past" ? "scheduledAt,desc" : "scheduledAt,asc") as
      | "scheduledAt,asc"
      | "scheduledAt,desc",
    page: page - 1,
    size: 3,
  };
  const listQuery = useQuery({
    queryKey: interviewKeys.list(listFilters),
    queryFn: () => interviewApi.list(listFilters),
    enabled: !detail && !edit,
  });
  const jobsFilters = { sort: "createdAt,desc" as const, page: 0, size: 100 };
  const jobsQuery = useQuery({
    queryKey: companyJobsQueryKey(companyId ?? "unavailable", jobsFilters),
    queryFn: () => jobApi.companyJobs(companyId!, jobsFilters),
    enabled: !candidate && !detail && !edit && Boolean(companyId),
  });
  const refreshRelatedApplication = async (applicationId: string) => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: applicationKeys.detail(applicationId) }),
      queryClient.invalidateQueries({ queryKey: applicationKeys.history(applicationId) }),
      queryClient.invalidateQueries({ queryKey: applicationKeys.all }),
    ]);
  };
  const saveInterview = useMutation({
    mutationFn: ({ input, current }: { input: InterviewInput; current?: InterviewView }) => {
      if (current) return interviewApi.update(current, input);
      if (!applicationQuery.data) throw new Error("Application unavailable");
      return interviewApi.schedule(id!, input, applicationQuery.data.version);
    },
    onSuccess: async (saved) => {
      queryClient.setQueryData(interviewKeys.detail(saved.id), saved);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: interviewKeys.lists }),
        refreshRelatedApplication(saved.applicationId),
      ]);
      showToast(detail ? "Interview updated." : "Interview scheduled.");
      navigate(`/${role}/interviews/${saved.id}`);
    },
    onError: async (error) => {
      const fields: Record<string, string> = {};
      if (error instanceof ApiError) {
        const names: Record<string, string> = {
          scheduledAt: "date",
          timeZone: "zone",
          mode: "mode",
          locationOrUrl: "location",
          instructions: "instructions",
        };
        error.fieldErrors.forEach((item) => {
          const name = names[item.field];
          if (name) fields[name] = item.message;
        });
      }
      setFieldErrors(fields);
      setSubmissionError(
        error instanceof ApiError && error.code === "VERSION_CONFLICT"
          ? "This record changed while you were editing. Review the latest details and try again."
          : error instanceof ApiError && error.code === "APPLICATION_NOT_SCHEDULABLE"
            ? "This application is no longer eligible for interview scheduling."
            : error instanceof ApiError && error.code === "INTERVIEW_STARTED"
              ? "This interview has already started and can no longer be edited."
              : error instanceof ApiError && error.code === "APPLICATION_TERMINAL"
                ? "This application is complete, so the interview can no longer be edited."
                : safeMessage(error, "The interview could not be saved."),
      );
      if (error instanceof ApiError && error.code === "VERSION_CONFLICT" && detail)
        await detailQuery.refetch();
      if (error instanceof ApiError && error.code === "APPLICATION_NOT_SCHEDULABLE")
        await applicationQuery.refetch();
    },
  });
  const respond = useMutation({
    mutationFn: ({ current, response }: { current: InterviewView; response: "ACCEPTED" | "DECLINED" }) =>
      interviewApi.respond(current, response),
    onSuccess: async (updated) => {
      queryClient.setQueryData(interviewKeys.detail(updated.id), updated);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: interviewKeys.lists }),
        refreshRelatedApplication(updated.applicationId),
      ]);
      showToast(`Invitation ${interviewLabel(updated.candidateResponse).toLowerCase()}.`);
    },
    onError: async (error) => {
      setActionError(
        error instanceof ApiError && error.code === "RESPONSE_ALREADY_RECORDED"
          ? "A response has already been recorded for this invitation."
          : error instanceof ApiError && error.code === "INTERVIEW_STARTED"
            ? "This interview has already started."
            : error instanceof ApiError && error.code === "APPLICATION_TERMINAL"
              ? "This application is complete, so the invitation can no longer be changed."
              : error instanceof ApiError && error.code === "VERSION_CONFLICT"
                ? "This invitation changed. Review the latest details before responding."
                : safeMessage(error, "Your response could not be recorded."),
      );
      if (error instanceof ApiError && ["VERSION_CONFLICT", "RESPONSE_ALREADY_RECORDED", "INTERVIEW_STARTED", "APPLICATION_TERMINAL"].includes(error.code))
        await detailQuery.refetch();
    },
  });
  const interview = detailQuery.data;
  const updateFilter = (name: string, value: string, fallback: string) => {
    const next = new URLSearchParams(params);
    if (value === fallback) next.delete(name);
    else next.set(name, value);
    next.delete("page");
    setParams(next, { replace: true });
  };
  if (edit) {
    const loading = detail ? detailQuery.isPending : applicationQuery.isPending;
    const failed = detail ? detailQuery.isError || !interview : applicationQuery.isError || !applicationQuery.data;
    if (loading)
      return <><PageHeader title={detail ? "Edit interview" : "Make time to connect"} subtitle="Set up a clear, welcoming conversation with your candidate." /><Card><p role="status">Loading interview details…</p></Card></>;
    if (failed)
      return <Notice danger>Interview scheduling details could not be loaded. <Button variant="secondary" onClick={() => void (detail ? detailQuery.refetch() : applicationQuery.refetch())}>Retry</Button></Notice>;
    if (detail && !interview?.canEdit)
      return <Empty title="Interview can no longer be edited" action={<ActionLink to={`/${role}/interviews/${id}`}>Back to interview</ActionLink>} />;
    const local = interview ? localInterviewParts(interview) : null;
    const fields: Field[] = [
      {
        name: "title",
        label: "Interview title",
        required: true,
        value: interview?.job.title ?? applicationQuery.data?.job.title ?? "Interview",
        help: "This title comes from the related job.",
        readOnly: true,
      },
      {
        name: "date",
        label: "Date",
        type: "date",
        required: true,
        value: local?.date ?? dateAfterToday(7),
        help: "Choose a future date in the selected time zone.",
      },
      {
        name: "time",
        label: "Time",
        type: "time",
        required: true,
        value: local?.time ?? "10:00",
      },
      {
        name: "zone",
        label: "Time zone",
        options: ["Africa/Casablanca", "Europe/Paris", "UTC"],
        required: true,
        value: interview?.timeZone ?? "Africa/Casablanca",
      },
      {
        name: "mode",
        label: "Interview mode",
        options: ["Video", "Onsite", "Phone"],
        required: true,
        value: interview ? interviewLabel(interview.mode) : "Video",
      },
      {
        name: "location",
        label: "Meeting link, address, or phone",
        required: true,
        value: interview?.locationOrUrl ?? "https://meet.example.com/backend-interview",
        help: "Video requires an HTTP(S) link; onsite requires an address; phone requires dial-in details.",
      },
      {
        name: "instructions",
        label: "Instructions (optional)",
        type: "textarea",
        value: interview?.instructions ?? "",
        rule: z.string().max(5000, "Keep instructions to 5,000 characters or fewer."),
      },
    ];
    return (
      <>
        <PageHeader
          title={detail ? "Edit interview" : "Make time to connect"}
          subtitle="Set up a clear, welcoming conversation with your candidate."
        />
        <Card className="form-card">
          <EditorForm
            fields={fields}
            submit={detail ? "Save interview" : "Schedule interview"}
            cancelTo={detail ? `/${role}/interviews/${id}` : `/${role}/applications/${id}`}
            submitting={saveInterview.isPending}
            submissionError={submissionError}
            fieldErrors={fieldErrors}
            validate={(values, ctx) => {
              const scheduled = scheduledAtWithOffset(values.date, values.time, values.zone);
              if (!scheduled) {
                ctx.addIssue({ code: "custom", path: ["zone"], message: "Choose a valid time zone." });
              } else if (scheduled.instant <= new Date()) {
                ctx.addIssue({ code: "custom", path: ["date"], message: "Choose a future interview date and time." });
              }
              const location = values.location.trim();
              if (values.mode === "Onsite" && !location) {
                ctx.addIssue({ code: "custom", path: ["location"], message: "Enter the onsite interview address." });
              } else if (values.mode === "Phone" && !location) {
                ctx.addIssue({ code: "custom", path: ["location"], message: "Enter a dial-in number or phone instructions." });
              } else if (values.mode === "Video" && !isSafeMeetingUrl(location)) {
                ctx.addIssue({ code: "custom", path: ["location"], message: "Enter a valid HTTP(S) meeting link for a video interview." });
              }
              if (values.mode === "Video" && location.length > 2048) {
                ctx.addIssue({ code: "custom", path: ["location"], message: "Keep the meeting link to 2,048 characters or fewer." });
              }
              if (values.mode !== "Video" && location.length > 500) {
                ctx.addIssue({ code: "custom", path: ["location"], message: "Keep address or phone instructions to 500 characters or fewer." });
              }
            }}
            onSave={async (v) => {
              setSubmissionError("");
              setFieldErrors({});
              const scheduled = scheduledAtWithOffset(v.date, v.time, v.zone);
              if (!scheduled) return;
              await saveInterview.mutateAsync({
                current: interview,
                input: {
                  scheduledAt: scheduled.value,
                  timeZone: v.zone,
                  mode: v.mode.toUpperCase() as InterviewMode,
                  locationOrUrl: v.location.trim(),
                  instructions: v.instructions.trim() || null,
                },
              }).catch(() => undefined);
            }}
          />
        </Card>
      </>
    );
  }
  if (detail) {
    if (detailQuery.isPending)
      return <><PageHeader title="Interview details" subtitle="Review the scheduled conversation." /><Card><p role="status">Loading interview…</p></Card></>;
    if (detailQuery.isError || !interview) {
      const unavailable = detailQuery.error instanceof ApiError && detailQuery.error.status === 404;
      return unavailable ? <Empty title="Interview unavailable" action={<ActionLink to={`/${role}/interviews`}>Back to interviews</ActionLink>} /> : <Notice danger>Interview details could not be loaded. <Button variant="secondary" onClick={() => void detailQuery.refetch()}>Retry</Button></Notice>;
    }
    const local = localInterviewParts(interview);
    return (
      <>
        <PageHeader
          title="A conversation about what’s next"
          subtitle={`${interview.job.title} · ${interview.company.name}`}
          action={<Badge>{interviewLabel(interview.candidateResponse)}</Badge>}
        />
        {actionError && <Notice danger>{actionError}</Notice>}
        <Card className="form-card">
          <div className="interview-hero">
            <CalendarDays size={32} />
            <h2>
              {new Date(interview.scheduledAt).toLocaleDateString(
                "en-GB",
                { weekday: "long", day: "numeric", month: "long", timeZone: interview.timeZone },
              )}
            </h2>
            <p>
              <Clock size={16} />
              {local.time} · 45 minutes · {interview.timeZone}
            </p>
            <p>
              {interview.mode === "VIDEO" ? <Video size={16} /> : interview.mode === "PHONE" ? <Phone size={16} /> : <MapPin size={16} />}
              {interviewLabel(interview.mode)} · {interview.mode === "VIDEO" ? <a href={interview.locationOrUrl} target="_blank" rel="noreferrer">Open meeting link</a> : interview.locationOrUrl}
            </p>
          </div>
          {!candidate && <><h3>Candidate</h3><p>{interview.candidate.displayName}</p></>}
          <h3>Meet your interviewers</h3>
          <p>
            Sara El Mansouri · Talent partner
            <br />
            Omar Benali · Engineering lead
          </p>
          <h3>Before we meet</h3>
          <p>{interview.instructions ?? "No additional instructions were provided."}</p>
          <div className="actions">
            {candidate ? (
              interview.canRespond ? <>
                <Button
                  onClick={() => setConfirm("Accepted")}
                >
                  Accept invitation
                </Button>
                <Button variant="danger" onClick={() => setConfirm("Declined")}>
                  Decline invitation
                </Button>
              </> : interview.candidateResponse !== "PENDING" ? <Notice>Your response is recorded as {interview.candidateResponse.toLowerCase()}.</Notice> : <Notice>This invitation can no longer be answered.</Notice>
            ) : (
              interview.canEdit && <ActionLink to={`/${role}/interviews/${id}/edit`}>
                Edit interview
              </ActionLink>
            )}
            <ActionLink secondary to={`/${role}/applications/${interview.applicationId}`}>
              View application
            </ActionLink>
          </div>
        </Card>
        {confirm && (
          <Modal
            title={confirm === "Accepted" ? "Accept this invitation?" : "Decline this invitation?"}
            confirm={confirm === "Accepted" ? "Accept invitation" : "Decline invitation"}
            confirmVariant={confirm === "Accepted" ? "primary" : "danger"}
            onClose={() => setConfirm("")}
            onConfirm={() => {
              setActionError("");
              respond.mutate({ current: interview, response: confirm.toUpperCase() as "ACCEPTED" | "DECLINED" });
            }}
          >
            {confirm === "Accepted"
              ? "Confirm that you plan to attend this interview."
              : "The recruiter will see that you cannot attend this interview. Declining does not withdraw your application."}
          </Modal>
        )}
      </>
    );
  }
  const results = listQuery.data?.items ?? [];
  return (
    <>
      <PageHeader
        title={candidate ? "Interview invitations" : "Interviews"}
        subtitle="Good conversations are the start of great things."
      />
      <div className="filter-bar">
        <label>
          Response
          <select value={responseFilter} onChange={(e) => updateFilter("response", e.target.value, "All responses")}>
            {["All responses", "Pending", "Accepted", "Declined"].map((v) => (
              <option key={v}>{v}</option>
            ))}
          </select>
        </label>
        <label>
          Date
          <select value={dateFilter} onChange={(e) => updateFilter("date", e.target.value, "Upcoming")}>
            {["Upcoming", "Past", "All dates"].map((v) => <option key={v}>{v}</option>)}
          </select>
        </label>
        {!candidate && <label>
          Job
          <select value={jobFilter} onChange={(e) => updateFilter("job", e.target.value, "All jobs")}>
            <option>All jobs</option>
            {(jobsQuery.data?.items ?? []).map((job) => <option key={job.id} value={job.id}>{job.title}</option>)}
          </select>
        </label>}
      </div>
      {listQuery.isPending ? <Card><p role="status">Loading interviews…</p></Card> : listQuery.isError ? <Notice danger>Interviews could not be loaded. <Button variant="secondary" onClick={() => void listQuery.refetch()}>Retry</Button></Notice> : <div className="stack">
        {results.map((i) => (
          <Card key={i.id}>
            <div className="record-row">
              <div className="calendar-tile">
                <span>
                  {new Date(i.scheduledAt).toLocaleDateString("en-GB", {
                    month: "short",
                    timeZone: i.timeZone,
                  })}
                </span>
                <strong>{localInterviewParts(i).date.slice(-2)}</strong>
              </div>
              <div className="grow">
                <h3>
                  <Link to={`/${role}/interviews/${i.id}`}>{i.job.title}</Link>
                </h3>
                <p>
                  {localInterviewParts(i).time} · {i.timeZone} · {interviewLabel(i.mode)}
                </p>
                <span className="muted">{candidate ? i.company.name : i.candidate.displayName} · 45 minutes</span>
              </div>
              <Badge>{interviewLabel(i.candidateResponse)}</Badge>
              <ActionLink secondary to={`/${role}/interviews/${i.id}`}>
                View details
                <ArrowRight size={16} />
              </ActionLink>
            </div>
          </Card>
        ))}
      </div>}
      {!listQuery.isPending && !listQuery.isError && !results.length && (
        <Empty
          title="No interviews here yet"
          description="Invitations will appear here when a conversation is scheduled."
        />
      )}
      {listQuery.data && <Pagination page={page} total={listQuery.data.totalElements} size={3} onChange={(nextPage) => {
        const next = new URLSearchParams(params);
        if (nextPage === 1) next.delete("page"); else next.set("page", String(nextPage));
        setParams(next);
      }} />}
    </>
  );
}
