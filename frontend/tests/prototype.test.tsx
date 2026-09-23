import { describe, expect, it } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import { isRole } from "../src/auth";
import { sessionFor } from "./auth-fixtures";

function open(path = "/candidate/dashboard") {
  const role = path.split("/")[1];
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={isRole(role) ? sessionFor(role) : null} />
    </MemoryRouter>,
  );
}
const paths = [
  "/sign-in",
  "/register",
  "/verify",
  "/forgot-password",
  "/reset-password",
  "/candidate/dashboard",
  "/candidate/profile",
  "/candidate/profile/edit",
  "/candidate/cvs",
  "/candidate/cvs/upload",
  "/candidate/cvs/1",
  "/candidate/cvs/1/analysis",
  "/candidate/jobs",
  "/candidate/recommended",
  "/candidate/favorites",
  "/candidate/jobs/1",
  "/candidate/jobs/1/apply",
  "/candidate/applications",
  "/candidate/applications/1",
  "/candidate/interviews",
  "/candidate/interviews/1",
  "/candidate/notifications",
  "/candidate/settings",
  ...["recruiter", "company-admin"].flatMap((role) =>
    [
      "dashboard",
      "company",
      "company/new",
      "company/edit",
      "jobs",
      "jobs/new",
      "jobs/1",
      "jobs/1/edit",
      "jobs/1/matches",
      "jobs/1/matches/1",
      "applications",
      "applications/1",
      "applications/1/schedule",
      "interviews",
      "interviews/1",
      "interviews/1/edit",
      "notifications",
      "settings",
    ]
      .filter(
        (path) =>
          role !== "recruiter" ||
          !["company/new", "company/edit"].includes(path),
      )
      .map((path) => `/${role}/${path}`),
  ),
  "/company-admin/members",
  "/company-admin/members/invite",
  "/company-admin/members/1",
  ...[
    "dashboard",
    "users",
    "users/1",
    "companies",
    "companies/1",
    "jobs",
    "jobs/1",
    "notifications",
    "settings",
  ].map((path) => `/admin/${path}`),
];
describe("screen inventory", () => {
  it.each(paths)("renders %s with a meaningful heading", (path) => {
    open(path);
    expect(screen.getAllByRole("heading", { level: 1 }).length).toBeGreaterThan(
      0,
    );
    expect(
      screen.queryByText("This page is unavailable"),
    ).not.toBeInTheDocument();
  });
  it("handles unknown and missing records safely", () => {
    open("/candidate/jobs/missing");
    expect(screen.getByText("Job unavailable")).toBeVisible();
  });
});
describe("candidate prototype journeys", () => {
  it("navigates to matches and saves a job across screens", async () => {
    const user = userEvent.setup();
    open();
    await user.click(screen.getByRole("link", { name: "Explore my matches" }));
    expect(
      screen.getByRole("heading", { name: "Recommended for you" }),
    ).toBeVisible();
    await user.click(
      screen.getByRole("button", { name: "Save Full Stack Developer" }),
    );
    await user.click(screen.getAllByRole("link", { name: "Saved jobs" })[0]);
    expect(
      screen.getByRole("heading", { name: "Full Stack Developer" }),
    ).toBeVisible();
  });
  it("filters jobs and recovers from an empty search", async () => {
    const user = userEvent.setup();
    open("/candidate/jobs");
    await user.type(
      screen.getByRole("textbox", {
        name: "Search job title, company, or skill",
      }),
      "no-such-role",
    );
    expect(screen.getByText("No results found")).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Clear filters" }));
    expect(
      screen.getByRole("heading", { name: "Backend Java Developer" }),
    ).toBeVisible();
  });
  it("submits a sample application and confirms withdrawal", async () => {
    const user = userEvent.setup();
    open("/candidate/jobs/3/apply");
    await user.click(
      screen.getByRole("button", { name: "Submit demo application" }),
    );
    expect(
      await screen.findByRole("heading", { name: "Python Data Analyst" }),
    ).toBeVisible();
    await user.click(
      screen.getByRole("button", { name: "Withdraw application" }),
    );
    const dialog = screen.getByRole("dialog");
    await user.click(within(dialog).getByRole("button", { name: "Cancel" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    await user.click(
      screen.getByRole("button", { name: "Withdraw application" }),
    );
    await user.click(
      within(screen.getByRole("dialog")).getByRole("button", {
        name: "Withdraw application",
      }),
    );
    expect(screen.getAllByText("Withdrawn").length).toBeGreaterThan(0);
  });
  it("validates a local CV then displays all analysis states", async () => {
    const user = userEvent.setup({ applyAccept: false });
    open("/candidate/cvs/upload");
    const input = screen.getByLabelText("Choose CV file");
    await user.upload(input, new File(["bad"], "resume.exe"));
    expect(screen.getByRole("alert")).toHaveTextContent("PDF or DOCX");
    await user.upload(
      input,
      new File(["sample"], "resume.pdf", { type: "application/pdf" }),
    );
    await user.click(
      screen.getByRole("button", { name: "Continue to analysis" }),
    );
    expect(
      await screen.findByRole("heading", { name: "resume.pdf" }),
    ).toBeVisible();
    await user.selectOptions(
      screen.getByLabelText("Preview analysis state"),
      "Failed",
    );
    expect(screen.getByRole("alert")).toHaveTextContent("couldn’t complete");
    await user.click(screen.getByRole("button", { name: "Retry analysis" }));
    expect(
      screen.getByText("Processing", { selector: ".badge" }),
    ).toBeVisible();
    await user.selectOptions(
      screen.getByLabelText("Preview analysis state"),
      "Completed",
    );
    await user.click(
      screen.getByRole("link", { name: "Review extracted details" }),
    );
    expect(
      screen.getByRole("heading", { name: "Review your CV analysis" }),
    ).toBeVisible();
  });
  it("preserves profile edits during navigation", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    await user.clear(screen.getByLabelText("Professional headline"));
    await user.type(
      screen.getByLabelText("Professional headline"),
      "Senior Java Developer",
    );
    await user.click(screen.getByRole("button", { name: "Save profile" }));
    expect(await screen.findByText("Senior Java Developer")).toBeVisible();
  });
  it("validates required fields and password confirmation", async () => {
    const user = userEvent.setup();
    open("/reset-password?token=demo-reset");
    await user.type(screen.getByLabelText("New password *"), "password123");
    await user.type(
      screen.getByLabelText("Confirm password *"),
      "different123",
    );
    await user.click(
      screen.getByRole("button", { name: "Save password" }),
    );
    expect(await screen.findByText("Passwords must match.")).toBeVisible();
  });
});
describe("role flows and feedback", () => {
  it("shows company membership only for authenticated company admins", () => {
    const recruiter = open("/recruiter/dashboard");
    expect(
      screen.getByRole("heading", {
        name: "Good people build great things, Sara.",
      }),
    ).toBeVisible();
    expect(
      screen.queryByRole("link", { name: "Recruiting team" }),
    ).not.toBeInTheDocument();
    recruiter.unmount();
    open("/company-admin/dashboard");
    expect(screen.getByRole("link", { name: "Recruiting team" })).toBeVisible();
  });
  it("updates a recruiter status and keeps notes out of candidate views", async () => {
    const user = userEvent.setup();
    const recruiter = open("/recruiter/applications/1");
    expect(
      screen.getByRole("heading", { name: "Private recruiter notes" }),
    ).toBeVisible();
    await user.selectOptions(
      screen.getByLabelText("Preview status"),
      "Accepted",
    );
    await user.click(screen.getByRole("button", { name: "Update status" }));
    await user.click(
      within(screen.getByRole("dialog")).getByRole("button", {
        name: "Confirm status",
      }),
    );
    recruiter.unmount();
    open("/candidate/applications/1");
    expect(
      screen.queryByText("Private recruiter notes"),
    ).not.toBeInTheDocument();
  });
  it("schedules and opens a sample interview", async () => {
    const user = userEvent.setup();
    open("/recruiter/applications/1/schedule");
    await user.click(
      screen.getByRole("button", { name: "Schedule demo interview" }),
    );
    expect(
      await screen.findByRole("heading", {
        name: "A conversation about what’s next",
      }),
    ).toBeVisible();
    expect(
      screen.getByText("Demo meeting room", { exact: false }),
    ).toBeVisible();
  });
  it("marks notifications read and shows the unread empty state", async () => {
    const user = userEvent.setup();
    open("/candidate/notifications");
    await user.click(screen.getByRole("button", { name: "Mark all as read" }));
    await user.click(screen.getByRole("checkbox", { name: "Unread only" }));
    expect(screen.getByText("You’re all caught up")).toBeVisible();
  });
  it("offers recoverable loading, empty, and error previews", async () => {
    const user = userEvent.setup();
    open();
    const state = screen.getByLabelText("Preview screen state");
    await user.selectOptions(state, "Loading");
    expect(
      screen.getByRole("status", { name: "Loading preview" }),
    ).toBeVisible();
    await user.selectOptions(state, "Error");
    await user.click(screen.getByRole("button", { name: "Retry" }));
    expect(
      screen.getByRole("heading", { name: /A new chapter/ }),
    ).toBeVisible();
  });
  it("confirms an admin decision", async () => {
    const user = userEvent.setup();
    open("/admin/companies/1");
    await user.click(screen.getByRole("button", { name: "Reject company" }));
    await user.click(
      within(screen.getByRole("dialog")).getByRole("button", {
        name: "Confirm change",
      }),
    );
    expect(screen.getByText("Rejected", { selector: ".badge" })).toBeVisible();
  });
});
