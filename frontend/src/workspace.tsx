import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  ArrowRight,
  Plus,
  Users,
  BriefcaseBusiness,
  CalendarDays,
  Building2,
  FileText,
} from "lucide-react";
import { candidates, type Role } from "./data";
import { useDemo } from "./store";
import { MatchBreakdown } from "./jobs";
import {
  ActionLink,
  Badge,
  Button,
  Card,
  EditorForm,
  Empty,
  Modal,
  PageHeader,
  Pagination,
  Score,
  SearchInput,
  SectionHeading,
  Skills,
} from "./ui";

export function WorkspaceDashboard({ role }: { role: Role }) {
  const { jobs, applications, interviews } = useDemo();
  const admin = role === "admin";
  const metrics = admin
    ? [
        { name: "Platform users", value: "248", path: "users", icon: Users },
        { name: "Companies", value: "32", path: "companies", icon: Building2 },
        {
          name: "Active jobs",
          value: "86",
          path: "jobs",
          icon: BriefcaseBusiness,
        },
        { name: "Applications", value: "412", path: "users", icon: FileText },
      ]
    : [
        {
          name: "Open opportunities",
          value: String(
            jobs.filter(
              (j) =>
                j.company === "Atlas Technologies" && j.status === "Published",
            ).length,
          ),
          path: "jobs",
          icon: BriefcaseBusiness,
        },
        {
          name: "Applications",
          value: String(applications.length),
          path: "applications",
          icon: Users,
        },
        {
          name: "Upcoming interviews",
          value: String(interviews.length),
          path: "interviews",
          icon: CalendarDays,
        },
        {
          name: "Team members",
          value: "2",
          path: role === "company-admin" ? "members" : "company",
          icon: Building2,
        },
      ];
  return (
    <>
      <PageHeader
        title={
          admin
            ? "A clear view of your platform."
            : "Good people build great things, Sara."
        }
        subtitle={
          admin
            ? "Review activity, support your community, and keep opportunities trustworthy."
            : "Here’s what’s happening at Atlas Technologies today."
        }
        action={
          !admin && (
            <ActionLink to={`/${role}/jobs/new`}>
              <Plus size={18} />
              Create job
            </ActionLink>
          )
        }
      />
      <div className="stats-grid">
        {metrics.map((m) => (
          <Link className="card stat" to={`/${role}/${m.path}`} key={m.name}>
            <div>
              <span>{m.name}</span>
              <m.icon size={20} />
            </div>
            <strong>{m.value}</strong>
            <small>
              {admin
                ? "Illustrative platform snapshot"
                : "In your company workspace"}
            </small>
          </Link>
        ))}
      </div>
      <div className="detail-grid">
        <div>
          <SectionHeading
            title={admin ? "Needs your attention" : "Your hiring, at a glance"}
            to={`/${role}/${admin ? "companies" : "jobs"}`}
          />
          <Card className="flush">
            {(admin
              ? [
                  {
                    title: "Atlas Technologies",
                    meta: "Company verification · Software & technology",
                    path: "companies/1",
                  },
                  {
                    title: "Backend Java Developer",
                    meta: "Job moderation · Published",
                    path: "jobs/1",
                  },
                  {
                    title: "Amine Bennani",
                    meta: "User account · Candidate",
                    path: "users/1",
                  },
                ]
              : [
                  {
                    title: "Backend Java Developer",
                    meta: "Published · 3 candidate matches",
                    path: "jobs/1",
                  },
                  {
                    title: "Amine Bennani",
                    meta: "Interview stage · Backend Developer",
                    path: "applications/1",
                  },
                  {
                    title: "Software Engineer",
                    meta: "Draft · Ready for your review",
                    path: "jobs/4",
                  },
                ]
            ).map((item) => (
              <Link
                className="activity-row"
                key={item.title}
                to={`/${role}/${item.path}`}
              >
                <span className="file-icon">
                  <BriefcaseBusiness size={20} />
                </span>
                <div className="grow">
                  <strong>{item.title}</strong>
                  <span className="muted">{item.meta}</span>
                </div>
                <ArrowRight size={18} />
              </Link>
            ))}
          </Card>
        </div>
        <Card className="interview-card">
          <span className="eyebrow">
            {admin ? "COMMUNITY FIRST" : "UP NEXT"}
          </span>
          <h2>
            {admin
              ? "Trust starts with the details."
              : "Meet your next teammate."}
          </h2>
          <p>
            {admin
              ? "Review company information and job content to help candidates explore with confidence."
              : "Amine Bennani · Technical interview\n24 September, 10:00 · Africa/Casablanca"}
          </p>
          <ActionLink
            secondary
            to={`/${role}/${admin ? "companies" : "interviews/1"}`}
          >
            {admin ? "Review companies" : "View interview"}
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
  const { company, setCompany, notify } = useDemo();
  const navigate = useNavigate();
  return (
    <>
      <PageHeader
        title={
          create
            ? "Introduce your company"
            : edit
              ? "Edit company profile"
              : company.name
        }
        subtitle="A place for your story, your people, and your opportunities."
        action={
          !edit &&
          !create && (
            <ActionLink to={`/${role}/company/edit`}>Edit company</ActionLink>
          )
        }
      />
      {edit || create ? (
        <Card className="form-card">
          <EditorForm
            fields={[
              { name: "name", label: "Company name", required: true },
              { name: "industry", label: "Industry", required: true },
              { name: "city", label: "City", required: true },
              { name: "website", label: "Website", type: "url" },
              {
                name: "description",
                label: "About your company",
                type: "textarea",
                required: true,
              },
            ].map((f) => ({
              ...f,
              value: create ? "" : company[f.name as keyof typeof company],
            }))}
            cancelTo={`/${role}/company`}
            submit={create ? "Create demo company" : "Save company"}
            onSave={(v) => {
              setCompany({ ...company, ...v });
              notify("Company profile saved for this session.");
              navigate(`/${role}/company`);
            }}
          />
        </Card>
      ) : (
        <div className="detail-grid">
          <Card>
            <div className="company-logo large">AT</div>
            <h2>Building better, together.</h2>
            <p>{company.description}</p>
            <h3>Our industry</h3>
            <p>{company.industry}</p>
            <h3>Where we work</h3>
            <p>{company.city}, Morocco</p>
            <h3>Website</h3>
            <p>{company.website}</p>
            <ActionLink secondary to={`/${role}/jobs`}>
              View company jobs
            </ActionLink>
          </Card>
          <Card>
            <h3>Company verification</h3>
            <Badge>{company.status}</Badge>
            <p>
              Your company information helps candidates make informed decisions.
            </p>
            {role === "company-admin" && (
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
  const { jobs } = useDemo();
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("All statuses");
  const [page, setPage] = useState(1);
  const rows = jobs.filter(
    (j) =>
      j.company === "Atlas Technologies" &&
      j.title.toLowerCase().includes(query.toLowerCase()) &&
      (status === "All statuses" || status === j.status),
  );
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
          onChange={(v) => {
            setQuery(v);
            setPage(1);
          }}
          placeholder="Search company jobs"
        />
        <label>
          Status
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(1);
            }}
          >
            {["All statuses", "Draft", "Published", "Closed", "Archived"].map(
              (s) => (
                <option key={s}>{s}</option>
              ),
            )}
          </select>
        </label>
      </div>
      <Card className="flush">
        <div className="table-scroll" tabIndex={0}>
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
              {rows.slice((page - 1) * 3, page * 3).map((j) => (
                <tr key={j.id}>
                  <td>
                    <Link to={`/${role}/jobs/${j.id}`}>
                      <strong>{j.title}</strong>
                    </Link>
                    <small>{j.contract}</small>
                  </td>
                  <td>
                    {j.city}
                    <small>{j.mode}</small>
                  </td>
                  <td>
                    <Badge>{j.status}</Badge>
                  </td>
                  <td>30 Oct 2026</td>
                  <td>
                    <Link className="text-link" to={`/${role}/jobs/${j.id}`}>
                      Manage
                      <ArrowRight size={16} />
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {!rows.length && <Empty />}
      </Card>
      <Pagination page={page} total={rows.length} onChange={setPage} />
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
  const { jobs } = useDemo();
  const [query, setQuery] = useState("");
  const [min, setMin] = useState("0");
  const [location, setLocation] = useState("All locations");
  const [preview, setPreview] = useState(false);
  const job = jobs.find((j) => j.id === id);
  const person = candidates.find((c) => c.id === candidateId);
  if (!job || (detail && !person)) return <Empty title="Match unavailable" />;
  if (detail && person)
    return (
      <>
        <PageHeader
          title={person.name}
          subtitle={`${person.title} · ${person.city} · ${person.experience} experience`}
          action={
            <ActionLink secondary to={`/${role}/jobs/${id}/matches`}>
              All matches
            </ActionLink>
          }
        />
        <div className="detail-grid">
          <div className="stack">
            <Card>
              <h2>Candidate profile</h2>
              <p>
                Software developer focused on reliable services, thoughtful
                collaboration, and continuous learning.
              </p>
              <Skills items={job.skills} />
              <h3>Experience</h3>
              <p>{person.title} · Inovia · 2024–Present</p>
              <h3>Education</h3>
              <p>BSc Software Engineering · Université Hassan II</p>
              <h3>Languages</h3>
              <p>Arabic · French · English</p>
            </Card>
            <MatchBreakdown
              job={
                person.id === "1"
                  ? job
                  : {
                      ...job,
                      score: person.score,
                      components:
                        person.id === "2"
                          ? [100, 100, 100, 100, 60, 0]
                          : [80, 100, 100, 100, 100, 10],
                    }
              }
            />
          </div>
          <Card>
            <h3>Continue the conversation</h3>
            {person.id === "1" ? (
              <div className="stack">
                <ActionLink to={`/${role}/applications/1`}>
                  View application
                </ActionLink>
                <Button
                  variant="secondary"
                  onClick={() => setPreview(!preview)}
                >
                  View sample CV
                </Button>
                {preview && (
                  <div>
                    <h3>Amine Bennani</h3>
                    <p>Java developer · 2 years’ experience</p>
                    <p>BSc Software Engineering, 2024</p>
                    <p>Java · Spring Boot · REST API · MySQL · Git</p>
                    <span className="caption">Sample document preview</span>
                  </div>
                )}
              </div>
            ) : (
              <p>
                No application has been submitted for this sample candidate. CV
                access is unavailable.
              </p>
            )}
          </Card>
        </div>
      </>
    );
  const rows = candidates.filter(
    (c) =>
      c.name.toLowerCase().includes(query.toLowerCase()) &&
      c.score >= Number(min) &&
      (location === "All locations" || c.city === location),
  );
  return (
    <>
      <PageHeader
        title="People with potential"
        subtitle={`Ranked candidate matches for ${job.title}.`}
      />
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={setQuery}
          placeholder="Search candidates"
        />
        <label>
          Minimum match
          <select value={min} onChange={(e) => setMin(e.target.value)}>
            <option value="0">All matches</option>
            <option value="85">85% or higher</option>
            <option value="90">90% or higher</option>
          </select>
        </label>
        <label>
          Location
          <select
            value={location}
            onChange={(e) => setLocation(e.target.value)}
          >
            <option>All locations</option>
            <option>Casablanca</option>
            <option>Rabat</option>
          </select>
        </label>
      </div>
      <div className="stack">
        {rows.map((c) => (
          <Card key={c.id}>
            <div className="record-row">
              <span className="avatar large">
                {c.name
                  .split(" ")
                  .map((v) => v[0])
                  .slice(0, 2)
                  .join("")}
              </span>
              <div className="grow">
                <h3>
                  <Link to={`/${role}/jobs/${id}/matches/${c.id}`}>
                    {c.name}
                  </Link>
                </h3>
                <p>
                  {c.title} · {c.city} · {c.experience}
                </p>
              </div>
              <Score value={c.score} />
              <ActionLink secondary to={`/${role}/jobs/${id}/matches/${c.id}`}>
                View match
              </ActionLink>
            </div>
          </Card>
        ))}
      </div>
      {!rows.length && <Empty />}
    </>
  );
}
export function Members({
  detail = false,
  invite = false,
}: {
  detail?: boolean;
  invite?: boolean;
}) {
  const { id } = useParams();
  const { members, setMembers, notify } = useDemo();
  const navigate = useNavigate();
  const [query, setQuery] = useState("");
  const [confirm, setConfirm] = useState(false);
  const member = members.find((m) => m.id === id);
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
              { name: "name", label: "Full name", required: true },
              {
                name: "email",
                label: "Email address",
                type: "email",
                required: true,
              },
            ]}
            submit="Create demo invitation"
            cancelTo="/company-admin/members"
            onSave={(v) => {
              setMembers([
                ...members,
                {
                  id: String(Date.now()),
                  name: v.name,
                  email: v.email,
                  role: "Recruiter",
                  status: "Pending",
                },
              ]);
              notify("Demo invitation created. No email was sent.");
              navigate("/company-admin/members");
            }}
          />
        </Card>
      </>
    );
  if (detail) {
    if (!member) return <Empty title="Membership unavailable" />;
    return (
      <>
        <PageHeader title={member.name} subtitle={member.email} />
        <Card className="form-card">
          <h2>{member.role}</h2>
          <Badge>{member.status}</Badge>
          <p>Atlas Technologies · Company membership</p>
          <div className="actions">
            <Button variant="danger" onClick={() => setConfirm(true)}>
              {member.status === "Active"
                ? "Deactivate member"
                : "Activate member"}
            </Button>
            <ActionLink secondary to="/company-admin/members">
              Back to team
            </ActionLink>
          </div>
        </Card>
        {confirm && (
          <Modal
            title="Change membership status?"
            onClose={() => setConfirm(false)}
            onConfirm={() => {
              setMembers(
                members.map((m) =>
                  m.id === id
                    ? {
                        ...m,
                        status: m.status === "Active" ? "Inactive" : "Active",
                      }
                    : m,
                ),
              );
              notify("Sample membership updated.");
            }}
          >
            This changes the member’s demo status for this session.
          </Modal>
        )}
      </>
    );
  }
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
          onChange={setQuery}
          placeholder="Search team members"
        />
      </div>
      <Card className="flush">
        {members
          .filter((m) =>
            `${m.name} ${m.email}`.toLowerCase().includes(query.toLowerCase()),
          )
          .map((m) => (
            <Link
              className="activity-row"
              key={m.id}
              to={`/company-admin/members/${m.id}`}
            >
              <span className="avatar">{m.name.slice(0, 1)}</span>
              <div className="grow">
                <strong>{m.name}</strong>
                <span>
                  {m.email} · {m.role}
                </span>
              </div>
              <Badge>{m.status}</Badge>
              <ArrowRight size={16} />
            </Link>
          ))}
      </Card>
    </>
  );
}
export function AdminRecords({
  kind,
  detail = false,
}: {
  kind: "users" | "companies" | "jobs";
  detail?: boolean;
}) {
  const { id } = useParams();
  const {
    jobs,
    setJobs,
    company,
    setCompany,
    userStatus,
    setUserStatus,
    notify,
  } = useDemo();
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState("All statuses");
  const [confirm, setConfirm] = useState("");
  const rows =
    kind === "users"
      ? candidates.map((c) => ({
          id: c.id,
          title: c.name,
          description: `${c.title} · Candidate · ${c.city}`,
          status: userStatus[c.id] ?? "Active",
        }))
      : kind === "companies"
        ? [
            {
              id: "1",
              title: company.name,
              description: `${company.industry} · ${company.city}`,
              status: company.status,
            },
          ]
        : jobs.map((j) => ({
            id: j.id,
            title: j.title,
            description: `${j.company} · ${j.city}`,
            status: j.status,
          }));
  const record = rows.find((r) => r.id === id);
  const title =
    kind === "users"
      ? "User management"
      : kind === "companies"
        ? "Company verification"
        : "Job moderation";
  if (detail) {
    if (!record) return <Empty title="Record unavailable" />;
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
            {kind === "companies"
              ? company.description
              : kind === "jobs"
                ? jobs.find((j) => j.id === id)?.description
                : "Candidate account created 12 September 2026. This record contains illustrative profile information for administrative review."}
          </p>
          <h3>Administrative context</h3>
          <p>
            {kind === "companies"
              ? `Website: ${company.website}. Location: ${company.city}, Morocco.`
              : kind === "users"
                ? `Role: Candidate. Account state: ${record.status}.`
                : "Company: Atlas Technologies. Application deadline: 30 October 2026."}
          </p>
          <div className="actions">
            {(kind === "companies"
              ? ["Verified", "Rejected"]
              : kind === "users"
                ? [record.status === "Active" ? "Disabled" : "Active"]
                : ["Closed", "Archived"]
            ).map((status) => (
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
              <ActionLink secondary to="/admin/companies/1">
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
                setCompany({ ...company, status: confirm });
              else
                setJobs(
                  jobs.map((j) =>
                    j.id === id ? { ...j, status: confirm } : j,
                  ),
                );
              notify("Sample record updated.");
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
      (filter === "All statuses" || r.status === filter),
  );
  return (
    <>
      <PageHeader
        title={title}
        subtitle="Clear information. Considered decisions. A trusted community."
      />
      <div className="filter-bar">
        <SearchInput
          value={query}
          onChange={setQuery}
          placeholder={`Search ${kind}`}
        />
        <label>
          Status
          <select value={filter} onChange={(e) => setFilter(e.target.value)}>
            {["All statuses", ...new Set(rows.map((r) => r.status))].map(
              (s) => (
                <option key={s}>{s}</option>
              ),
            )}
          </select>
        </label>
      </div>
      <Card className="flush">
        <div className="table-scroll" tabIndex={0}>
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
              {results.map((r) => (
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
    </>
  );
}
