import { useState } from "react";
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
  Check,
  FileText,
} from "lucide-react";
import { useDemo } from "./store";
import { type Role } from "./data";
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
  SearchInput,
  type Field,
} from "./ui";

export function Apply() {
  const { id } = useParams();
  const { jobs, cvs, applications, setApplications, setHistory, notify } =
    useDemo();
  const navigate = useNavigate();
  const job = jobs.find((j) => j.id === id);
  if (!job) return <Empty title="Job unavailable" />;
  return (
    <>
      <PageHeader title={`Apply to ${job.company}`} subtitle={job.title} />
      <Card className="form-card">
        <Notice>Demo application only. Nothing is sent to the company.</Notice>
        {cvs.length ? (
          <EditorForm
            fields={[
              {
                name: "cv",
                label: "Choose your CV",
                required: true,
                options: cvs.map((c) => c.name),
                value: cvs.find((c) => c.primary)?.name ?? cvs[0].name,
              },
              {
                name: "letter",
                label: "Cover letter (optional)",
                type: "textarea",
                help: "Tell the team why this opportunity interests you.",
              },
            ]}
            submit="Submit demo application"
            cancelTo={`/candidate/jobs/${id}`}
            onSave={(v) => {
              const appId = String(Date.now());
              setApplications([
                ...applications,
                {
                  id: appId,
                  jobId: id!,
                  name: "Amine Bennani",
                  status: "Submitted",
                  date: "20 Sep 2026",
                  cv: v.cv,
                },
              ]);
              setHistory((h) => ({
                ...h,
                [appId]: ["Submitted · 20 Sep 2026"],
              }));
              notify("Demo application submitted.");
              navigate(`/candidate/applications/${appId}`);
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
  const { applications, jobs } = useDemo();
  const [params] = useSearchParams();
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("All statuses");
  const candidate = role === "candidate";
  const results = applications.filter(
    (a) =>
      (candidate ||
        jobs.find((j) => j.id === a.jobId)?.company === "Atlas Technologies") &&
      (!params.get("job") || a.jobId === params.get("job")) &&
      `${a.name} ${jobs.find((j) => j.id === a.jobId)?.title}`
        .toLowerCase()
        .includes(query.toLowerCase()) &&
      (status === "All statuses" || a.status === status),
  );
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
          onChange={setQuery}
          placeholder={
            candidate ? "Search applications" : "Search candidate or job"
          }
        />
        <label>
          Status
          <select value={status} onChange={(e) => setStatus(e.target.value)}>
            {[
              "All statuses",
              "Submitted",
              "Under review",
              "Shortlisted",
              "Interview",
              "Accepted",
              "Rejected",
              "Withdrawn",
            ].map((s) => (
              <option key={s}>{s}</option>
            ))}
          </select>
        </label>
        {params.get("job") && (
          <ActionLink secondary to={`/${role}/applications`}>
            Show all jobs
          </ActionLink>
        )}
      </div>
      {!candidate && (
        <div className="pipeline-summary">
          {["Submitted", "Under review", "Shortlisted", "Interview"].map(
            (s) => (
              <Button key={s} variant="secondary" onClick={() => setStatus(s)}>
                {s}
                <Badge>
                  {applications.filter((a) => a.status === s).length}
                </Badge>
              </Button>
            ),
          )}
        </div>
      )}
      <Card className="flush">
        <div
          className="table-scroll"
          tabIndex={0}
          aria-label="Applications table, scroll horizontally if needed"
        >
          <table>
            <caption>
              {candidate ? "Application tracking" : "Company applications"} ·{" "}
              {results.length} records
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
                      <strong>{a.name}</strong>
                      <small>Backend Developer</small>
                    </td>
                  )}
                  <td>
                    <strong>{jobs.find((j) => j.id === a.jobId)?.title}</strong>
                    <small>{jobs.find((j) => j.id === a.jobId)?.company}</small>
                  </td>
                  <td>{a.date}</td>
                  <td>
                    <Badge>{a.status}</Badge>
                  </td>
                  <td>
                    <Link
                      className="text-link"
                      aria-label={`View application for ${jobs.find((j) => j.id === a.jobId)?.title}`}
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
        {!results.length && <Empty />}
      </Card>
    </>
  );
}
export function ApplicationDetail({ role }: { role: Role }) {
  const { id } = useParams();
  const {
    applications,
    setApplications,
    jobs,
    notes,
    setNotes,
    history,
    setHistory,
    notify,
  } = useDemo();
  const [confirm, setConfirm] = useState("");
  const app = applications.find((a) => a.id === id);
  const [note, setNote] = useState(notes[id!] ?? "");
  const [newStatus, setNewStatus] = useState(app?.status ?? "Submitted");
  const candidate = role === "candidate";
  const job = jobs.find((j) => j.id === app?.jobId);
  if (!app || !job || (!candidate && job.company !== "Atlas Technologies"))
    return (
      <Empty
        title="Application unavailable"
        action={
          <ActionLink to={`/${role}/applications`}>
            Back to applications
          </ActionLink>
        }
      />
    );
  const update = (status: string) => {
    setApplications(
      applications.map((a) => (a.id === id ? { ...a, status } : a)),
    );
    setHistory((h) => ({
      ...h,
      [id!]: [...(h[id!] ?? []), `${status} · Just now`],
    }));
    notify("Sample application status updated.");
  };
  return (
    <>
      <PageHeader
        title={candidate ? job.title : app.name}
        subtitle={
          candidate
            ? `${job.company} · Applied ${app.date}`
            : `${job.title} · Applied ${app.date}`
        }
        action={<Badge>{app.status}</Badge>}
      />
      <div className="detail-grid">
        <div className="stack">
          <Card>
            <h2>{candidate ? "Your application" : "Candidate overview"}</h2>
            <p>
              {candidate
                ? "You’ve taken the first step. Follow your progress here."
                : "Backend developer with two years of Java and Spring Boot experience, based in Casablanca."}
            </p>
            <div className="actions">
              <ActionLink secondary to={`/${role}/jobs/${job.id}`}>
                View job
              </ActionLink>
              <ActionLink
                secondary
                to={
                  candidate
                    ? "/candidate/cvs/1"
                    : `/${role}/jobs/${job.id}/matches/1`
                }
              >
                <FileText size={16} />
                {candidate ? app.cv : "View candidate & CV"}
              </ActionLink>
            </div>
          </Card>
          <Card>
            <h2>Application timeline</h2>
            <ol className="timeline">
              {(history[id!] ?? ["Submitted · 20 Sep 2026"]).map((step, i) => (
                <li key={`${step}-${i}`}>
                  <span className="timeline-icon">
                    <Check size={14} />
                  </span>
                  <div>
                    <strong>{step.split(" · ")[0]}</strong>
                    <p>{step.split(" · ")[1]}</p>
                  </div>
                </li>
              ))}
            </ol>
          </Card>
          {!candidate && (
            <Card>
              <h2>Private recruiter notes</h2>
              <p className="muted">
                Visible only in the recruiter and company administrator demo.
              </p>
              <label className="field">
                Internal note
                <textarea
                  rows={4}
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                />
              </label>
              <Button
                onClick={() => {
                  setNotes({ ...notes, [id!]: note });
                  notify("Private note saved in this demo.");
                }}
              >
                Save note
              </Button>
            </Card>
          )}
        </div>
        <aside className="stack">
          <Card>
            <h3>Next steps</h3>
            {candidate ? (
              <>
                <p>
                  Keep an eye on your interview invitations and application
                  updates.
                </p>
                <ActionLink secondary to="/candidate/interviews">
                  View invitations
                </ActionLink>
                {!["Withdrawn", "Rejected", "Accepted"].includes(
                  app.status,
                ) && (
                  <div className="spaced">
                    <Button
                      variant="danger"
                      onClick={() => setConfirm("Withdrawn")}
                    >
                      Withdraw application
                    </Button>
                  </div>
                )}
              </>
            ) : (
              <>
                <label className="field">
                  Preview status
                  <select
                    value={newStatus}
                    onChange={(e) => setNewStatus(e.target.value)}
                  >
                    {[
                      "Submitted",
                      "Under review",
                      "Shortlisted",
                      "Interview",
                      "Accepted",
                      "Rejected",
                    ].map((s) => (
                      <option key={s}>{s}</option>
                    ))}
                  </select>
                </label>
                <Button onClick={() => setConfirm(newStatus)}>
                  Update status
                </Button>
                <div className="spaced">
                  <ActionLink
                    secondary
                    to={`/${role}/applications/${id}/schedule`}
                  >
                    Schedule interview
                  </ActionLink>
                </div>
              </>
            )}
          </Card>
        </aside>
      </div>
      {confirm && (
        <Modal
          title={
            confirm === "Withdrawn"
              ? "Withdraw your application?"
              : "Update application status?"
          }
          confirm={
            confirm === "Withdrawn" ? "Withdraw application" : "Confirm status"
          }
          onClose={() => setConfirm("")}
          onConfirm={() => update(confirm)}
        >
          The sample application will be marked “{confirm}”. This only changes
          the visual prototype.
        </Modal>
      )}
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
  const { interviews, setInterviews, notify } = useDemo();
  const navigate = useNavigate();
  const [filter, setFilter] = useState("All responses");
  const [confirm, setConfirm] = useState("");
  const interview = interviews.find((i) => i.id === id);
  const candidate = role === "candidate";
  if (edit) {
    const fields: Field[] = [
      {
        name: "title",
        label: "Interview title",
        required: true,
        value: interview?.title ?? "Backend Java Developer",
      },
      {
        name: "date",
        label: "Date",
        type: "date",
        required: true,
        value: interview?.date ?? "2026-09-24",
      },
      {
        name: "time",
        label: "Time",
        type: "time",
        required: true,
        value: interview?.time ?? "10:00",
      },
      {
        name: "zone",
        label: "Time zone",
        options: ["Africa/Casablanca", "Europe/Paris", "UTC"],
        required: true,
        value: interview?.zone ?? "Africa/Casablanca",
      },
      {
        name: "mode",
        label: "Interview mode",
        options: ["Video", "Onsite", "Phone"],
        required: true,
        value: interview?.mode ?? "Video",
      },
      {
        name: "location",
        label: "Meeting link, address, or phone",
        required: true,
        value: interview?.location ?? "Demo meeting room",
      },
      {
        name: "instructions",
        label: "Instructions (optional)",
        type: "textarea",
        value: interview?.instructions,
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
            submit={detail ? "Save interview" : "Schedule demo interview"}
            cancelTo={`/${role}/interviews`}
            onSave={(v) => {
              const next = {
                id: detail ? id! : String(Date.now()),
                title: v.title,
                date: v.date,
                time: v.time,
                zone: v.zone,
                mode: v.mode,
                location: v.location,
                instructions: v.instructions,
                response: interview?.response ?? "Pending",
              };
              setInterviews(
                detail
                  ? interviews.map((i) => (i.id === id ? next : i))
                  : [...interviews, next],
              );
              notify("Sample interview saved. No invitation was sent.");
              navigate(`/${role}/interviews/${next.id}`);
            }}
          />
        </Card>
      </>
    );
  }
  if (detail) {
    if (!interview) return <Empty title="Interview unavailable" />;
    return (
      <>
        <PageHeader
          title="A conversation about what’s next"
          subtitle={`${interview.title} · Atlas Technologies`}
          action={<Badge>{interview.response}</Badge>}
        />
        <Card className="form-card">
          <div className="interview-hero">
            <CalendarDays size={32} />
            <h2>
              {new Date(`${interview.date}T12:00:00`).toLocaleDateString(
                "en-GB",
                { weekday: "long", day: "numeric", month: "long" },
              )}
            </h2>
            <p>
              <Clock size={16} />
              {interview.time} · 45 minutes · {interview.zone}
            </p>
            <p>
              <Video size={16} />
              {interview.mode} · {interview.location}
            </p>
          </div>
          <h3>Meet your interviewers</h3>
          <p>
            Sara El Mansouri · Talent partner
            <br />
            Omar Benali · Engineering lead
          </p>
          <h3>Before we meet</h3>
          <p>{interview.instructions}</p>
          <div className="actions">
            {candidate ? (
              <>
                <Button
                  onClick={() => {
                    setInterviews(
                      interviews.map((i) =>
                        i.id === id ? { ...i, response: "Accepted" } : i,
                      ),
                    );
                    notify("Demo invitation accepted.");
                  }}
                  disabled={interview.response === "Accepted"}
                >
                  Accept invitation
                </Button>
                <Button variant="danger" onClick={() => setConfirm("Declined")}>
                  Decline
                </Button>
              </>
            ) : (
              <ActionLink to={`/${role}/interviews/${id}/edit`}>
                Edit interview
              </ActionLink>
            )}
            <ActionLink secondary to={`/${role}/applications/1`}>
              View application
            </ActionLink>
          </div>
        </Card>
        {confirm && (
          <Modal
            title="Decline this invitation?"
            confirm="Decline invitation"
            onClose={() => setConfirm("")}
            onConfirm={() => {
              setInterviews(
                interviews.map((i) =>
                  i.id === id ? { ...i, response: "Declined" } : i,
                ),
              );
              notify("Demo invitation declined.");
            }}
          >
            Your response will be marked declined in this session.
          </Modal>
        )}
      </>
    );
  }
  const results = interviews.filter(
    (i) => filter === "All responses" || i.response === filter,
  );
  return (
    <>
      <PageHeader
        title={candidate ? "Interview invitations" : "Interviews"}
        subtitle="Good conversations are the start of great things."
      />
      <div className="filter-bar">
        <label>
          Response
          <select value={filter} onChange={(e) => setFilter(e.target.value)}>
            {["All responses", "Pending", "Accepted", "Declined"].map((v) => (
              <option key={v}>{v}</option>
            ))}
          </select>
        </label>
      </div>
      <div className="stack">
        {results.map((i) => (
          <Card key={i.id}>
            <div className="record-row">
              <div className="calendar-tile">
                <span>
                  {new Date(`${i.date}T12:00:00`).toLocaleDateString("en-GB", {
                    month: "short",
                  })}
                </span>
                <strong>{i.date.slice(-2)}</strong>
              </div>
              <div className="grow">
                <h3>
                  <Link to={`/${role}/interviews/${i.id}`}>{i.title}</Link>
                </h3>
                <p>
                  {i.time} · {i.zone} · {i.mode}
                </p>
                <span className="muted">Atlas Technologies · 45 minutes</span>
              </div>
              <Badge>{i.response}</Badge>
              <ActionLink secondary to={`/${role}/interviews/${i.id}`}>
                View details
                <ArrowRight size={16} />
              </ActionLink>
            </div>
          </Card>
        ))}
      </div>
      {!results.length && (
        <Empty
          title="No interviews here yet"
          description="Invitations will appear here when a conversation is scheduled."
        />
      )}
    </>
  );
}
