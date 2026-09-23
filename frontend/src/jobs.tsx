import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  ArrowLeft,
  ArrowRight,
  Bookmark,
  BriefcaseBusiness,
  MapPin,
  Sparkles,
  Clock,
} from "lucide-react";
import { useDemo } from "./store";
import { type Job, type Role } from "./data";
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
  Skills,
  type Field,
} from "./ui";

export function JobCard({
  job,
  compact = false,
}: {
  job: Job;
  compact?: boolean;
}) {
  const { favorites, toggleFavorite } = useDemo();
  return (
    <Card className="job-card">
      <div className="job-top">
        <div className={`company-logo logo-${job.id}`}>{job.logo}</div>
        <div className="job-identity">
          <span className="muted">{job.company}</span>
          <h3>
            <Link to={`/candidate/jobs/${job.id}`}>{job.title}</Link>
          </h3>
        </div>
        <button
          className={`icon-button ${favorites.includes(job.id) ? "saved" : ""}`}
          onClick={() => toggleFavorite(job.id)}
          aria-label={`${favorites.includes(job.id) ? "Unsave" : "Save"} ${job.title}`}
          aria-pressed={favorites.includes(job.id)}
          title="Save job"
        >
          <Bookmark
            size={19}
            fill={favorites.includes(job.id) ? "currentColor" : "none"}
          />
        </button>
      </div>
      <div className="job-meta">
        <span>
          <MapPin size={14} />
          {job.city} · {job.mode}
        </span>
        <span>
          <BriefcaseBusiness size={14} />
          {job.contract}
        </span>
      </div>
      {!compact && <p>{job.description}</p>}
      <Skills items={job.skills.slice(0, 3)} />
      <div className="job-bottom">
        <Score value={job.score} />
        <Link className="text-link" to={`/candidate/jobs/${job.id}`}>
          View match <ArrowRight size={16} />
        </Link>
      </div>
      <div className="caption muted">Based on your CV · Updated today</div>
    </Card>
  );
}
export function MatchBreakdown({ job }: { job: Job }) {
  return (
    <Card>
      <div className="section-heading">
        <h2>
          <Sparkles size={20} /> Why this matches
        </h2>
        <Score value={job.score} />
      </div>
      <p>
        {job.score >= 80
          ? "Your experience and core skills align well with this role."
          : "You have some relevant experience. Review the requirements below before applying."}{" "}
        This is an illustrative match based on the sample CV.
      </p>
      <div className="breakdown">
        {[
          "Skills · 45% weight",
          "Experience · 20% weight",
          "Education · 10% weight",
          "Location & work mode · 10% weight",
          "Language · 5% weight",
          "Semantic similarity · 10% weight",
        ].map((name, i) => (
          <div key={name}>
            <div>
              <span>{name}</span>
              <strong>{job.components[i]}%</strong>
            </div>
            <progress value={job.components[i]} max={100} aria-label={name} />
          </div>
        ))}
      </div>
      <h4>Matched skills</h4>
      <Skills items={job.skills} />
      <h4>Missing required skills</h4>
      {job.missing.length ? (
        <Skills items={job.missing} missing />
      ) : (
        <p className="success-text">
          All required skills are represented in the sample profile.
        </p>
      )}
      <p className="caption muted">
        AI-assisted explanation · Sample scores, updated 20 Sep 2026
      </p>
    </Card>
  );
}
export function JobList({
  mode = "search",
}: {
  mode?: "search" | "recommended" | "favorites";
}) {
  const { jobs, favorites } = useDemo();
  const [query, setQuery] = useState("");
  const [work, setWork] = useState("All work modes");
  const [sort, setSort] = useState("Best match");
  const [page, setPage] = useState(1);
  const results = jobs
    .filter(
      (j) =>
        j.status === "Published" &&
        (mode !== "favorites" || favorites.includes(j.id)) &&
        `${j.title} ${j.company} ${j.city} ${j.skills.join(" ")}`
          .toLowerCase()
          .includes(query.toLowerCase()) &&
        (work === "All work modes" || j.mode === work),
    )
    .sort((a, b) =>
      sort === "Best match"
        ? b.score - a.score
        : a.title.localeCompare(b.title),
    );
  return (
    <>
      <PageHeader
        title={
          mode === "recommended"
            ? "Recommended for you"
            : mode === "favorites"
              ? "Saved jobs"
              : "Find your next opportunity"
        }
        subtitle={
          mode === "recommended"
            ? "Opportunities that connect your experience with what comes next."
            : mode === "favorites"
              ? "Your shortlist of possibilities. Come back when you’re ready."
              : "Explore roles, meet great teams, and find a place to grow."
        }
      />
      {mode === "recommended" && (
        <Notice>
          Recommendations use your primary CV, Amine_Bennani_CV.pdf.{" "}
          <Link to="/candidate/cvs/1">Review your CV</Link>
        </Notice>
      )}
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={(v) => {
            setQuery(v);
            setPage(1);
          }}
          placeholder="Search job title, company, or skill"
        />
        <label>
          Work mode
          <select
            value={work}
            onChange={(e) => {
              setWork(e.target.value);
              setPage(1);
            }}
          >
            {["All work modes", "Remote", "Hybrid", "Onsite"].map((v) => (
              <option key={v}>{v}</option>
            ))}
          </select>
        </label>
        <label>
          Sort by
          <select
            value={sort}
            onChange={(e) => {
              setSort(e.target.value);
              setPage(1);
            }}
          >
            <option>Best match</option>
            <option>Job title</option>
          </select>
        </label>
        <Button
          variant="ghost"
          onClick={() => {
            setQuery("");
            setWork("All work modes");
            setPage(1);
          }}
        >
          Clear filters
        </Button>
      </div>
      <div className="section-heading">
        <h2>{results.length} opportunities</h2>
        <span className="caption">All scores are illustrative</span>
      </div>
      <div className="job-grid">
        {results.slice((page - 1) * 3, page * 3).map((j) => (
          <JobCard key={j.id} job={j} />
        ))}
      </div>
      {!results.length && (
        <Empty
          title={mode === "favorites" ? "No saved jobs yet" : undefined}
          action={<ActionLink to="/candidate/jobs">Explore jobs</ActionLink>}
        />
      )}
      <Pagination page={page} total={results.length} onChange={setPage} />
    </>
  );
}
export function JobDetail({ role }: { role: Role }) {
  const { id } = useParams();
  const { jobs, setJobs, favorites, toggleFavorite, notify } = useDemo();
  const [confirm, setConfirm] = useState("");
  const job = jobs.find((j) => j.id === id);
  const candidate = role === "candidate";
  if (!job)
    return (
      <Empty
        title="Job unavailable"
        action={<ActionLink to={`/${role}/jobs`}>Back to jobs</ActionLink>}
      />
    );
  return (
    <>
      <Link className="back-link" to={`/${role}/jobs`}>
        <ArrowLeft size={16} />
        Back to jobs
      </Link>
      <PageHeader
        title={job.title}
        subtitle={`${job.company} · ${job.city}, Morocco`}
        action={
          candidate ? (
            <>
              <Button
                variant="secondary"
                onClick={() => toggleFavorite(job.id)}
              >
                <Bookmark size={16} />
                {favorites.includes(job.id) ? "Saved" : "Save job"}
              </Button>
              <ActionLink to={`/candidate/jobs/${job.id}/apply`}>
                Apply for this role
                <ArrowRight size={16} />
              </ActionLink>
            </>
          ) : (
            <ActionLink to={`/${role}/jobs/${job.id}/edit`} secondary>
              Edit job
            </ActionLink>
          )
        }
      />
      <div className="detail-grid">
        <div className="stack">
          <Card>
            <div className="job-meta">
              <Badge>{job.status}</Badge>
              <span>
                <MapPin size={16} />
                {job.mode}
              </span>
              <span>
                <BriefcaseBusiness size={16} />
                {job.contract}
              </span>
            </div>
            <h2>Build something that matters.</h2>
            <p>{job.description}</p>
            <h3>What you’ll do</h3>
            <ul className="prose-list">
              <li>Build and maintain reliable, well-documented services.</li>
              <li>
                Work closely with product and design to solve real user
                problems.
              </li>
              <li>
                Share ideas, review code, and keep learning with your team.
              </li>
            </ul>
            <h3>What you’ll bring</h3>
            <p>
              Two years of relevant experience, a degree in software engineering
              or equivalent experience, and intermediate English.
            </p>
            <Skills items={[...job.skills, ...job.missing]} />
            <h3>What you can expect</h3>
            <p>
              {job.salary}. Flexible hours, a supportive team, and space to
              develop your craft.
            </p>
            <p className="caption">
              <Clock size={14} /> Applications close 30 October 2026
            </p>
          </Card>
          {candidate && <MatchBreakdown job={job} />}
        </div>
        <aside className="stack">
          <Card>
            <div className="company-logo">{job.logo}</div>
            <h3>{job.company}</h3>
            <p>
              Thoughtful people. Meaningful work. A team building better digital
              experiences.
            </p>
            <Badge>Verified company</Badge>
          </Card>
          {!candidate && (
            <Card>
              <h3>Manage this opportunity</h3>
              <div className="stack">
                <ActionLink to={`/${role}/jobs/${job.id}/matches`}>
                  View candidate matches
                </ActionLink>
                <ActionLink
                  secondary
                  to={`/${role}/applications?job=${job.id}`}
                >
                  View applications
                </ActionLink>
                {["Published", "Closed", "Archived"].map((status) => (
                  <Button
                    key={status}
                    variant="secondary"
                    disabled={job.status === status}
                    onClick={() => setConfirm(status)}
                  >
                    {status === "Published"
                      ? "Publish job"
                      : status === "Closed"
                        ? "Close job"
                        : "Archive job"}
                  </Button>
                ))}
              </div>
            </Card>
          )}
        </aside>
      </div>
      {confirm && (
        <Modal
          title={`${confirm === "Published" ? "Publish" : confirm === "Closed" ? "Close" : "Archive"} this job?`}
          confirm="Confirm status"
          onClose={() => setConfirm("")}
          onConfirm={() => {
            setJobs(
              jobs.map((j) => (j.id === id ? { ...j, status: confirm } : j)),
            );
            notify("Job status updated in this demo.");
          }}
        >
          This changes the sample job’s visibility for this session.
        </Modal>
      )}
    </>
  );
}
export function JobEditor({ role }: { role: Role }) {
  const { id } = useParams();
  const { jobs, setJobs, notify } = useDemo();
  const navigate = useNavigate();
  const job = jobs.find((j) => j.id === id);
  const fields: Field[] = [
    { name: "title", label: "Job title", required: true, value: job?.title },
    { name: "city", label: "City", required: true, value: job?.city },
    {
      name: "description",
      label: "Job description",
      type: "textarea",
      required: true,
      value: job?.description,
    },
    {
      name: "skills",
      label: "Required skills",
      required: true,
      value: job?.skills.join(", "),
      help: "Separate skills with commas.",
    },
    { name: "optional", label: "Preferred skills", value: "Docker" },
    {
      name: "experience",
      label: "Minimum experience (years)",
      type: "number",
      value: "2",
      required: true,
    },
    {
      name: "education",
      label: "Education",
      value: "Software engineering degree",
    },
    {
      name: "mode",
      label: "Work mode",
      options: ["Remote", "Hybrid", "Onsite"],
      required: true,
      value: job?.mode ?? "Hybrid",
    },
    {
      name: "contract",
      label: "Contract type",
      options: ["Full time", "Part time", "Internship", "Contract"],
      required: true,
      value: job?.contract ?? "Full time",
    },
    {
      name: "languages",
      label: "Required languages",
      value: "English — Intermediate",
    },
    {
      name: "deadline",
      label: "Application deadline",
      type: "date",
      required: true,
      value: "2026-10-30",
    },
    { name: "salary", label: "Salary range (optional)", value: job?.salary },
  ];
  return (
    <>
      <PageHeader
        title={id ? "Edit job" : "Create a new opportunity"}
        subtitle="Help the right people see themselves on your team."
      />
      <Card className="form-card">
        <EditorForm
          fields={fields}
          submit={id ? "Save changes" : "Save draft"}
          cancelTo={`/${role}/jobs`}
          onSave={(v) => {
            const next = {
              ...(job ?? jobs[0]),
              ...v,
              id: id ?? String(Date.now()),
              company: "Atlas Technologies",
              logo: "AT",
              skills: v.skills.split(",").map((s) => s.trim()),
              missing: [],
              status: job?.status ?? "Draft",
            };
            setJobs(
              id ? jobs.map((j) => (j.id === id ? next : j)) : [...jobs, next],
            );
            notify("Sample job saved.");
            navigate(`/${role}/jobs/${next.id}`);
          }}
        />
      </Card>
    </>
  );
}
