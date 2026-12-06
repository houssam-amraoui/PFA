import { useState } from "react";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";
import { formatMessage, messages } from "../src/shared/messages";
import { Button, Modal, Notice } from "../src/components/ui";

function ModalHarness() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <Button onClick={() => setOpen(true)}>Open confirmation</Button>
      {open && (
        <Modal
          title="Confirm action"
          onClose={() => setOpen(false)}
          onConfirm={() => setOpen(false)}
        >
          <p>Review this action.</p>
        </Modal>
      )}
    </>
  );
}

describe("delivery frontend audit", () => {
  it("uses structured messages with explicit interpolation", () => {
    expect(formatMessage(messages.common.page, { page: 3 })).toBe("Page 3");
    expect(
      formatMessage(messages.validation.required, { label: "Email address" }),
    ).toBe("Email address is required.");
  });

  it("allows structured notice content without invalid paragraph nesting", () => {
    render(
      <Notice>
        <div>Structured status</div>
        <Button variant="secondary">Retry action</Button>
      </Notice>,
    );
    const status = screen.getByRole("status");
    expect(status.querySelector(":scope > p")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Retry action" })).toBeVisible();
  });

  it("returns focus to the dialog trigger after closing", async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <ModalHarness />
      </MemoryRouter>,
    );
    const trigger = screen.getByRole("button", { name: "Open confirmation" });
    await user.click(trigger);
    await user.click(screen.getByRole("button", { name: messages.common.closeDialog }));
    expect(trigger).toHaveFocus();
  });
});
