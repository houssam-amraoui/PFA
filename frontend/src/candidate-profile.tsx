import { useEffect, useState, type ReactNode } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { Plus, Trash2, MapPin } from "lucide-react";
import {
  useFieldArray,
  useForm,
} from "react-hook-form";
import { useNavigate } from "react-router-dom";
import { z } from "zod";
import type { CandidateProfile } from "./data";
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
  Skills,
} from "./ui";

const optionalText = (maximum: number, label: string) =>
  z.string().trim().max(maximum, `${label} must be ${maximum} characters or fewer.`);
const requiredText = (maximum: number, label: string) =>
  optionalText(maximum, label).min(1, `${label} is required.`);
const optionalYears = z
  .string()
  .refine(
    (value) => value === "" || (/^\d+(\.\d{1,2})?$/.test(value) && Number(value) <= 80),
    "Enter a number from 0 to 80 with up to two decimals.",
  );
const month = z.string().regex(/^\d{4}-(0[1-9]|1[0-2])$/, "Choose a valid month.");
const optionalMonth = z.union([z.literal(""), month]);
const optionalDate = z.union([
  z.literal(""),
  z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Choose a valid date."),
]);

const profileSchema = z
  .object({
    name: z.string(),
    firstName: requiredText(100, "First name"),
    lastName: requiredText(100, "Last name"),
    email: z.string().email(),
    phone: optionalText(30, "Phone number"),
    title: optionalText(200, "Professional headline"),
    city: optionalText(100, "City"),
    country: z.union([z.literal(""), z.string().regex(/^[A-Z]{2}$/, "Use a two-letter country code.")]),
    summary: optionalText(5000, "Professional summary"),
    totalExperienceYears: optionalYears,
    educationLevel: z.enum(["", "NONE", "SECONDARY", "ASSOCIATE", "BACHELOR", "MASTER", "DOCTORATE"]),
    skills: z
      .array(
        z.object({
          name: requiredText(100, "Skill name"),
          proficiencyLevel: z.enum(["", "BEGINNER", "INTERMEDIATE", "ADVANCED", "EXPERT"]),
          yearsOfExperience: optionalYears,
        }),
      )
      .max(100),
    experiences: z
      .array(
        z.object({
          jobTitle: requiredText(200, "Job title"),
          companyName: requiredText(200, "Company name"),
          startDate: month,
          endDate: optionalMonth,
          current: z.boolean(),
          description: optionalText(10000, "Description"),
        }),
      )
      .max(50),
    education: z
      .array(
        z.object({
          degree: requiredText(200, "Degree"),
          fieldOfStudy: optionalText(200, "Field of study"),
          institution: requiredText(200, "Institution"),
          level: z.enum(["", "NONE", "SECONDARY", "ASSOCIATE", "BACHELOR", "MASTER", "DOCTORATE"]),
          startDate: optionalMonth,
          endDate: optionalMonth,
        }),
      )
      .max(30),
    certifications: z
      .array(
        z.object({
          name: requiredText(200, "Certification name"),
          issuer: optionalText(200, "Issuer"),
          issueDate: optionalDate,
          expirationDate: optionalDate,
          credentialUrl: z.union([
            z.literal(""),
            z.string().url("Enter a valid URL.").refine((value) => /^https?:\/\//i.test(value), "Use an HTTP or HTTPS URL."),
          ]),
        }),
      )
      .max(50),
    languages: z
      .array(
        z.object({
          name: requiredText(100, "Language name"),
          level: z.enum(["BEGINNER", "INTERMEDIATE", "ADVANCED", "FLUENT", "NATIVE"]),
        }),
      )
      .max(30),
    preferredJobTitles: z.array(z.object({ value: requiredText(200, "Preferred job title") })).max(20),
    preferredLocations: z
      .array(
        z.object({
          city: optionalText(100, "Preferred city"),
          country: z.string().regex(/^[A-Z]{2}$/, "Use a two-letter country code."),
        }),
      )
      .max(20),
    preferredWorkModes: z.array(z.enum(["ONSITE", "REMOTE", "HYBRID"])).max(20),
    preferredContractTypes: z
      .array(z.enum(["FULL_TIME", "PART_TIME", "CONTRACT", "INTERNSHIP", "TEMPORARY"]))
      .max(20),
    visibility: z.enum(["PRIVATE", "DISCOVERABLE"]),
  })
  .superRefine((value, context) => {
    if (value.city && !value.country) {
      context.addIssue({ code: "custom", path: ["country"], message: "Country is required when a city is provided." });
    }
    const duplicate = (values: string[]) => {
      const normalized = values.map((item) => item.trim().toLocaleLowerCase());
      return normalized.findIndex((item, index) => normalized.indexOf(item) !== index);
    };
    const skillDuplicate = duplicate(value.skills.map((item) => item.name));
    if (skillDuplicate >= 0)
      context.addIssue({ code: "custom", path: ["skills", skillDuplicate, "name"], message: "Each skill can be added only once." });
    const languageDuplicate = duplicate(value.languages.map((item) => item.name));
    if (languageDuplicate >= 0)
      context.addIssue({ code: "custom", path: ["languages", languageDuplicate, "name"], message: "Each language can be added only once." });
    const titleDuplicate = duplicate(value.preferredJobTitles.map((item) => item.value));
    if (titleDuplicate >= 0)
      context.addIssue({ code: "custom", path: ["preferredJobTitles", titleDuplicate, "value"], message: "Each preferred title can be added only once." });
    const locationDuplicate = duplicate(
      value.preferredLocations.map((item) => `${item.country}:${item.city}`),
    );
    if (locationDuplicate >= 0)
      context.addIssue({ code: "custom", path: ["preferredLocations", locationDuplicate, "city"], message: "Each preferred location can be added only once." });
    value.experiences.forEach((item, index) => {
      if (item.current && item.endDate)
        context.addIssue({ code: "custom", path: ["experiences", index, "endDate"], message: "A current role cannot have an end date." });
      if (!item.current && !item.endDate)
        context.addIssue({ code: "custom", path: ["experiences", index, "endDate"], message: "Add an end date or mark this as your current role." });
      if (item.endDate && item.endDate < item.startDate)
        context.addIssue({ code: "custom", path: ["experiences", index, "endDate"], message: "End date cannot be before start date." });
    });
    value.education.forEach((item, index) => {
      if (item.startDate && item.endDate && item.endDate < item.startDate)
        context.addIssue({ code: "custom", path: ["education", index, "endDate"], message: "End date cannot be before start date." });
    });
    value.certifications.forEach((item, index) => {
      if (item.issueDate && item.expirationDate && item.expirationDate < item.issueDate)
        context.addIssue({ code: "custom", path: ["certifications", index, "expirationDate"], message: "Expiration cannot be before issue date." });
    });
  });

type ProfileForm = z.infer<typeof profileSchema>;
const labels: Record<string, string> = {
  BEGINNER: "Beginner",
  INTERMEDIATE: "Intermediate",
  ADVANCED: "Advanced",
  EXPERT: "Expert",
  FLUENT: "Fluent",
  NATIVE: "Native",
  NONE: "No qualification",
  SECONDARY: "Secondary",
  ASSOCIATE: "Associate",
  BACHELOR: "Bachelor's",
  MASTER: "Master's",
  DOCTORATE: "Doctorate",
  ONSITE: "Onsite",
  REMOTE: "Remote",
  HYBRID: "Hybrid",
  FULL_TIME: "Full time",
  PART_TIME: "Part time",
  CONTRACT: "Contract",
  INTERNSHIP: "Internship",
  TEMPORARY: "Temporary",
  PRIVATE: "Private",
  DISCOVERABLE: "Visible to recruiters",
};
const proficiency = ["", "BEGINNER", "INTERMEDIATE", "ADVANCED", "EXPERT"] as const;
const educationLevels = ["", "NONE", "SECONDARY", "ASSOCIATE", "BACHELOR", "MASTER", "DOCTORATE"] as const;
const languageLevels = ["BEGINNER", "INTERMEDIATE", "ADVANCED", "FLUENT", "NATIVE"] as const;

function ErrorText({ error }: { error?: { message?: string } }) {
  return error?.message ? <small className="field-error">{error.message}</small> : null;
}

function CollectionHeader({ title, description, onAdd, addLabel }: { title: string; description: string; onAdd: () => void; addLabel: string }) {
  return (
    <div className="collection-heading">
      <div><h2>{title}</h2><p className="muted">{description}</p></div>
      <Button type="button" variant="secondary" onClick={onAdd}><Plus size={16} />{addLabel}</Button>
    </div>
  );
}

function CollectionItem({ title, onRemove, children }: { title: string; onRemove: () => void; children: ReactNode }) {
  return (
    <fieldset className="collection-item">
      <legend>{title}</legend>
      <Button type="button" variant="ghost" onClick={onRemove} aria-label={`Remove ${title}`}><Trash2 size={16} />Remove</Button>
      <div className="form-grid">{children}</div>
    </fieldset>
  );
}

function EmptyCollection({ children }: { children: string }) {
  return <p className="collection-empty">{children}</p>;
}

function ProfileEditor({ analysis }: { analysis: boolean }) {
  const { profile, setProfile, notify } = useDemo();
  const navigate = useNavigate();
  const [discarding, setDiscarding] = useState(false);
  const {
    control,
    register,
    handleSubmit,
    watch,
    formState: { errors, isDirty, isSubmitting },
  } = useForm<ProfileForm>({ resolver: zodResolver(profileSchema), defaultValues: profile });
  const skills = useFieldArray({ control, name: "skills" });
  const experiences = useFieldArray({ control, name: "experiences" });
  const education = useFieldArray({ control, name: "education" });
  const certifications = useFieldArray({ control, name: "certifications" });
  const languages = useFieldArray({ control, name: "languages" });
  const titles = useFieldArray({ control, name: "preferredJobTitles" });
  const locations = useFieldArray({ control, name: "preferredLocations" });
  const experienceValues = watch("experiences");

  useEffect(() => {
    const warn = (event: BeforeUnloadEvent) => {
      if (!isDirty) return;
      event.preventDefault();
      event.returnValue = "";
    };
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [isDirty]);

  const invalid = () => {
    requestAnimationFrame(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());
  };
  const save = (values: ProfileForm) => {
    const next: CandidateProfile = { ...values, name: `${values.firstName} ${values.lastName}`.trim() };
    setProfile(next);
    notify(analysis ? "Sample profile reviewed and saved." : "Profile updated for this session.");
    navigate("/candidate/profile");
  };
  const field = (name: string, label: string, input: ReactNode, error?: { message?: string }, full = false) => (
    <div className={`field ${full ? "full" : ""}`}>
      <label htmlFor={name}>{label}</label>{input}<ErrorText error={error} />
    </div>
  );

  return (
    <>
      <PageHeader title={analysis ? "Review your CV analysis" : "Make your profile yours"} subtitle={analysis ? "AI-assisted suggestions. Review and correct every detail before saving." : "Show your experience, your strengths, and where you want to go."} />
      {analysis && <Notice>This is a fixed sample extraction for prototype review. It is not generated from an uploaded file.</Notice>}
      {isDirty && <Notice>You have unsaved changes. Save before leaving to keep your updates.</Notice>}
      <form className="profile-editor" onSubmit={handleSubmit(save, invalid)} noValidate aria-busy={isSubmitting}>
        {Object.keys(errors).length > 0 && <Notice danger>Please correct the highlighted fields. Your changes are still here.</Notice>}
        <Card>
          <h2>Personal details</h2>
          <p className="muted">Your email belongs to account settings and cannot be changed here.</p>
          <div className="form-grid">
            {field("firstName", "First name *", <input id="firstName" {...register("firstName")} aria-invalid={!!errors.firstName} autoComplete="given-name" />, errors.firstName)}
            {field("lastName", "Last name *", <input id="lastName" {...register("lastName")} aria-invalid={!!errors.lastName} autoComplete="family-name" />, errors.lastName)}
            {field("email", "Email address", <input id="email" {...register("email")} disabled />)}
            {field("phone", "Phone number", <input id="phone" {...register("phone")} aria-invalid={!!errors.phone} autoComplete="tel" />, errors.phone)}
            {field("city", "City", <input id="city" {...register("city")} aria-invalid={!!errors.city} />, errors.city)}
            {field("country", "Country code", <input id="country" {...register("country")} aria-invalid={!!errors.country} maxLength={2} placeholder="MA" />, errors.country)}
            {field("title", "Professional headline", <input id="title" {...register("title")} aria-invalid={!!errors.title} />, errors.title)}
            {field("totalExperienceYears", "Total experience (years)", <input id="totalExperienceYears" inputMode="decimal" {...register("totalExperienceYears")} aria-invalid={!!errors.totalExperienceYears} />, errors.totalExperienceYears)}
            {field("educationLevel", "Highest education level", <select id="educationLevel" {...register("educationLevel")}>{educationLevels.map((value) => <option key={value} value={value}>{value ? labels[value] : "Not specified"}</option>)}</select>)}
            {field("summary", "Professional summary", <textarea id="summary" rows={5} {...register("summary")} aria-invalid={!!errors.summary} />, errors.summary, true)}
            {field("visibility", "Profile visibility", <select id="visibility" {...register("visibility")}><option value="DISCOVERABLE">Visible to recruiters</option><option value="PRIVATE">Private</option></select>)}
          </div>
        </Card>

        <Card>
          <CollectionHeader title="Skills" description="Add your proficiency and years of hands-on experience." addLabel="Add skill" onAdd={() => skills.append({ name: "", proficiencyLevel: "", yearsOfExperience: "" })} />
          {!skills.fields.length && <EmptyCollection>No skills added yet. Add a skill to help describe your strengths.</EmptyCollection>}
          {skills.fields.map((item, index) => <CollectionItem key={item.id} title={`Skill ${index + 1}`} onRemove={() => skills.remove(index)}>
            {field(`skills.${index}.name`, "Skill name *", <input id={`skills.${index}.name`} {...register(`skills.${index}.name`)} aria-invalid={!!errors.skills?.[index]?.name} />, errors.skills?.[index]?.name)}
            {field(`skills.${index}.proficiencyLevel`, "Proficiency", <select id={`skills.${index}.proficiencyLevel`} {...register(`skills.${index}.proficiencyLevel`)}>{proficiency.map((value) => <option key={value} value={value}>{value ? labels[value] : "Not specified"}</option>)}</select>)}
            {field(`skills.${index}.yearsOfExperience`, "Years of experience", <input id={`skills.${index}.yearsOfExperience`} inputMode="decimal" {...register(`skills.${index}.yearsOfExperience`)} aria-invalid={!!errors.skills?.[index]?.yearsOfExperience} />, errors.skills?.[index]?.yearsOfExperience)}
          </CollectionItem>)}
        </Card>

        <Card>
          <CollectionHeader title="Experience" description="List roles from most recent to oldest." addLabel="Add experience" onAdd={() => experiences.append({ jobTitle: "", companyName: "", startDate: "", endDate: "", current: false, description: "" })} />
          {!experiences.fields.length && <EmptyCollection>No experience added yet. You can still save your profile.</EmptyCollection>}
          {experiences.fields.map((item, index) => <CollectionItem key={item.id} title={`Experience ${index + 1}`} onRemove={() => experiences.remove(index)}>
            {field(`experiences.${index}.jobTitle`, "Job title *", <input id={`experiences.${index}.jobTitle`} {...register(`experiences.${index}.jobTitle`)} aria-invalid={!!errors.experiences?.[index]?.jobTitle} />, errors.experiences?.[index]?.jobTitle)}
            {field(`experiences.${index}.companyName`, "Company *", <input id={`experiences.${index}.companyName`} {...register(`experiences.${index}.companyName`)} aria-invalid={!!errors.experiences?.[index]?.companyName} />, errors.experiences?.[index]?.companyName)}
            {field(`experiences.${index}.startDate`, "Start month *", <input id={`experiences.${index}.startDate`} type="month" {...register(`experiences.${index}.startDate`)} aria-invalid={!!errors.experiences?.[index]?.startDate} />, errors.experiences?.[index]?.startDate)}
            {field(`experiences.${index}.endDate`, "End month", <input id={`experiences.${index}.endDate`} type="month" disabled={experienceValues[index]?.current} {...register(`experiences.${index}.endDate`)} aria-invalid={!!errors.experiences?.[index]?.endDate} />, errors.experiences?.[index]?.endDate)}
            <label className="check-option full"><input type="checkbox" {...register(`experiences.${index}.current`)} />I currently work here</label>
            {field(`experiences.${index}.description`, "Description", <textarea id={`experiences.${index}.description`} rows={3} {...register(`experiences.${index}.description`)} aria-invalid={!!errors.experiences?.[index]?.description} />, errors.experiences?.[index]?.description, true)}
          </CollectionItem>)}
        </Card>

        <Card>
          <CollectionHeader title="Education" description="Add degrees or other formal education." addLabel="Add education" onAdd={() => education.append({ degree: "", fieldOfStudy: "", institution: "", level: "", startDate: "", endDate: "" })} />
          {!education.fields.length && <EmptyCollection>No education added yet.</EmptyCollection>}
          {education.fields.map((item, index) => <CollectionItem key={item.id} title={`Education ${index + 1}`} onRemove={() => education.remove(index)}>
            {field(`education.${index}.degree`, "Degree *", <input id={`education.${index}.degree`} {...register(`education.${index}.degree`)} aria-invalid={!!errors.education?.[index]?.degree} />, errors.education?.[index]?.degree)}
            {field(`education.${index}.fieldOfStudy`, "Field of study", <input id={`education.${index}.fieldOfStudy`} {...register(`education.${index}.fieldOfStudy`)} aria-invalid={!!errors.education?.[index]?.fieldOfStudy} />, errors.education?.[index]?.fieldOfStudy)}
            {field(`education.${index}.institution`, "Institution *", <input id={`education.${index}.institution`} {...register(`education.${index}.institution`)} aria-invalid={!!errors.education?.[index]?.institution} />, errors.education?.[index]?.institution)}
            {field(`education.${index}.level`, "Education level", <select id={`education.${index}.level`} {...register(`education.${index}.level`)}>{educationLevels.map((value) => <option key={value} value={value}>{value ? labels[value] : "Not specified"}</option>)}</select>)}
            {field(`education.${index}.startDate`, "Start month", <input id={`education.${index}.startDate`} type="month" {...register(`education.${index}.startDate`)} aria-invalid={!!errors.education?.[index]?.startDate} />, errors.education?.[index]?.startDate)}
            {field(`education.${index}.endDate`, "End month", <input id={`education.${index}.endDate`} type="month" {...register(`education.${index}.endDate`)} aria-invalid={!!errors.education?.[index]?.endDate} />, errors.education?.[index]?.endDate)}
          </CollectionItem>)}
        </Card>

        <Card>
          <CollectionHeader title="Certifications" description="Include credentials that support your professional profile." addLabel="Add certification" onAdd={() => certifications.append({ name: "", issuer: "", issueDate: "", expirationDate: "", credentialUrl: "" })} />
          {!certifications.fields.length && <EmptyCollection>No certifications added yet.</EmptyCollection>}
          {certifications.fields.map((item, index) => <CollectionItem key={item.id} title={`Certification ${index + 1}`} onRemove={() => certifications.remove(index)}>
            {field(`certifications.${index}.name`, "Certification name *", <input id={`certifications.${index}.name`} {...register(`certifications.${index}.name`)} aria-invalid={!!errors.certifications?.[index]?.name} />, errors.certifications?.[index]?.name)}
            {field(`certifications.${index}.issuer`, "Issuer", <input id={`certifications.${index}.issuer`} {...register(`certifications.${index}.issuer`)} aria-invalid={!!errors.certifications?.[index]?.issuer} />, errors.certifications?.[index]?.issuer)}
            {field(`certifications.${index}.issueDate`, "Issue date", <input id={`certifications.${index}.issueDate`} type="date" {...register(`certifications.${index}.issueDate`)} aria-invalid={!!errors.certifications?.[index]?.issueDate} />, errors.certifications?.[index]?.issueDate)}
            {field(`certifications.${index}.expirationDate`, "Expiration date", <input id={`certifications.${index}.expirationDate`} type="date" {...register(`certifications.${index}.expirationDate`)} aria-invalid={!!errors.certifications?.[index]?.expirationDate} />, errors.certifications?.[index]?.expirationDate)}
            {field(`certifications.${index}.credentialUrl`, "Credential URL", <input id={`certifications.${index}.credentialUrl`} type="url" {...register(`certifications.${index}.credentialUrl`)} aria-invalid={!!errors.certifications?.[index]?.credentialUrl} />, errors.certifications?.[index]?.credentialUrl, true)}
          </CollectionItem>)}
        </Card>

        <Card>
          <CollectionHeader title="Languages" description="Add each language and your current level." addLabel="Add language" onAdd={() => languages.append({ name: "", level: "INTERMEDIATE" })} />
          {!languages.fields.length && <EmptyCollection>No languages added yet.</EmptyCollection>}
          {languages.fields.map((item, index) => <CollectionItem key={item.id} title={`Language ${index + 1}`} onRemove={() => languages.remove(index)}>
            {field(`languages.${index}.name`, "Language *", <input id={`languages.${index}.name`} {...register(`languages.${index}.name`)} aria-invalid={!!errors.languages?.[index]?.name} />, errors.languages?.[index]?.name)}
            {field(`languages.${index}.level`, "Level *", <select id={`languages.${index}.level`} {...register(`languages.${index}.level`)}>{languageLevels.map((value) => <option key={value} value={value}>{labels[value]}</option>)}</select>)}
          </CollectionItem>)}
        </Card>

        <Card>
          <h2>Job preferences</h2>
          <p className="muted">Empty preferences mean you are open to any option.</p>
          <CollectionHeader title="Preferred job titles" description="Roles you would like to explore." addLabel="Add title" onAdd={() => titles.append({ value: "" })} />
          {!titles.fields.length && <EmptyCollection>No preferred titles selected.</EmptyCollection>}
          {titles.fields.map((item, index) => <CollectionItem key={item.id} title={`Preferred title ${index + 1}`} onRemove={() => titles.remove(index)}>
            {field(`preferredJobTitles.${index}.value`, "Job title *", <input id={`preferredJobTitles.${index}.value`} {...register(`preferredJobTitles.${index}.value`)} aria-invalid={!!errors.preferredJobTitles?.[index]?.value} />, errors.preferredJobTitles?.[index]?.value, true)}
          </CollectionItem>)}
          <CollectionHeader title="Preferred locations" description="Use a country code; leave city empty for anywhere in that country." addLabel="Add location" onAdd={() => locations.append({ city: "", country: "" })} />
          {!locations.fields.length && <EmptyCollection>No location preference selected.</EmptyCollection>}
          {locations.fields.map((item, index) => <CollectionItem key={item.id} title={`Preferred location ${index + 1}`} onRemove={() => locations.remove(index)}>
            {field(`preferredLocations.${index}.city`, "City", <input id={`preferredLocations.${index}.city`} {...register(`preferredLocations.${index}.city`)} aria-invalid={!!errors.preferredLocations?.[index]?.city} />, errors.preferredLocations?.[index]?.city)}
            {field(`preferredLocations.${index}.country`, "Country code *", <input id={`preferredLocations.${index}.country`} maxLength={2} placeholder="MA" {...register(`preferredLocations.${index}.country`)} aria-invalid={!!errors.preferredLocations?.[index]?.country} />, errors.preferredLocations?.[index]?.country)}
          </CollectionItem>)}
          <div className="preference-grid">
            <fieldset><legend>Preferred work modes</legend>{(["ONSITE", "REMOTE", "HYBRID"] as const).map((value) => <label className="check-option" key={value}><input type="checkbox" value={value} {...register("preferredWorkModes")} />{labels[value]}</label>)}</fieldset>
            <fieldset><legend>Preferred contract types</legend>{(["FULL_TIME", "PART_TIME", "CONTRACT", "INTERNSHIP", "TEMPORARY"] as const).map((value) => <label className="check-option" key={value}><input type="checkbox" value={value} {...register("preferredContractTypes")} />{labels[value]}</label>)}</fieldset>
          </div>
        </Card>

        <div className="form-actions sticky-actions">
          <Button type="button" variant="secondary" onClick={() => isDirty ? setDiscarding(true) : navigate("/candidate/profile")}>Cancel</Button>
          <Button type="submit" disabled={isSubmitting}>{analysis ? "Confirm reviewed profile" : "Save profile"}</Button>
        </div>
      </form>
      {discarding && <Modal title="Discard unsaved changes?" confirm="Discard changes" onClose={() => setDiscarding(false)} onConfirm={() => navigate("/candidate/profile")}>Your edits will not be saved.</Modal>}
    </>
  );
}

function DetailList({ children }: { children: ReactNode }) {
  return <div className="profile-detail-list">{children}</div>;
}

export function CandidateProfileScreen({ edit = false, analysis = false }: { edit?: boolean; analysis?: boolean }) {
  const { profile } = useDemo();
  if (edit || analysis) return <ProfileEditor analysis={analysis} />;
  return (
    <>
      <PageHeader title="My profile" subtitle="The experience behind your next opportunity." action={<ActionLink to="/candidate/profile/edit">Edit profile</ActionLink>} />
      <Card className="profile-intro">
        <span className="avatar large">{profile.firstName[0]}{profile.lastName[0]}</span>
        <div><h2>{profile.name}</h2><p>{profile.title || "No professional headline yet"}</p><span className="muted"><MapPin size={14} />{profile.city && profile.country ? `${profile.city}, ${profile.country}` : "Location not added"}</span></div>
        <Badge>{labels[profile.visibility]}</Badge>
      </Card>
      <div className="detail-grid">
        <div className="stack">
          <Card><h2>About me</h2>{profile.summary ? <p>{profile.summary}</p> : <Empty title="No summary yet" description="Add a short professional summary to introduce your experience." />}<h3>Skills</h3>{profile.skills.length ? <Skills items={profile.skills.map((skill) => skill.name)} /> : <Empty title="No skills yet" description="Add skills to show your strengths." />}</Card>
          <Card><h2>Experience</h2>{profile.experiences.length ? <DetailList>{profile.experiences.map((item, index) => <article key={`${item.companyName}-${index}`}><h3>{item.jobTitle}</h3><p>{item.companyName} · {item.startDate} – {item.current ? "Present" : item.endDate}</p>{item.description && <p className="muted">{item.description}</p>}</article>)}</DetailList> : <Empty title="No experience yet" description="Add a role when you are ready." />}</Card>
          <Card><h2>Education</h2>{profile.education.length ? <DetailList>{profile.education.map((item, index) => <article key={`${item.institution}-${index}`}><h3>{item.degree}</h3><p>{item.institution}{item.fieldOfStudy ? ` · ${item.fieldOfStudy}` : ""}</p><p className="muted">{item.startDate || "Date not added"}{item.endDate ? ` – ${item.endDate}` : ""}</p></article>)}</DetailList> : <Empty title="No education yet" description="Add education to complete your professional story." />}</Card>
          <Card><h2>Certifications</h2>{profile.certifications.length ? <DetailList>{profile.certifications.map((item, index) => <article key={`${item.name}-${index}`}><h3>{item.name}</h3><p>{item.issuer || "Issuer not added"}{item.issueDate ? ` · ${item.issueDate}` : ""}</p></article>)}</DetailList> : <Empty title="No certifications yet" description="You can add professional credentials at any time." />}</Card>
        </div>
        <aside className="stack">
          <Card><h3>Contact details</h3><p>{profile.email}</p><p>{profile.phone || "No phone number added"}</p><h3>Languages</h3>{profile.languages.length ? profile.languages.map((item) => <span className="profile-line" key={item.name}>{item.name} — {labels[item.level]}</span>) : <span className="muted">No languages added</span>}</Card>
          <Card><h3>Open to what’s next</h3><strong>Preferred roles</strong><p>{profile.preferredJobTitles.map((item) => item.value).join(", ") || "Any role"}</p><strong>Locations</strong><p>{profile.preferredLocations.map((item) => item.city ? `${item.city}, ${item.country}` : item.country).join(", ") || "Any location"}</p><strong>Work modes</strong><p>{profile.preferredWorkModes.map((item) => labels[item]).join(", ") || "Any work mode"}</p><strong>Contract types</strong><p>{profile.preferredContractTypes.map((item) => labels[item]).join(", ") || "Any contract type"}</p><ActionLink secondary to="/candidate/cvs">Manage my CVs</ActionLink></Card>
        </aside>
      </div>
    </>
  );
}
