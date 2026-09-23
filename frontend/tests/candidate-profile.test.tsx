import { describe, expect, it } from "vitest";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/App";
import { sessionFor } from "./auth-fixtures";

function open(path = "/candidate/profile") {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App initialSession={sessionFor("candidate")} />
    </MemoryRouter>,
  );
}

describe("candidate profile prototype", () => {
  it("shows structured professional data and preferences", () => {
    open();
    expect(screen.getByRole("heading", { name: "My profile" })).toBeVisible();
    expect(screen.getByRole("heading", { name: "Experience" })).toBeVisible();
    expect(screen.getByRole("heading", { name: "Education" })).toBeVisible();
    expect(screen.getByRole("heading", { name: "Certifications" })).toBeVisible();
    expect(screen.getByText("Java")).toBeVisible();
    expect(screen.getAllByText("Backend Developer", { selector: "p" })).toHaveLength(2);
    expect(screen.getByText("Hybrid, Remote")).toBeVisible();
  });

  it("adds and removes repeatable profile entries with an empty state", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    for (const button of screen.getAllByRole("button", { name: /Remove Skill/ })) {
      await user.click(button);
    }
    expect(screen.getByText("No skills added yet. Add a skill to help describe your strengths.")).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add skill" }));
    expect(screen.getByLabelText("Skill name *")).toBeVisible();

    await user.click(screen.getByRole("button", { name: "Add experience" }));
    expect(screen.getByRole("group", { name: "Experience 2" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add education" }));
    expect(screen.getByRole("group", { name: "Education 2" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add certification" }));
    expect(screen.getByRole("group", { name: "Certification 2" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Add language" }));
    expect(screen.getByRole("group", { name: "Language 4" })).toBeVisible();
  });

  it("validates nested duplicates and preserves entered values", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    await user.click(screen.getByRole("button", { name: "Add skill" }));
    const skillNames = screen.getAllByLabelText("Skill name *");
    await user.type(skillNames.at(-1)!, "java");
    await user.click(screen.getByRole("button", { name: "Save profile" }));
    expect(await screen.findByText("Each skill can be added only once.")).toBeVisible();
    expect(skillNames.at(-1)).toHaveValue("java");
    expect(screen.getByText("Please correct the highlighted fields. Your changes are still here.")).toBeVisible();
  });

  it("warns before discarding dirty profile changes", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    await user.type(screen.getByLabelText("Professional headline"), " updated");
    expect(screen.getByText("You have unsaved changes. Save before leaving to keep your updates.")).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Cancel" }));
    const dialog = screen.getByRole("dialog", { name: "Discard unsaved changes?" });
    await user.click(within(dialog).getByRole("button", { name: "Cancel" }));
    expect(screen.getByRole("heading", { name: "Make your profile yours" })).toBeVisible();
  });

  it("saves personal details and preference choices with feedback", async () => {
    const user = userEvent.setup();
    open("/candidate/profile/edit");
    await user.clear(screen.getByLabelText("First name *"));
    await user.type(screen.getByLabelText("First name *"), "Amina");
    await user.click(screen.getByRole("checkbox", { name: "Onsite" }));
    await user.click(screen.getByRole("checkbox", { name: "Internship" }));
    await user.click(screen.getByRole("button", { name: "Save profile" }));
    expect(await screen.findByRole("heading", { name: "Amina Bennani" })).toBeVisible();
    expect(screen.getByText("Profile updated for this session.")).toBeVisible();
    expect(screen.getByText("Onsite, Remote, Hybrid")).toBeVisible();
    expect(screen.getByText("Full time, Internship")).toBeVisible();
  });
});
