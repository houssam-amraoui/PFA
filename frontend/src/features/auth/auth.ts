import { z } from "zod";
import { roles, type Role } from "../../shared/data";
import type { ApiRole, AuthConfig, SessionView } from "./auth-api";

export const emailRule = z
  .string()
  .trim()
  .email("Enter a valid email address.")
  .max(254, "Use at most 254 characters.");
export const requiredPassword = z.string().min(1, "Password is required.");
export const passwordRule = (config?: AuthConfig) => {
  const minimum = config?.passwordMinCharacters ?? 12;
  const maximumBytes = config?.passwordMaxUtf8Bytes ?? 72;
  return z
    .string()
    .refine(
      (value) => Array.from(value).length >= minimum,
      `Use at least ${minimum} characters.`,
    )
    .refine(
      (value) => new TextEncoder().encode(value).length <= maximumBytes,
      `Use at most ${maximumBytes} UTF-8 bytes.`,
    );
};
export const nameRule = z
  .string()
  .trim()
  .min(1, "Enter your name.")
  .max(100, "Use at most 100 characters.");
export const isRole = (value: string): value is Role =>
  Object.hasOwn(roles, value);

const routeRoles: Record<ApiRole, Role> = {
    CANDIDATE: "candidate",
    RECRUITER: "recruiter",
    COMPANY_ADMIN: "company-admin",
    PLATFORM_ADMIN: "admin",
  };

export const routeRole = (role: ApiRole): Role => routeRoles[role];

export const sessionDestination = (session: SessionView) => {
  const role = routeRole(session.user.role);
  return session.setupRequired && role === "company-admin"
    ? "/company-admin/company/new"
    : `/${role}/dashboard`;
};

export function signInDestination(state: unknown, role: Role) {
  const parsed = z.object({ returnTo: z.string() }).safeParse(state);
  const path = parsed.success ? parsed.data.returnTo : "";
  // Only a local path inside this role's workspace can be resumed.
  if (path.startsWith(`/${role}/`) && !/[\\\r\n]/.test(path)) {
    const url = new URL(path, "https://prototype.invalid");
    if (
      url.origin === "https://prototype.invalid" &&
      url.pathname.startsWith(`/${role}/`)
    )
      return path;
  }
  return `/${role}/dashboard`;
}
