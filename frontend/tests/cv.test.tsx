import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../src/app/App";
import type { CvView } from "../src/features/cv/cv-api";
import { authConfig, sessionFor } from "./auth-fixtures";

const profile = { id: "profile-1", version: 4, primaryCvId: "1" };
const capabilities = { canDownload: true, canSetPrimary: true, canReanalyze: false, canDelete: true, deleteBlockedReason: null };
const initialCvs: CvView[] = [
  {
    id: "1", version: 2, originalFilename: "Amine_Bennani_CV.pdf", mimeType: "application/pdf",
    sizeBytes: 253_952, uploadedAt: "2026-09-20T10:30:00Z", primary: true, deletionState: "ACTIVE",
    lastCompletedAnalysisId: "analysis-1",
    latestAnalysis: { id: "analysis-1", attempt: 1, status: "COMPLETED", createdAt: "2026-09-20T10:31:00Z", startedAt: null, completedAt: "2026-09-20T10:32:00Z" },
    capabilities: { ...capabilities, canSetPrimary: false },
  },
  {
    id: "2", version: 0, originalFilename: "Amine_Bennani_2025.docx",
    mimeType: "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    sizeBytes: 188_416, uploadedAt: "2026-09-18T14:15:00Z", primary: false, deletionState: "ACTIVE",
    latestAnalysis: null, lastCompletedAnalysisId: null, capabilities,
  },
];

let cvs: CvView[];
let requests: { method: string; url: string; body?: string }[];
let holdUpload: boolean;

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

class UploadXhr {
  status = 0;
  response: unknown = null;
  responseType: XMLHttpRequestResponseType = "";
  withCredentials = false;
  upload = { onprogress: null as ((event: ProgressEvent) => void) | null };
  onload: (() => void) | null = null;
  onerror: (() => void) | null = null;
  onabort: (() => void) | null = null;
  private aborted = false;
  private url = "";
  open(_method: string, url: string) { this.url = url; }
  setRequestHeader() {}
  getResponseHeader() { return null; }
  send() {
    requests.push({ method: "POST", url: this.url });
    this.upload.onprogress?.({ lengthComputable: true, loaded: 50, total: 100 } as ProgressEvent);
    if (holdUpload) return;
    window.setTimeout(() => {
      if (this.aborted) return;
      const uploaded: CvView = { ...cvs[1], id: "3", originalFilename: "new.pdf", version: 0 };
      cvs.push(uploaded);
      this.status = 201;
      this.response = uploaded;
      this.onload?.();
    }, 50);
  }
  abort() { this.aborted = true; this.onabort?.(); }
}

function open(path: string) {
  return render(<MemoryRouter initialEntries={[path]}><App initialSession={sessionFor("candidate")} /></MemoryRouter>);
}

beforeEach(() => {
  cvs = structuredClone(initialCvs);
  requests = [];
  holdUpload = false;
  vi.stubGlobal("XMLHttpRequest", UploadXhr);
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    const method = (init?.method ?? "GET").toUpperCase();
    requests.push({ method, url, body: typeof init?.body === "string" ? init.body : undefined });
    if (url.endsWith("/auth/config")) return json(authConfig);
    if (url.endsWith("/auth/csrf")) return json({ token: "csrf", headerName: "X-CSRF-TOKEN" });
    if (url.endsWith("/candidates/me") && method === "GET") return json(profile);
    if (url.includes("/cvs/upload-policy")) return json({ maxBytes: 10 * 1024 * 1024, acceptedMimeTypes: ["application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"], acceptedExtensions: [".pdf", ".docx"] });
    if (/\/cvs\?/.test(url)) return json({ items: cvs, page: 0, size: 20, totalElements: cvs.length, totalPages: cvs.length ? 1 : 0 });
    const primary = url.match(/\/cvs\/(\w+)\/primary$/);
    if (primary && method === "PATCH") {
      const selected = cvs.find((cv) => cv.id === primary[1])!;
      expect(JSON.parse(String(init?.body))).toEqual({ primary: true, version: selected.version, profileVersion: 4 });
      cvs = cvs.map((cv) => ({ ...cv, primary: cv.id === selected.id, capabilities: { ...cv.capabilities, canSetPrimary: cv.id !== selected.id } }));
      return json({ cv: cvs.find((cv) => cv.id === selected.id), profileVersion: 5 });
    }
    const download = url.match(/\/cvs\/(\w+)\/download$/);
    if (download) return new Response(new Blob(["document"]), { status: 200, headers: { "Content-Type": "application/pdf" } });
    const record = url.match(/\/cvs\/(\w+)(?:\?version=\d+)?$/);
    if (record && method === "DELETE") {
      if (record[1] === "1") return json({ status: 409, code: "CV_RETAINED_BY_APPLICATION", detail: "Retained." }, 409);
      cvs = cvs.filter((cv) => cv.id !== record[1]);
      return json({ id: record[1], deletionState: "PENDING" }, 202);
    }
    if (record && method === "GET") {
      const cv = cvs.find((item) => item.id === record[1]);
      return cv ? json(cv) : json({ code: "NOT_FOUND" }, 404);
    }
    throw new Error(`Unexpected request: ${method} ${url}`);
  }));
});

describe("candidate CV integration", () => {
  it("loads primary and analysis metadata from the CV collection", async () => {
    open("/candidate/cvs");
    expect(await screen.findByText("Primary", { selector: ".badge" })).toBeVisible();
    expect(screen.getByText("Completed", { selector: ".badge" })).toBeVisible();
    expect(screen.getByText("Pending", { selector: ".badge" })).toBeVisible();
    expect(screen.getByText(/PDF · 248 KB · Added 20 Sept 2026/)).toBeVisible();
    expect(screen.getByText(/DOCX · 184 KB · Added 18 Sept 2026/)).toBeVisible();
  });

  it("uses upload policy validation and reports real upload progress", async () => {
    const user = userEvent.setup({ applyAccept: false });
    open("/candidate/cvs/upload");
    const input = await screen.findByLabelText("Choose CV file");
    await waitFor(() => expect(input).toBeEnabled());
    await user.upload(input, new File([], "empty.pdf", { type: "application/pdf" }));
    expect(screen.getByRole("alert")).toHaveTextContent("non-empty");
    await user.upload(input, new File(["data"], "resume.txt", { type: "text/plain" }));
    expect(screen.getByRole("alert")).toHaveTextContent("PDF or DOCX");
    const oversized = new File(["data"], "large.pdf", { type: "application/pdf" });
    Object.defineProperty(oversized, "size", { value: 10 * 1024 * 1024 + 1 });
    await user.upload(input, oversized);
    expect(screen.getByRole("alert")).toHaveTextContent("larger than 10.0 MB");
    await user.upload(input, new File(["%PDF"], "new.pdf", { type: "application/pdf" }));
    await user.click(screen.getByRole("button", { name: "Upload CV" }));
    expect(await screen.findByRole("progressbar", { name: "CV upload progress" })).toHaveValue(50);
    expect(await screen.findByRole("heading", { name: "new.pdf" })).toBeVisible();
  });

  it("cancels an in-flight multipart upload", async () => {
    holdUpload = true;
    const user = userEvent.setup();
    open("/candidate/cvs/upload");
    const input = await screen.findByLabelText("Choose CV file");
    await waitFor(() => expect(input).toBeEnabled());
    await user.upload(input, new File(["%PDF"], "new.pdf", { type: "application/pdf" }));
    await user.click(screen.getByRole("button", { name: "Upload CV" }));
    await user.click(screen.getByRole("button", { name: "Cancel upload" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Upload cancelled");
  });

  it("loads detail metadata and submits both optimistic versions for primary selection", async () => {
    const user = userEvent.setup();
    open("/candidate/cvs/2");
    expect(await screen.findByText("DOCX", { selector: "dd" })).toBeVisible();
    expect(screen.getByText("184 KB", { selector: "dd" })).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Set as primary" }));
    expect(await screen.findByRole("button", { name: "Primary CV" })).toBeDisabled();
    expect(screen.getByText("Primary CV updated.")).toBeVisible();
  });

  it("downloads through the authenticated endpoint", async () => {
    const user = userEvent.setup();
    vi.stubGlobal("URL", { ...URL, createObjectURL: vi.fn(() => "blob:test"), revokeObjectURL: vi.fn() });
    vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => undefined);
    open("/candidate/cvs/1");
    await screen.findByText("PDF", { selector: "dd" });
    await user.click(screen.getByRole("button", { name: "Download CV" }));
    expect(await screen.findByText("CV download started.")).toBeVisible();
    expect(requests.some((request) => request.url.endsWith("/cvs/1/download"))).toBe(true);
  });

  it("keeps retained CVs and removes eligible CVs after confirmed deletion", async () => {
    const user = userEvent.setup();
    open("/candidate/cvs");
    await screen.findByText("Amine_Bennani_CV.pdf");
    await user.click(screen.getAllByRole("button", { name: "Delete" })[0]);
    await user.click(within(screen.getByRole("dialog", { name: "Delete this CV?" })).getByRole("button", { name: "Delete CV" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("retained by an application");
    expect(screen.getByText("Amine_Bennani_CV.pdf")).toBeVisible();
    await user.click(screen.getAllByRole("button", { name: "Delete" })[1]);
    await user.click(within(screen.getByRole("dialog", { name: "Delete this CV?" })).getByRole("button", { name: "Delete CV" }));
    await waitFor(() => expect(screen.queryByText("Amine_Bennani_2025.docx")).not.toBeInTheDocument());
  });
});
