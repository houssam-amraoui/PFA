export type ApiRole =
  | "CANDIDATE"
  | "RECRUITER"
  | "COMPANY_ADMIN"
  | "PLATFORM_ADMIN";

export type UserIdentity = {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  role: ApiRole;
  enabled: boolean;
  emailVerified: boolean;
  version: number;
};

export type MembershipContext = {
  id: string;
  companyId: string;
  role: "RECRUITER" | "COMPANY_ADMIN";
  active: boolean;
  verificationStatus: string;
};

export type SessionView = {
  user: UserIdentity;
  membership: MembershipContext | null;
  setupRequired: boolean;
  permissions: string[];
};

export type TokenResponse = {
  accessToken: string;
  tokenType: "Bearer";
  expiresIn: number;
  session: SessionView;
};

export type AuthConfig = {
  emailVerificationEnabled: boolean;
  termsVersion: string;
  passwordMinCharacters: number;
  passwordMaxUtf8Bytes: number;
};

export type FieldError = { field: string; code: string; message: string };
export type ApiProblem = {
  status?: number;
  code?: string;
  detail?: string;
  fieldErrors?: FieldError[];
};

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly fieldErrors: FieldError[] = [],
    readonly retryAfterSeconds?: number,
  ) {
    super(message);
  }
}

const apiBase = (import.meta.env.VITE_API_BASE_URL ?? "/api/v1").replace(
  /\/$/,
  "",
);
let accessToken: string | null = null;
let refreshPromise: Promise<TokenResponse> | null = null;
let csrfPromise: Promise<{ token: string; headerName: string }> | null = null;
let authLost: (() => void) | null = null;

export function setAuthLostHandler(handler: (() => void) | null) {
  authLost = handler;
}

export function setAccessToken(token: string | null) {
  accessToken = token;
}

async function responseError(response: Response) {
  let problem: ApiProblem = {};
  try {
    problem = (await response.json()) as ApiProblem;
  } catch {
    // Non-JSON infrastructure failures still become a safe client error.
  }
  const retryAfter = Number(response.headers.get("Retry-After"));
  return new ApiError(
    response.status,
    problem.code ?? "REQUEST_FAILED",
    problem.detail ?? "The request could not be completed. Please try again.",
    problem.fieldErrors ?? [],
    Number.isFinite(retryAfter) ? retryAfter : undefined,
  );
}

function xhrError(xhr: XMLHttpRequest) {
  let problem: ApiProblem = {};
  try {
    problem = typeof xhr.response === "string"
      ? (JSON.parse(xhr.response) as ApiProblem)
      : ((xhr.response ?? {}) as ApiProblem);
  } catch {
    // Non-JSON infrastructure failures still become a safe client error.
  }
  const retryAfter = Number(xhr.getResponseHeader("Retry-After"));
  return new ApiError(
    xhr.status,
    problem.code ?? "REQUEST_FAILED",
    problem.detail ?? "The request could not be completed. Please try again.",
    problem.fieldErrors ?? [],
    Number.isFinite(retryAfter) ? retryAfter : undefined,
  );
}

async function csrf() {
  csrfPromise ??= fetch(`${apiBase}/auth/csrf`, {
    credentials: "include",
    headers: { Accept: "application/json" },
  }).then(async (response) => {
    if (!response.ok) throw await responseError(response);
    return (await response.json()) as { token: string; headerName: string };
  });
  try {
    return await csrfPromise;
  } catch (error) {
    csrfPromise = null;
    throw error;
  }
}

async function rawRequest<T>(
  path: string,
  init: RequestInit = {},
  includeToken = true,
): Promise<T> {
  const method = (init.method ?? "GET").toUpperCase();
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (init.body && !headers.has("Content-Type"))
    headers.set("Content-Type", "application/json");
  if (includeToken && accessToken)
    headers.set("Authorization", `Bearer ${accessToken}`);
  if (!["GET", "HEAD", "OPTIONS"].includes(method)) {
    const antiCsrf = await csrf();
    headers.set(antiCsrf.headerName, antiCsrf.token);
  }
  const response = await fetch(`${apiBase}${path}`, {
    ...init,
    method,
    headers,
    credentials: "include",
  });
  if (!response.ok) throw await responseError(response);
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export function refreshAccessToken() {
  refreshPromise ??= rawRequest<TokenResponse>(
    "/auth/refresh",
    { method: "POST" },
    false,
  )
    .then((response) => {
      setAccessToken(response.accessToken);
      return response;
    })
    .catch((error) => {
      setAccessToken(null);
      authLost?.();
      throw error;
    })
    .finally(() => {
      refreshPromise = null;
    });
  return refreshPromise;
}

export async function apiRequest<T>(
  path: string,
  init: RequestInit = {},
): Promise<T> {
  try {
    return await rawRequest<T>(path, init);
  } catch (error) {
    const method = (init.method ?? "GET").toUpperCase();
    const retryable = ["GET", "HEAD", "OPTIONS"].includes(method);
    if (
      error instanceof ApiError &&
      error.status === 401 &&
      accessToken &&
      retryable
    ) {
      await refreshAccessToken();
      return rawRequest<T>(path, init);
    }
    throw error;
  }
}

export async function apiBlobRequest(path: string): Promise<Blob> {
  const request = async () => {
    const headers = new Headers({ Accept: "application/pdf, application/vnd.openxmlformats-officedocument.wordprocessingml.document" });
    if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);
    const response = await fetch(`${apiBase}${path}`, {
      headers,
      credentials: "include",
    });
    if (!response.ok) throw await responseError(response);
    return response.blob();
  };
  try {
    return await request();
  } catch (error) {
    if (error instanceof ApiError && error.status === 401 && accessToken) {
      await refreshAccessToken();
      return request();
    }
    throw error;
  }
}

export async function apiMultipartUpload<T>(
  path: string,
  file: File,
  onProgress: (percent: number) => void,
  signal: AbortSignal,
): Promise<T> {
  const antiCsrf = await csrf();
  if (signal.aborted) throw new DOMException("Upload cancelled", "AbortError");
  return new Promise<T>((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    const abort = () => xhr.abort();
    signal.addEventListener("abort", abort, { once: true });
    xhr.open("POST", `${apiBase}${path}`);
    xhr.withCredentials = true;
    xhr.responseType = "json";
    xhr.setRequestHeader("Accept", "application/json");
    xhr.setRequestHeader(antiCsrf.headerName, antiCsrf.token);
    if (accessToken) xhr.setRequestHeader("Authorization", `Bearer ${accessToken}`);
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable)
        onProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)));
    };
    xhr.onload = () => {
      signal.removeEventListener("abort", abort);
      if (xhr.status >= 200 && xhr.status < 300) resolve(xhr.response as T);
      else reject(xhrError(xhr));
    };
    xhr.onerror = () => {
      signal.removeEventListener("abort", abort);
      reject(new ApiError(0, "NETWORK_ERROR", "The upload could not reach the server. Please try again."));
    };
    xhr.onabort = () => {
      signal.removeEventListener("abort", abort);
      reject(new DOMException("Upload cancelled", "AbortError"));
    };
    const body = new FormData();
    body.append("file", file);
    xhr.send(body);
  });
}

export const authApi = {
  config: () => apiRequest<AuthConfig>("/auth/config"),
  me: () => apiRequest<SessionView>("/auth/me"),
  register: (request: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    accountType: "CANDIDATE" | "COMPANY";
    termsAccepted: boolean;
    termsVersion: string;
  }) =>
    rawRequest<{ userId: string; nextStep: "VERIFY_EMAIL" | "SIGN_IN" }>(
      "/auth/register",
      { method: "POST", body: JSON.stringify(request) },
      false,
    ),
  login: (email: string, password: string) =>
    rawRequest<TokenResponse>(
      "/auth/login",
      { method: "POST", body: JSON.stringify({ email, password }) },
      false,
    ).then((response) => {
      csrfPromise = null;
      return response;
    }),
  logout: () => rawRequest<void>("/auth/logout", { method: "POST" }, false),
  forgotPassword: (email: string) =>
    rawRequest<{ message: string }>(
      "/auth/forgot-password",
      { method: "POST", body: JSON.stringify({ email }) },
      false,
    ),
  resetPassword: (token: string, newPassword: string) =>
    rawRequest<void>(
      "/auth/reset-password",
      { method: "POST", body: JSON.stringify({ token, newPassword }) },
      false,
    ),
  changePassword: (currentPassword: string, newPassword: string) =>
    apiRequest<void>("/auth/change-password", {
      method: "POST",
      body: JSON.stringify({ currentPassword, newPassword }),
    }),
  verifyEmail: (token: string) =>
    rawRequest<void>(
      "/auth/verify-email",
      { method: "POST", body: JSON.stringify({ token }) },
      false,
    ),
  resendVerification: (email: string) =>
    rawRequest<{ message: string }>(
      "/auth/resend-verification",
      { method: "POST", body: JSON.stringify({ email }) },
      false,
    ),
};
