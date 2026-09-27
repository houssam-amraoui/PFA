import { useState } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  ArrowLeft,
  ArrowRight,
  Bookmark,
  BriefcaseBusiness,
  Clock,
  MapPin,
  Sparkles,
} from "lucide-react";
import { z } from "zod";
import { useDemo } from "./store";
import { useAuth } from "./auth-session";
import { ApiError } from "./auth-api";
import {
  isManagedJob,
  jobApi,
  jobDetailQueryKey,
  publicJobsQueryKey,
  type ContractType,
  type EducationLevel,
  type JobCardDto,
  type JobDetailDto,
  type JobInput,
  type JobStatus as ApiJobStatus,
  type LanguageLevel,
  type ManagedJobDto,
  type WorkMode,
} from "./job-api";
import {
  matchingApi,
  matchingKeys,
  shouldPollMatching,
  type MatchScore,
  type RecommendationFilters,
  type ScoreComponent,
} from "./matching-api";
import {
  type Job,
  type JobLanguage,
  type JobStatus,
  type Role,
} from "./data";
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

const pageSize = 3;

const workModeLabel: Record<WorkMode, string> = {
  ONSITE: "Onsite",
  REMOTE: "Remote",
  HYBRID: "Hybrid",
};
const workModeValue: Record<string, WorkMode> = {
  Onsite: "ONSITE",
  Remote: "REMOTE",
  Hybrid: "HYBRID",
};
const contractLabel: Record<ContractType, string> = {
  FULL_TIME: "Full time",
  PART_TIME: "Part time",
  CONTRACT: "Contract",
  INTERNSHIP: "Internship",
  TEMPORARY: "Temporary",
};
const contractValue: Record<string, ContractType> = Object.fromEntries(
  Object.entries(contractLabel).map(([value, label]) => [label, value]),
) as Record<string, ContractType>;
const educationLabel: Record<EducationLevel, string> = {
  NONE: "None",
  SECONDARY: "Secondary",
  ASSOCIATE: "Associate",
  BACHELOR: "Bachelor",
  MASTER: "Master",
  DOCTORATE: "Doctorate",
};
const educationValue: Record<string, EducationLevel> = Object.fromEntries(
  Object.entries(educationLabel).map(([value, label]) => [label, value]),
) as Record<string, EducationLevel>;
const languageLabel: Record<LanguageLevel, JobLanguage["level"]> = {
  BEGINNER: "Beginner",
  INTERMEDIATE: "Intermediate",
  ADVANCED: "Advanced",
  FLUENT: "Fluent",
  NATIVE: "Native",
};
const languageValue: Record<JobLanguage["level"], LanguageLevel> = {
  Beginner: "BEGINNER",
  Intermediate: "INTERMEDIATE",
  Advanced: "ADVANCED",
  Fluent: "FLUENT",
  Native: "NATIVE",
};
const statusLabel: Record<ApiJobStatus, JobStatus> = {
  DRAFT: "Draft",
  PUBLISHED: "Published",
  CLOSED: "Closed",
  ARCHIVED: "Archived",
};

function logoFor(name: string) {
  return name.split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase();
}

export function toViewJob(dto: JobCardDto | JobDetailDto | ManagedJobDto): Job {
  const detail = "description" in dto ? dto : null;
  const requiredSkills = detail?.skills.filter((skill) => skill.required) ?? [];
  const optionalSkills = detail?.skills.filter((skill) => !skill.required) ?? [];
  return {
    id: dto.id,
    title: dto.title,
    company: dto.company.name,
    logo: logoFor(dto.company.name),
    city: dto.city ?? "Location flexible",
    country: dto.country ?? "",
    mode: dto.workMode ? workModeLabel[dto.workMode] : "Not specified",
    contract: dto.contractType ? contractLabel[dto.contractType] : "Not specified",
    salary: "Compensation details not provided",
    score: 0,
    skills: requiredSkills.map((skill) => skill.name),
    missing: [],
    status: statusLabel[dto.status],
    description: detail?.description ?? "",
    components: [0, 0, 0, 0, 0, 0],
    minimumExperienceYears: dto.minimumExperienceYears,
    educationLevel: detail?.educationLevel ? educationLabel[detail.educationLevel] : "",
    applicationDeadline: dto.applicationDeadline?.slice(0, 10) ?? "",
    publishedAt: dto.publishedAt?.slice(0, 10) ?? null,
    optionalSkills: optionalSkills.map((skill) => skill.name),
    skillRequirements: detail?.skills.map((skill) => ({
      name: skill.name,
      required: skill.required,
      weight: skill.weight,
    })) ?? [],
    languages: detail?.languages.map((language) => ({
      name: language.name,
      level: languageLabel[language.minimumLevel],
      required: language.required,
    })) ?? [],
  };
}

function formatDate(value: string) {
  if (!value) return "Not set";
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "long",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(`${value}T00:00:00Z`));
}

function commaList(value: string) {
  return value
    .split(",")
    .map((item) => item.trim())
    .filter(Boolean);
}

function languageList(value: string, required: boolean): JobLanguage[] {
  return commaList(value).map((entry) => {
    const [name, suppliedLevel] = entry.split("—").map((part) => part.trim());
    const allowedLevels: JobLanguage["level"][] = [
      "Beginner",
      "Intermediate",
      "Advanced",
      "Fluent",
      "Native",
    ];
    const level = allowedLevels.find(
      (candidate) => candidate.toLowerCase() === suppliedLevel?.toLowerCase(),
    );
    return { name, level: level ?? "Intermediate", required };
  });
}

export function JobCard({
  job,
  compact = false,
  showMatch = true,
  showSkillFit = false,
  match,
}: {
  job: Job;
  compact?: boolean;
  showMatch?: boolean;
  showSkillFit?: boolean;
  match?: MatchScore;
}) {
  const { favorites, toggleFavorite } = useDemo();
  const saved = favorites.includes(job.id);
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
          className={`icon-button ${saved ? "saved" : ""}`}
          onClick={() => toggleFavorite(job.id)}
          aria-label={`${saved ? "Unsave" : "Save"} ${job.title}`}
          aria-pressed={saved}
          title={saved ? "Remove saved job" : "Save job"}
        >
          <Bookmark size={19} fill={saved ? "currentColor" : "none"} />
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
      {!compact && job.description && <p>{job.description}</p>}
      {showSkillFit ? (
        <div className="skill-fit" aria-label="Skill match summary">
          <div>
            <span className="caption muted">Matched skills</span>
            <Skills items={job.skills.slice(0, 3)} />
          </div>
          <div>
            <span className="caption muted">Missing skills</span>
            {job.missing.length ? (
              <Skills items={job.missing.slice(0, 3)} missing />
            ) : (
              <span className="caption success-text">No required skills missing</span>
            )}
          </div>
        </div>
      ) : job.skills.length > 0 ? (
        <Skills items={job.skills.slice(0, 3)} />
      ) : null}
      <div className="job-bottom">
        {showMatch ? (
          <Score value={job.score} />
        ) : (
          <span className="caption">Closes {formatDate(job.applicationDeadline)}</span>
        )}
        <Link className="text-link" to={`/candidate/jobs/${job.id}`}>
          {showMatch ? "View match" : "View details"} <ArrowRight size={16} />
        </Link>
      </div>
      {showMatch && (
        <div className="caption muted">
          Based on your analyzed CV · Updated {formatInstant(match?.calculatedAt)}
          {match?.stale ? " · Score update in progress" : ""}
        </div>
      )}
    </Card>
  );
}

const matchComponents = [
  { label: "Skills", weight: 45 },
  { label: "Experience", weight: 20 },
  { label: "Education", weight: 10 },
  { label: "Location & work mode", weight: 10 },
  { label: "Language", weight: 5 },
  { label: "Semantic similarity", weight: 10 },
] as const;

export function MatchScoreSummary({
  score,
  components,
  explanation,
  matchedSkills,
  missingRequiredSkills,
  missingOptionalSkills = [],
  componentDetails,
  calculatedAt,
  stale = false,
}: {
  score: number;
  components: number[];
  explanation: string;
  matchedSkills: string[];
  missingRequiredSkills: string[];
  missingOptionalSkills?: string[];
  componentDetails?: ScoreComponent[];
  calculatedAt?: string;
  stale?: boolean;
}) {
  return (
    <Card>
      <div className="section-heading">
        <h2>
          <Sparkles size={20} /> Why this matches
        </h2>
        <Score value={score} />
      </div>
      <p>{explanation}</p>
      <div className="breakdown">
        {matchComponents.map(({ label, weight }, index) => {
          const detail = componentDetails?.[index];
          const displayedWeight = detail?.effectiveWeight ?? weight;
          return (
          <div key={label}>
            <div>
              <span>{label} · {displayedWeight}% weight</span>
              <strong>{detail && !detail.applicable ? "Not applicable" : `${components[index]}%`}</strong>
            </div>
            <progress
              value={detail && !detail.applicable ? 0 : components[index]}
              max={100}
              aria-label={`${label} · ${displayedWeight}% weight`}
            />
            {detail?.evidence && <span className="caption muted">{detail.evidence}</span>}
          </div>
          );
        })}
      </div>
      <h4>Matched skills</h4>
      <Skills items={matchedSkills} />
      <h4>Missing required skills</h4>
      {missingRequiredSkills.length ? (
        <Skills items={missingRequiredSkills} missing />
      ) : (
        <p className="success-text">
          All required skills are represented in the sample profile.
        </p>
      )}
      {missingOptionalSkills.length > 0 && (
        <>
          <h4>Missing preferred skills</h4>
          <Skills items={missingOptionalSkills} missing />
        </>
      )}
      <p className="caption muted">
        Stored match explanation · Updated {formatInstant(calculatedAt)}
        {stale ? " · This score is stale while a fresh calculation completes" : ""}
      </p>
    </Card>
  );
}

export function MatchBreakdown({ job }: { job: Job }) {
  return (
    <MatchScoreSummary
      score={job.score}
      components={job.components}
      explanation={`${
        job.score >= 80
          ? "Your experience and core skills align well with this role."
          : "You have some relevant experience. Review the requirements below before applying."
      } This is an illustrative match based on the sample CV.`}
      matchedSkills={job.skills}
      missingRequiredSkills={job.missing}
      missingOptionalSkills={job.optionalSkills.filter(
        (skill) => !job.skills.includes(skill),
      )}
    />
  );
}

export function JobList({
  mode = "search",
}: {
  mode?: "search" | "recommended" | "favorites";
}) {
  if (mode === "search") return <ConnectedJobSearch />;
  if (mode === "recommended") return <ConnectedRecommendations />;
  return <PrototypeJobList mode={mode} />;
}

function formatInstant(value?: string) {
  if (!value) return "when available";
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(value));
}

function matchComponentsFor(score: MatchScore) {
  return [
    score.components.skills,
    score.components.experience,
    score.components.education,
    score.components.locationAndWorkMode,
    score.components.language,
    score.components.semantic,
  ];
}

function ConnectedRecommendations() {
  const [parameters, setParameters] = useSearchParams();
  const query = parameters.get("q") ?? "";
  const workMode = parameters.get("workMode") ?? "All work modes";
  const contract = parameters.get("contractType") ?? "All contract types";
  const city = parameters.get("city") ?? "All cities";
  const sort = parameters.get("sort") ?? "Best match";
  const suppliedPage = Number(parameters.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const filters: RecommendationFilters = {
    q: query.trim() || undefined,
    workMode: workModeValue[workMode] ? [workModeValue[workMode]] : undefined,
    contractType: contractValue[contract] ? [contractValue[contract]] : undefined,
    city: city === "All cities" ? undefined : city,
    sort: sort === "Job title" ? "title,asc" : sort === "Newest" ? "publishedAt,desc" : "totalScore,desc",
    page: page - 1,
    size: pageSize,
  };
  const recommendations = useQuery({
    queryKey: matchingKeys.recommendations(filters),
    queryFn: () => matchingApi.recommendations(filters),
    refetchInterval: (query) => shouldPollMatching(query.state.data?.readiness),
  });
  const update = (name: string, value: string) => {
    const next = new URLSearchParams(parameters);
    if (!value || value.startsWith("All ") || (name === "sort" && value === "Best match")) next.delete(name);
    else next.set(name, value);
    next.delete("page");
    setParameters(next);
  };
  const clearFilters = () => setParameters({});
  const hasFilters = Boolean(query) || workMode !== "All work modes" || contract !== "All contract types" || city !== "All cities";
  const rows = recommendations.data?.items.flatMap((recommendation) => {
    const score = recommendation.match.score;
    if (!score) return [];
    const job = toViewJob(recommendation.job);
    job.score = score.totalScore;
    job.skills = score.matchedSkills.map((skill) => skill.name);
    job.missing = score.missingRequiredSkills.map((skill) => skill.name);
    return [{ recommendation, score, job }];
  }) ?? [];
  return (
    <>
      <PageHeader title="Recommended for you" subtitle="Opportunities that connect your experience with what comes next." />
      {recommendations.data?.readiness.matching === "FAILED" && (
        <Notice danger>Match updates are temporarily unavailable. Stored scores remain visible where available. <Button variant="secondary" onClick={() => void recommendations.refetch()}>Retry</Button></Notice>
      )}
      {recommendations.data && ["PENDING", "PROCESSING"].includes(recommendations.data.readiness.matching) && (
        <Notice>Recommendations are being refreshed. Existing scores may be marked stale until recalculation finishes.</Notice>
      )}
      {recommendations.data?.readiness.matching === "NOT_READY" && (
        <Notice>Add and review an analyzed CV to receive job recommendations.</Notice>
      )}
      <div className="filter-bar">
        <SearchInput value={query} onChange={(value) => update("q", value)} placeholder="Search job title, company, or skill" />
        <label>Work mode<select value={workMode} onChange={(event) => update("workMode", event.target.value)}>{["All work modes", "Remote", "Hybrid", "Onsite"].map((value) => <option key={value}>{value}</option>)}</select></label>
        <label>Contract type<select value={contract} onChange={(event) => update("contractType", event.target.value)}>{["All contract types", "Full time", "Part time", "Internship", "Contract", "Temporary"].map((value) => <option key={value}>{value}</option>)}</select></label>
        <label>City<select value={city} onChange={(event) => update("city", event.target.value)}>{["All cities", "Casablanca", "Rabat", "Marrakech"].map((value) => <option key={value}>{value}</option>)}</select></label>
        <label>Sort by<select value={sort} onChange={(event) => update("sort", event.target.value)}><option>Best match</option><option>Newest</option><option>Job title</option></select></label>
        <Button variant="ghost" onClick={clearFilters} disabled={!hasFilters}>Clear filters</Button>
      </div>
      {recommendations.isPending ? <Card><p role="status">Loading recommendations…</p></Card> : recommendations.isError ? (
        <Notice danger>Recommendations could not be loaded. <Button variant="secondary" onClick={() => void recommendations.refetch()}>Retry</Button></Notice>
      ) : recommendations.data && (
        <>
          <div className="section-heading"><h2>{recommendations.data.totalElements} opportunities</h2><span className="caption">{recommendations.data.staleCount ? `${recommendations.data.staleCount} score${recommendations.data.staleCount === 1 ? "" : "s"} updating` : `Updated ${formatInstant(recommendations.data.asOf)}`}</span></div>
          <div className="job-grid">{rows.map(({ recommendation, score, job }) => <JobCard key={recommendation.id} job={job} match={score} showMatch showSkillFit />)}</div>
          {!rows.length && <Empty title={recommendations.data.unscoredCount ? "Recommendations are being prepared" : undefined} description={recommendations.data.unscoredCount ? `${recommendations.data.unscoredCount} eligible opportunity${recommendations.data.unscoredCount === 1 ? " is" : "ies are"} still being scored.` : undefined} />}
          <Pagination page={page} total={recommendations.data.totalElements} size={pageSize} onChange={(nextPage) => { const next = new URLSearchParams(parameters); if (nextPage === 1) next.delete("page"); else next.set("page", String(nextPage)); setParameters(next); }} />
        </>
      )}
    </>
  );
}

function ConnectedJobSearch() {
  const [parameters, setParameters] = useSearchParams();
  const query = parameters.get("q") ?? "";
  const workMode = parameters.get("workMode") ?? "All work modes";
  const contract = parameters.get("contractType") ?? "All contract types";
  const city = parameters.get("city") ?? "All cities";
  const sort = parameters.get("sort") ?? "Newest";
  const suppliedPage = Number(parameters.get("page") ?? "1");
  const page = Number.isInteger(suppliedPage) && suppliedPage > 0 ? suppliedPage : 1;
  const filters = {
    q: query.trim() || undefined,
    workMode: workModeValue[workMode] ? [workModeValue[workMode]] : undefined,
    contractType: contractValue[contract] ? [contractValue[contract]] : undefined,
    city: city === "All cities" ? undefined : city,
    sort:
      sort === "Job title"
        ? ("title,asc" as const)
        : sort === "Deadline"
          ? ("applicationDeadline,asc" as const)
          : ("publishedAt,desc" as const),
    page: page - 1,
    size: pageSize,
  };
  const jobsQuery = useQuery({
    queryKey: publicJobsQueryKey(filters),
    queryFn: () => jobApi.publicJobs(filters),
  });
  const update = (name: string, value: string) => {
    const next = new URLSearchParams(parameters);
    if (!value || value.startsWith("All ") || (name === "sort" && value === "Newest"))
      next.delete(name);
    else next.set(name, value);
    next.delete("page");
    setParameters(next);
  };
  const clearFilters = () => setParameters({});
  const hasFilters = Boolean(query) || workMode !== "All work modes" ||
    contract !== "All contract types" || city !== "All cities";
  const results = jobsQuery.data?.items.map(toViewJob) ?? [];
  return (
    <>
      <PageHeader
        title="Find your next opportunity"
        subtitle="Explore roles, meet great teams, and find a place to grow."
      />
      <div className="filter-bar">
        <SearchInput value={query} onChange={(value) => update("q", value)} placeholder="Search job title, company, or skill" />
        <label>
          Work mode
          <select value={workMode} onChange={(event) => update("workMode", event.target.value)}>
            {["All work modes", "Remote", "Hybrid", "Onsite"].map((value) => <option key={value}>{value}</option>)}
          </select>
        </label>
        <label>
          Contract type
          <select value={contract} onChange={(event) => update("contractType", event.target.value)}>
            {["All contract types", "Full time", "Part time", "Internship", "Contract", "Temporary"].map((value) => <option key={value}>{value}</option>)}
          </select>
        </label>
        <label>
          City
          <select value={city} onChange={(event) => update("city", event.target.value)}>
            {["All cities", "Casablanca", "Rabat", "Marrakech"].map((value) => <option key={value}>{value}</option>)}
          </select>
        </label>
        <label>
          Sort by
          <select value={sort} onChange={(event) => update("sort", event.target.value)}>
            <option>Newest</option>
            <option>Deadline</option>
            <option>Job title</option>
          </select>
        </label>
        <Button variant="ghost" onClick={clearFilters} disabled={!hasFilters}>Clear filters</Button>
      </div>
      {jobsQuery.isPending ? (
        <Card><p role="status">Loading opportunities…</p></Card>
      ) : jobsQuery.isError ? (
        <Notice danger>
          Opportunities could not be loaded. <Button variant="secondary" onClick={() => void jobsQuery.refetch()}>Retry</Button>
        </Notice>
      ) : (
        <>
          <div className="section-heading"><h2>{jobsQuery.data.totalElements} opportunities</h2></div>
          <div className="job-grid">
            {results.map((job) => <JobCard key={job.id} job={job} showMatch={false} />)}
          </div>
          {!results.length && <Empty />}
          <Pagination
            page={page}
            total={jobsQuery.data.totalElements}
            onChange={(nextPage) => {
              const next = new URLSearchParams(parameters);
              if (nextPage === 1) next.delete("page");
              else next.set("page", String(nextPage));
              setParameters(next);
            }}
            size={pageSize}
          />
        </>
      )}
    </>
  );
}

function PrototypeJobList({ mode }: { mode: "recommended" | "favorites" }) {
  const { jobs, favorites } = useDemo();
  const [query, setQuery] = useState("");
  const [workMode, setWorkMode] = useState("All work modes");
  const [contract, setContract] = useState("All contract types");
  const [city, setCity] = useState("All cities");
  const [sort, setSort] = useState(
    mode === "recommended" ? "Best match" : "Newest",
  );
  const [page, setPage] = useState(1);
  const resetPage = (change: () => void) => {
    change();
    setPage(1);
  };
  const results = jobs
    .filter(
      (job) =>
        job.status === "Published" &&
        (mode !== "favorites" || favorites.includes(job.id)) &&
        `${job.title} ${job.company} ${job.description} ${job.city} ${job.skills.join(" ")}`
          .toLowerCase()
          .includes(query.trim().toLowerCase()) &&
        (workMode === "All work modes" || job.mode === workMode) &&
        (contract === "All contract types" || job.contract === contract) &&
        (city === "All cities" || job.city === city),
    )
    .sort((first, second) => {
      if (sort === "Best match") return second.score - first.score;
      if (sort === "Job title") return first.title.localeCompare(second.title);
      if (sort === "Deadline")
        return first.applicationDeadline.localeCompare(
          second.applicationDeadline,
        );
      return (second.publishedAt ?? "").localeCompare(first.publishedAt ?? "");
    });
  const hasFilters =
    Boolean(query) ||
    workMode !== "All work modes" ||
    contract !== "All contract types" ||
    city !== "All cities";
  const clearFilters = () => {
    setQuery("");
    setWorkMode("All work modes");
    setContract("All contract types");
    setCity("All cities");
    setPage(1);
  };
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
          onChange={(value) => resetPage(() => setQuery(value))}
          placeholder="Search job title, company, or skill"
        />
        <label>
          Work mode
          <select
            value={workMode}
            onChange={(event) =>
              resetPage(() => setWorkMode(event.target.value))
            }
          >
            {["All work modes", "Remote", "Hybrid", "Onsite"].map(
              (value) => <option key={value}>{value}</option>,
            )}
          </select>
        </label>
        <label>
          Contract type
          <select
            value={contract}
            onChange={(event) =>
              resetPage(() => setContract(event.target.value))
            }
          >
            {[
              "All contract types",
              ...new Set(jobs.map((job) => job.contract)),
            ].map((value) => (
              <option key={value}>{value}</option>
            ))}
          </select>
        </label>
        <label>
          City
          <select
            value={city}
            onChange={(event) => resetPage(() => setCity(event.target.value))}
          >
            {["All cities", ...new Set(jobs.map((job) => job.city))].map(
              (value) => <option key={value}>{value}</option>,
            )}
          </select>
        </label>
        <label>
          Sort by
          <select
            value={sort}
            onChange={(event) => resetPage(() => setSort(event.target.value))}
          >
            {mode === "recommended" && <option>Best match</option>}
            <option>Newest</option>
            <option>Deadline</option>
            <option>Job title</option>
          </select>
        </label>
        <Button variant="ghost" onClick={clearFilters} disabled={!hasFilters}>
          Clear filters
        </Button>
      </div>
      <div className="section-heading">
        <h2>{results.length} opportunities</h2>
        {mode === "recommended" && (
          <span className="caption">All scores are illustrative</span>
        )}
      </div>
      <div className="job-grid">
        {results.slice((page - 1) * pageSize, page * pageSize).map((job) => (
          <JobCard
            key={job.id}
            job={job}
            showMatch={mode === "recommended"}
            showSkillFit={mode === "recommended"}
          />
        ))}
      </div>
      {!results.length && (
        <Empty
          title={
            mode === "favorites" && !hasFilters ? "No saved jobs yet" : undefined
          }
          action={
            mode === "favorites" && !hasFilters ? (
              <ActionLink to="/candidate/jobs">Explore jobs</ActionLink>
            ) : undefined
          }
        />
      )}
      <Pagination
        page={page}
        total={results.length}
        onChange={setPage}
        size={pageSize}
      />
    </>
  );
}

type LifecycleAction = "Published" | "Closed" | "Archived";

function actionCopy(action: LifecycleAction) {
  if (action === "Published")
    return {
      title: "Publish this job?",
      confirm: "Publish job",
      message:
        "Candidates will be able to find this opportunity and apply until its deadline.",
    };
  if (action === "Closed")
    return {
      title: "Close this job?",
      confirm: "Close job",
      message:
        "Candidates will no longer be able to find or apply to this opportunity. This cannot be reopened in the MVP.",
    };
  return {
    title: "Archive this job?",
    confirm: "Archive job",
    message:
      "The opportunity will be removed from active management views and cannot be reopened.",
  };
}

export function JobDetail({ role }: { role: Role }) {
  const { id } = useParams();
  const { jobs: prototypeJobs, favorites, toggleFavorite, notify } = useDemo();
  const { session } = useAuth();
  const queryClient = useQueryClient();
  const [confirm, setConfirm] = useState<LifecycleAction | null>(null);
  const [actionError, setActionError] = useState("");
  const candidate = role === "candidate";
  const prototypeJob = candidate
    ? prototypeJobs.find((candidateJob) => candidateJob.id === id)
    : undefined;
  const matchQuery = useQuery({
    queryKey: matchingKeys.candidateMatch(id ?? "unavailable"),
    queryFn: () => matchingApi.candidateMatch(id!),
    enabled: Boolean(candidate && id && !prototypeJob),
    refetchInterval: (query) => {
      const state = query.state.data?.state;
      return state === "PENDING" || state === "PROCESSING" ? 3000 : false;
    },
  });
  const detailQuery = useQuery({
    queryKey: jobDetailQueryKey(id ?? "unavailable"),
    queryFn: () => jobApi.detail(id!),
    enabled: Boolean(id && !prototypeJob),
  });
  const lifecycle = useMutation({
    mutationFn: async (action: LifecycleAction) => {
      const current = detailQuery.data;
      if (!id || !current || !isManagedJob(current)) throw new Error("Managed job unavailable");
      if (action === "Published") return jobApi.publish(id, current.version);
      if (action === "Closed") return jobApi.close(id, current.version);
      await jobApi.archive(id, current.version);
      const archived = await jobApi.detail(id);
      if (!isManagedJob(archived)) throw new Error("Managed job unavailable");
      return archived;
    },
    retry: false,
  });
  if (!prototypeJob && detailQuery.isPending)
    return (
      <>
        <PageHeader title="Job details" subtitle="Review this opportunity and its requirements." />
        <Card><p role="status">Loading job…</p></Card>
      </>
    );
  if (!prototypeJob && detailQuery.isError) {
    const unavailable = detailQuery.error instanceof ApiError && detailQuery.error.status === 404;
    return (
      <>
        <PageHeader title="Job details" subtitle="Review this opportunity and its requirements." />
        {unavailable ? (
          <Empty
            title="Job unavailable"
            description="This opportunity does not exist or is no longer available."
            action={<ActionLink to={`/${role}/jobs`}>Back to jobs</ActionLink>}
          />
        ) : (
          <Notice danger>
            The job could not be loaded. <Button variant="secondary" onClick={() => void detailQuery.refetch()}>Retry</Button>
          </Notice>
        )}
      </>
    );
  }
  const dto = detailQuery.data;
  if (!prototypeJob && (!dto || (!candidate && !isManagedJob(dto))))
    return <Empty title="Job unavailable" description="This opportunity is unavailable for your account." />;
  const job = prototypeJob ?? toViewJob(dto!);
  const prototypeMatch = prototypeJob;
  const managed = dto && isManagedJob(dto) ? dto : null;
  const canEdit = Boolean(managed?.allowedActions.includes("EDIT"));
  const canPublish = Boolean(managed?.allowedActions.includes("PUBLISH"));
  const canClose = Boolean(managed?.allowedActions.includes("CLOSE"));
  const canArchive = Boolean(managed?.allowedActions.includes("ARCHIVE"));
  const publicationReady = Boolean(
    dto?.description &&
      dto.workMode &&
      dto.contractType &&
      dto.applicationDeadline && new Date(dto.applicationDeadline).getTime() > Date.now() &&
      (dto.workMode === "REMOTE" || (dto.city && dto.country)),
  );
  const saved = favorites.includes(job.id);
  const copy = confirm ? actionCopy(confirm) : null;
  return (
    <>
      <Link className="back-link" to={`/${role}/jobs`}>
        <ArrowLeft size={16} />
        Back to jobs
      </Link>
      <PageHeader
        title={job.title}
        subtitle={`${job.company} · ${job.city}, ${job.country}`}
        action={
          candidate ? (
            <>
              <Button
                variant="secondary"
                onClick={() => toggleFavorite(job.id)}
              >
                <Bookmark size={16} fill={saved ? "currentColor" : "none"} />
                {saved ? "Saved" : "Save job"}
              </Button>
              <ActionLink to={`/candidate/jobs/${job.id}/apply`}>
                Apply for this role <ArrowRight size={16} />
              </ActionLink>
            </>
          ) : canEdit ? (
            <ActionLink to={`/${role}/jobs/${job.id}/edit`} secondary>
              Edit job
            </ActionLink>
          ) : undefined
        }
      />
      <div className="detail-grid">
        <div className="stack">
          <Card>
            <div className="job-meta">
              {!candidate && <Badge>{job.status}</Badge>}
              <span>
                <MapPin size={16} />
                {job.mode}
              </span>
              <span>
                <BriefcaseBusiness size={16} />
                {job.contract}
              </span>
            </div>
            <h2>About the opportunity</h2>
            <p>
              {job.description ||
                "A full description will be added before publication."}
            </p>
            <h3>Required skills</h3>
            {job.skills.length ? (
              <Skills items={job.skills} />
            ) : (
              <p className="muted">No required skills specified.</p>
            )}
            <h3>Preferred skills</h3>
            {job.optionalSkills.length ? (
              <Skills items={job.optionalSkills} />
            ) : (
              <p className="muted">No preferred skills specified.</p>
            )}
            <h3>Experience and education</h3>
            <p>
              {job.minimumExperienceYears === null
                ? "No minimum experience specified"
                : `${job.minimumExperienceYears} year${job.minimumExperienceYears === 1 ? "" : "s"} minimum`}
              {job.educationLevel ? ` · ${job.educationLevel}` : ""}
            </p>
            <h3>Language requirements</h3>
            {job.languages.length ? (
              <ul className="prose-list">
                {job.languages.map((language) => (
                  <li key={`${language.name}-${language.required}`}>
                    {language.name} — {language.level}
                    {language.required ? " (required)" : " (preferred)"}
                  </li>
                ))}
              </ul>
            ) : (
              <p className="muted">No language requirements specified.</p>
            )}
            <h3>What you can expect</h3>
            <p>
              {job.salary}. Flexible hours, a supportive team, and space to
              develop your craft.
            </p>
            <p className="caption">
              <Clock size={14} /> Applications close{" "}
              {formatDate(job.applicationDeadline)}
            </p>
          </Card>
          {prototypeMatch && <MatchBreakdown job={prototypeMatch} />}
          {candidate && !prototypeMatch && matchQuery.isPending && (
            <Card><p role="status">Loading your match…</p></Card>
          )}
          {candidate && !prototypeMatch && matchQuery.isError && (
            <Notice danger>Your match could not be loaded. <Button variant="secondary" onClick={() => void matchQuery.refetch()}>Retry</Button></Notice>
          )}
          {candidate && !prototypeMatch && matchQuery.data?.score && (() => {
            const score = matchQuery.data.score;
            const details = matchComponentsFor(score);
            return <MatchScoreSummary
              score={score.totalScore}
              components={details.map((component) => component.score ?? 0)}
              componentDetails={details}
              explanation={score.explanation}
              matchedSkills={score.matchedSkills.map((skill) => skill.name)}
              missingRequiredSkills={score.missingRequiredSkills.map((skill) => skill.name)}
              missingOptionalSkills={score.missingOptionalSkills.map((skill) => skill.name)}
              calculatedAt={score.calculatedAt}
              stale={score.stale}
            />;
          })()}
          {candidate && !prototypeMatch && matchQuery.data && !matchQuery.data.score && (
            <Notice>
              {matchQuery.data.state === "FAILED"
                ? "A match score is temporarily unavailable. You can still review and apply to this job."
                : matchQuery.data.reasonCode === "NO_ANALYZED_PROFILE"
                  ? "Review an analyzed CV to receive a match score for this job."
                  : "Your match score is being prepared. You can still review this opportunity."}
            </Notice>
          )}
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
              {actionError && <Notice danger>{actionError}</Notice>}
              <div className="stack">
                {job.status === "Published" && (
                  <ActionLink to={`/${role}/jobs/${job.id}/matches`}>
                    View candidate matches
                  </ActionLink>
                )}
                <ActionLink
                  secondary
                  to={`/${role}/applications?job=${job.id}`}
                >
                  View applications
                </ActionLink>
                {canPublish && (
                  <Button
                    onClick={() => setConfirm("Published")}
                    disabled={!publicationReady || lifecycle.isPending}
                  >
                    Publish job
                  </Button>
                )}
                {canClose && (
                  <Button
                    variant="danger"
                    onClick={() => setConfirm("Closed")}
                    disabled={lifecycle.isPending}
                  >
                    Close job
                  </Button>
                )}
                {canArchive && (
                  <Button
                    variant="danger"
                    onClick={() => setConfirm("Archived")}
                    disabled={lifecycle.isPending}
                  >
                    Archive job
                  </Button>
                )}
              </div>
              {canPublish && !publicationReady && (
                <Notice>
                  Add a description, work mode, contract type, future deadline,
                  and any required location before publishing.
                </Notice>
              )}
              {job.status === "Archived" && (
                <Notice>
                  This job is archived. Its history remains available, but it
                  cannot be edited or reopened.
                </Notice>
              )}
            </Card>
          )}
        </aside>
      </div>
      {confirm && copy && (
        <Modal
          title={copy.title}
          confirm={copy.confirm}
          confirmVariant={confirm === "Published" ? "primary" : "danger"}
          onClose={() => setConfirm(null)}
          onConfirm={() => {
            const action = confirm;
            setActionError("");
            void lifecycle.mutateAsync(action).then(async (saved) => {
              queryClient.setQueryData(jobDetailQueryKey(saved.id), saved);
              await queryClient.invalidateQueries({ queryKey: ["jobs", "public"] });
              await queryClient.invalidateQueries({ queryKey: matchingKeys.all });
              if (session?.membership)
                await queryClient.invalidateQueries({
                  queryKey: ["jobs", "company", session.membership.companyId],
                });
              notify(`Job ${action.toLowerCase()}.`);
            }).catch(async (error: unknown) => {
              if (error instanceof ApiError && error.code === "VERSION_CONFLICT") {
                await queryClient.invalidateQueries({ queryKey: jobDetailQueryKey(id!) });
                setActionError("The job changed elsewhere. Review the refreshed job before trying again.");
              } else if (error instanceof ApiError) setActionError(error.message);
              else setActionError("The job could not be updated. Please try again.");
            });
          }}
        >
          {copy.message}
        </Modal>
      )}
    </>
  );
}

export function JobEditor({ role }: { role: Role }) {
  const { id } = useParams();
  const { notify } = useDemo();
  const { session } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [formError, setFormError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const detailQuery = useQuery({
    queryKey: jobDetailQueryKey(id ?? "new"),
    queryFn: () => jobApi.detail(id!),
    enabled: Boolean(id),
  });
  const createJob = useMutation({ mutationFn: jobApi.create, retry: false });
  const updateJob = useMutation({
    mutationFn: (input: JobInput & { version: number }) => jobApi.update(id!, input),
    retry: false,
  });
  if (id && detailQuery.isPending)
    return (
      <>
        <PageHeader title="Edit job" subtitle="Help the right people see themselves on your team." />
        <Card><p role="status">Loading job editor…</p></Card>
      </>
    );
  if (id && detailQuery.isError) {
    const unavailable = detailQuery.error instanceof ApiError && [403, 404].includes(detailQuery.error.status);
    return (
      <>
        <PageHeader title="Edit job" subtitle="Help the right people see themselves on your team." />
        {unavailable ? (
          <Empty title="Job cannot be edited" description="This job is unavailable for your account." action={<ActionLink to={`/${role}/jobs`}>Back to jobs</ActionLink>} />
        ) : (
          <Notice danger>The job could not be loaded. <Button variant="secondary" onClick={() => void detailQuery.refetch()}>Retry</Button></Notice>
        )}
      </>
    );
  }
  const dto = detailQuery.data;
  const managed = dto && isManagedJob(dto) ? dto : null;
  const job = managed ? toViewJob(managed) : null;
  if (id && (!managed || !managed.allowedActions.includes("EDIT")))
    return (
      <Empty
        title="Job cannot be edited"
        description="Closed and archived jobs are retained as history and cannot be changed."
        action={<ActionLink to={`/${role}/jobs/${id}`}>Back to job</ActionLink>}
      />
    );
  const requiredLanguages = job?.languages
    .filter((language) => language.required)
    .map((language) => `${language.name} — ${language.level}`)
    .join(", ");
  const optionalLanguages = job?.languages
    .filter((language) => !language.required)
    .map((language) => `${language.name} — ${language.level}`)
    .join(", ");
  const fields: Field[] = [
    {
      name: "title",
      label: "Job title",
      required: true,
      value: job?.title,
      rule: z
        .string()
        .trim()
        .min(1, "Job title is required.")
        .max(200, "Use 200 characters or fewer."),
    },
    { name: "city", label: "City", value: job?.city },
    {
      name: "country",
      label: "Country",
      value: job?.country ?? "MA",
      help: "Use the two-letter country code, for example MA.",
      rule: z.string().trim().refine((value) => !value || /^[A-Za-z]{2}$/.test(value), "Use a two-letter country code."),
    },
    {
      name: "description",
      label: "Job description",
      type: "textarea",
      value: job?.description,
    },
    {
      name: "requiredSkills",
      label: "Required skills",
      value: job?.skills.join(", "),
      help: "Separate skills with commas.",
    },
    {
      name: "optionalSkills",
      label: "Preferred skills",
      value: job?.optionalSkills.join(", "),
      help: "Separate skills with commas.",
    },
    {
      name: "experience",
      label: "Minimum experience (years)",
      type: "number",
      value: job?.minimumExperienceYears?.toString() ?? "",
      rule: z
        .string()
        .refine(
          (value) =>
            value === "" ||
            (Number.isFinite(Number(value)) && Number(value) >= 0),
          "Enter zero or a positive number.",
        ),
    },
    {
      name: "education",
      label: "Education",
      options: Object.values(educationLabel),
      value: job?.educationLevel,
    },
    {
      name: "mode",
      label: "Work mode",
      options: ["Remote", "Hybrid", "Onsite"],
      value: job?.mode,
    },
    {
      name: "contract",
      label: "Contract type",
      options: [
        "Full time",
        "Part time",
        "Internship",
        "Contract",
        "Temporary",
      ],
      value: job?.contract,
    },
    {
      name: "requiredLanguages",
      label: "Required languages",
      value: requiredLanguages,
      help: "Use Language — Level, separated by commas.",
    },
    {
      name: "optionalLanguages",
      label: "Preferred languages",
      value: optionalLanguages,
      help: "Use Language — Level, separated by commas.",
    },
    {
      name: "deadline",
      label: "Application deadline",
      type: "date",
      value: job?.applicationDeadline,
    },
    {
      name: "salary",
      label: "Salary range (optional)",
      value: job?.salary,
    },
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
          cancelTo={id ? `/${role}/jobs/${id}` : `/${role}/jobs`}
          validate={(values, context) => {
            if (
              ["Hybrid", "Onsite"].includes(values.mode) &&
              !values.city.trim()
            )
              context.addIssue({
                code: "custom",
                path: ["city"],
                message: "City is required for onsite or hybrid work.",
              });
            if (values.city.trim() && !values.country.trim())
              context.addIssue({
                code: "custom",
                path: ["country"],
                message: "Country is required when a city is provided.",
              });
            if (
              values.deadline &&
              new Date(`${values.deadline}T23:59:59Z`).getTime() <= Date.now()
            )
              context.addIssue({
                code: "custom",
                path: ["deadline"],
                message: "Choose a future application deadline.",
              });
            if (managed?.status === "PUBLISHED") {
              if (!values.description.trim())
                context.addIssue({
                  code: "custom",
                  path: ["description"],
                  message: "A published job needs a description.",
                });
              if (!values.mode)
                context.addIssue({
                  code: "custom",
                  path: ["mode"],
                  message: "A published job needs a work mode.",
                });
              if (!values.contract)
                context.addIssue({
                  code: "custom",
                  path: ["contract"],
                  message: "A published job needs a contract type.",
                });
              if (!values.deadline)
                context.addIssue({
                  code: "custom",
                  path: ["deadline"],
                  message: "A published job needs an application deadline.",
                });
            }
            const requirements = [
              ...commaList(values.requiredSkills),
              ...commaList(values.optionalSkills),
            ].map((value) => value.toLowerCase());
            if (new Set(requirements).size !== requirements.length)
              context.addIssue({
                code: "custom",
                path: ["optionalSkills"],
                message: "List each skill only once.",
              });
            const languages = [
              ...languageList(values.requiredLanguages, true),
              ...languageList(values.optionalLanguages, false),
            ].map((value) => value.name.toLowerCase());
            if (new Set(languages).size !== languages.length)
              context.addIssue({
                code: "custom",
                path: ["optionalLanguages"],
                message: "List each language only once.",
              });
          }}
          onSave={async (values) => {
            setFormError("");
            setFieldErrors({});
            const requiredSkills = commaList(values.requiredSkills);
            const optionalSkills = commaList(values.optionalSkills);
            const optional = (value: string) => value.trim() || null;
            const input: JobInput = {
              title: values.title.trim(),
              city: optional(values.city),
              country: values.country.trim() ? values.country.trim().toUpperCase() : null,
              description: optional(values.description),
              skills: [
                ...requiredSkills.map((name) => ({
                  name,
                  required: true,
                  weight: 1,
                })),
                ...optionalSkills.map((name) => ({
                  name,
                  required: false,
                  weight: 1,
                })),
              ],
              minimumExperienceYears:
                values.experience === "" ? null : Number(values.experience),
              educationLevel: educationValue[values.education] ?? null,
              workMode: workModeValue[values.mode] ?? null,
              contractType: contractValue[values.contract] ?? null,
              languages: [
                ...languageList(values.requiredLanguages, true),
                ...languageList(values.optionalLanguages, false),
              ].map((language) => ({
                name: language.name,
                minimumLevel: languageValue[language.level],
                required: language.required,
              })),
              applicationDeadline: values.deadline
                ? `${values.deadline}T23:59:59Z`
                : null,
            };
            try {
              const saved = id
                ? await updateJob.mutateAsync({ ...input, version: managed!.version })
                : await createJob.mutateAsync(input);
              queryClient.setQueryData(jobDetailQueryKey(saved.id), saved);
              if (session?.membership)
                await queryClient.invalidateQueries({
                  queryKey: ["jobs", "company", session.membership.companyId],
                });
              if (id) await queryClient.invalidateQueries({ queryKey: ["jobs", "public"] });
              if (id) await queryClient.invalidateQueries({ queryKey: matchingKeys.all });
              notify(id ? "Job changes saved." : "Job draft saved.");
              navigate(`/${role}/jobs/${saved.id}`);
            } catch (error) {
              if (error instanceof ApiError) {
                const fieldMap: Record<string, string> = {
                  minimumExperienceYears: "experience",
                  educationLevel: "education",
                  workMode: "mode",
                  contractType: "contract",
                  applicationDeadline: "deadline",
                  skills: "requiredSkills",
                  languages: "requiredLanguages",
                };
                setFieldErrors(Object.fromEntries(error.fieldErrors.map((item) => {
                  const root = item.field.replace(/\[.*$/, "");
                  return [fieldMap[root] ?? root, item.message];
                })));
                if (error.code === "VERSION_CONFLICT") {
                  await queryClient.invalidateQueries({ queryKey: jobDetailQueryKey(id!) });
                  setFormError("The job changed elsewhere. Review the refreshed job before saving again.");
                } else setFormError(error.message);
              } else {
                setFormError(id
                  ? "The job could not be saved. Please try again."
                  : "The draft creation result is uncertain. Check the company job list before trying again.");
              }
            }
          }}
          submissionError={formError}
          fieldErrors={fieldErrors}
          submitting={createJob.isPending || updateJob.isPending}
        />
      </Card>
    </>
  );
}
