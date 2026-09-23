import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  ArrowRight,
  Check,
  FileText,
  UploadCloud,
  Sparkles,
  BriefcaseBusiness,
  CalendarDays,
  Bookmark,
} from "lucide-react";
import { useDemo } from "./store";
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
  Skills,
} from "./ui";
import { JobCard } from "./jobs";
import { CandidateProfileScreen } from "./candidate-profile";

export function CandidateDashboard() {
  const { jobs, profile, favorites, applications } = useDemo();
  return (
    <>
      <PageHeader
        title={`A new chapter starts here, ${profile.name.split(" ")[0]}.`}
        subtitle="Your experience has potential. Let’s find where it belongs."
        action={
          <ActionLink secondary to="/candidate/profile">
            View my profile
            <ArrowRight size={16} />
          </ActionLink>
        }
      />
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
            Your CV is ready. Explore opportunities matched to your skills,
            <br className="desktop-only" /> experience, and what you want to do
            next.
          </p>
          <ActionLink to="/candidate/recommended">
            Explore my matches
            <ArrowRight size={16} />
          </ActionLink>
        </div>
        <div className="match-art" aria-hidden="true">
          <div className="orbit orbit-one" />
          <div className="orbit orbit-two" />
          <div className="art-score">
            <Sparkles size={24} />
            <strong>
              95<span>%</span>
            </strong>
            <span>Your next possibility</span>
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
            Great fit for you
          </div>
        </div>
      </section>
      <div className="stats-grid">
        {[
          {
            label: "Recommended jobs",
            value: "3",
            icon: Sparkles,
            to: "/candidate/recommended",
            hint: "Matched to your experience",
          },
          {
            label: "Active applications",
            value: String(
              applications.filter((a) => a.status !== "Withdrawn").length,
            ),
            icon: BriefcaseBusiness,
            to: "/candidate/applications",
            hint: "Your next step is taking shape",
          },
          {
            label: "Upcoming interview",
            value: "1",
            icon: CalendarDays,
            to: "/candidate/interviews",
            hint: "Thursday, 24 September",
          },
          {
            label: "Saved opportunities",
            value: String(favorites.length),
            icon: Bookmark,
            to: "/candidate/favorites",
            hint: "Keep your possibilities close",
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
          <div className="dashboard-jobs">
            {jobs
              .filter((j) => j.status === "Published")
              .slice(0, 2)
              .map((j) => (
                <JobCard job={j} key={j.id} compact />
              ))}
          </div>
          <SectionHeading
            title="Your application journey"
            to="/candidate/applications"
          />
          <Card className="flush">
            {applications.slice(0, 2).map((a) => (
              <Link
                className="activity-row"
                key={a.id}
                to={`/candidate/applications/${a.id}`}
              >
                <div className="company-logo small">
                  {jobs.find((j) => j.id === a.jobId)?.logo}
                </div>
                <div className="grow">
                  <strong>{jobs.find((j) => j.id === a.jobId)?.title}</strong>
                  <span className="muted">
                    {jobs.find((j) => j.id === a.jobId)?.company} · {a.date}
                  </span>
                </div>
                <Badge>{a.status}</Badge>
                <ArrowRight size={16} />
              </Link>
            ))}
          </Card>
        </div>
        <aside className="stack">
          <Card>
            <div className="section-heading">
              <h3>Your profile, at a glance</h3>
              <span className="avatar">AB</span>
            </div>
            <div className="progress-label">
              <strong>Looking good</strong>
              <span>80% complete</span>
            </div>
            <progress value={80} max={100} aria-label="Profile 80% complete" />
            <p className="muted">A little more detail can open more doors.</p>
            <div className="check-row">
              <Check size={16} />
              Personal details
            </div>
            <div className="check-row">
              <Check size={16} />
              CV uploaded and analyzed
            </div>
            <div className="check-row muted">
              <span className="empty-dot" />
              Review your job preferences
            </div>
            <Link className="text-link" to="/candidate/profile/edit">
              Complete my profile
              <ArrowRight size={16} />
            </Link>
          </Card>
          <Card className="interview-card">
            <span className="eyebrow">ON THE HORIZON</span>
            <h3>Let’s meet your next team.</h3>
            <p>
              Technical interview
              <br />
              <strong>Atlas Technologies</strong>
            </p>
            <div className="date-block">
              <CalendarDays size={20} />
              <div>
                <strong>Thu, 24 September</strong>
                <span>10:00–10:45 · Casablanca time</span>
              </div>
            </div>
            <ActionLink secondary to="/candidate/interviews/1">
              View invitation
              <ArrowRight size={16} />
            </ActionLink>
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
  const { cvs, setCvs, notify } = useDemo();
  const [deleting, setDeleting] = useState("");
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
        Your primary CV is used for sample recommendations. Choose a different
        version when applying.
      </Notice>
      <div className="stack">
        {cvs.map((cv) => (
          <Card key={cv.id}>
            <div className="record-row">
              <span className="file-icon">
                <FileText size={24} />
              </span>
              <div className="grow">
                <h3>
                  <Link to={`/candidate/cvs/${cv.id}`}>{cv.name}</Link>
                </h3>
                <p className="muted">{cv.size} · Added 20 Sep 2026</p>
                <Badge>{cv.status}</Badge>{" "}
                {cv.primary && <Badge>Primary</Badge>}
              </div>
              <div className="actions">
                <ActionLink secondary to={`/candidate/cvs/${cv.id}`}>
                  View analysis
                </ActionLink>
                {!cv.primary && (
                  <Button
                    variant="ghost"
                    onClick={() => {
                      setCvs(
                        cvs.map((c) => ({ ...c, primary: c.id === cv.id })),
                      );
                      notify("Primary CV updated.");
                    }}
                  >
                    Set primary
                  </Button>
                )}
                <Button
                  variant="danger"
                  disabled={cv.id === "1"}
                  title={
                    cv.id === "1"
                      ? "Retained for existing sample applications"
                      : "Delete CV"
                  }
                  onClick={() => setDeleting(cv.id)}
                >
                  Delete
                </Button>
              </div>
            </div>
            {cv.id === "1" && (
              <p className="caption muted">
                Retained for your existing sample applications.
              </p>
            )}
          </Card>
        ))}
        {!cvs.length && (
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
            setCvs(cvs.filter((c) => c.id !== deleting));
            notify("Sample CV removed.");
          }}
        >
          This removes the CV from this demo session. You can add another
          version later.
        </Modal>
      )}
    </>
  );
}
export function CvUpload() {
  const { setCvs, notify } = useDemo();
  const navigate = useNavigate();
  const [file, setFile] = useState<File>();
  const [error, setError] = useState("");
  function choose(next?: File) {
    if (!next) return;
    if (
      !/\.(pdf|docx)$/i.test(next.name) ||
      next.size > 10 * 1024 * 1024 ||
      !next.size
    ) {
      setError("Choose a non-empty PDF or DOCX file up to 10 MB.");
      setFile(undefined);
    } else {
      setError("");
      setFile(next);
    }
  }
  return (
    <>
      <PageHeader
        title="Let your experience speak"
        subtitle="Add your CV and preview the AI-assisted analysis journey."
      />
      <Card className="form-card">
        <Notice>
          Visual demo: your file stays on your device. Analysis uses a sample
          profile.
        </Notice>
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
          <p>PDF or DOCX · Up to 10 MB</p>
          <label className="button secondary">
            Choose file
            <input
              className="file-input"
              type="file"
              accept=".pdf,.docx"
              aria-label="Choose CV file"
              onChange={(e) => choose(e.target.files?.[0])}
            />
          </label>
        </div>
        {error && <Notice danger>{error}</Notice>}
        <div className="form-actions">
          <ActionLink secondary to="/candidate/cvs">
            Cancel
          </ActionLink>
          <Button
            disabled={!file}
            onClick={() => {
              const id = String(Date.now());
              setCvs((cvs) => [
                ...cvs,
                {
                  id,
                  name: file!.name,
                  size: `${Math.ceil(file!.size / 1024)} KB`,
                  primary: false,
                  status: "Pending",
                },
              ]);
              notify(
                "Sample upload complete. Preview the analysis states below.",
              );
              navigate(`/candidate/cvs/${id}`);
            }}
          >
            Continue to analysis
            <ArrowRight size={16} />
          </Button>
        </div>
      </Card>
    </>
  );
}
export function CvDetail() {
  const { id } = useParams();
  const { cvs, setCvs, notify } = useDemo();
  const cv = cvs.find((c) => c.id === id);
  const [preview, setPreview] = useState(false);
  if (!cv)
    return (
      <Empty
        title="CV unavailable"
        action={<ActionLink to="/candidate/cvs">Back to CVs</ActionLink>}
      />
    );
  return (
    <>
      <PageHeader
        title={cv.name}
        subtitle={`${cv.size} · Uploaded 20 September 2026`}
        action={
          <ActionLink secondary to="/candidate/cvs">
            All CVs
          </ActionLink>
        }
      />
      <div className="detail-grid">
        <Card>
          <div className="section-heading">
            <h2>CV analysis</h2>
            <Badge>{cv.status}</Badge>
          </div>
          <label className="state-select">
            Preview analysis state
            <select
              value={cv.status}
              onChange={(e) =>
                setCvs(
                  cvs.map((c) =>
                    c.id === id ? { ...c, status: e.target.value } : c,
                  ),
                )
              }
            >
              {["Pending", "Processing", "Completed", "Failed"].map((s) => (
                <option key={s}>{s}</option>
              ))}
            </select>
          </label>
          {cv.status === "Completed" ? (
            <>
              <h3>Your experience, brought together.</h3>
              <p>
                Backend developer with two years of Java and Spring Boot
                experience. Your sample profile includes five skills, education,
                and three languages.
              </p>
              <Skills
                items={["Java", "Spring Boot", "REST API", "MySQL", "Git"]}
              />
              <div className="actions spaced">
                <ActionLink to={`/candidate/cvs/${id}/analysis`}>
                  Review extracted details
                  <ArrowRight size={16} />
                </ActionLink>
              </div>
            </>
          ) : cv.status === "Failed" ? (
            <>
              <Notice danger>
                We couldn’t complete this sample analysis. Your CV is still
                available.
              </Notice>
              <Button
                onClick={() =>
                  setCvs(
                    cvs.map((c) =>
                      c.id === id ? { ...c, status: "Processing" } : c,
                    ),
                  )
                }
              >
                Retry analysis
              </Button>
            </>
          ) : (
            <>
              <p>
                {cv.status === "Pending"
                  ? "Your CV is waiting for analysis."
                  : "Reviewing experience, education, and skills…"}
              </p>
              <progress
                value={cv.status === "Pending" ? 10 : 65}
                max={100}
                aria-label="Sample analysis progress"
              />
              <p className="muted">
                You can keep exploring jobs. Use the preview selector to see
                another state.
              </p>
            </>
          )}
        </Card>
        <Card>
          <FileText size={32} />
          <h3>Your original document</h3>
          <p>
            Preview a sample document layout. Uploaded content is never read or
            stored.
          </p>
          <div className="stack">
            <Button variant="secondary" onClick={() => setPreview(!preview)}>
              {preview ? "Hide sample CV" : "View sample CV"}
            </Button>
            <Button
              variant="secondary"
              onClick={() => {
                setCvs(cvs.map((c) => ({ ...c, primary: c.id === id })));
                notify("Primary CV updated.");
              }}
            >
              {cv.primary ? "Primary CV" : "Set as primary"}
            </Button>
            <Button
              variant="ghost"
              onClick={() =>
                setCvs(
                  cvs.map((c) =>
                    c.id === id ? { ...c, status: "Pending" } : c,
                  ),
                )
              }
            >
              Reanalyze sample
            </Button>
          </div>
        </Card>
      </div>
      {preview && (
        <Card className="sample-cv">
          <span className="eyebrow">SAMPLE DOCUMENT</span>
          <h2>Amine Bennani</h2>
          <p>Backend Developer · Casablanca, Morocco</p>
          <hr />
          <h3>Experience</h3>
          <p>
            Java and Spring Boot developer with two years of experience building
            REST APIs.
          </p>
          <h3>Education</h3>
          <p>BSc Software Engineering · Université Hassan II</p>
          <Skills items={["Java", "Spring Boot", "REST API", "MySQL", "Git"]} />
        </Card>
      )}
    </>
  );
}
