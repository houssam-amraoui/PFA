import type { ApiRole, SessionView, TokenResponse } from "../src/features/auth/auth-api";
import type { Role } from "../src/shared/data";

const apiRole: Record<Role, ApiRole> = {
  candidate: "CANDIDATE",
  recruiter: "RECRUITER",
  "company-admin": "COMPANY_ADMIN",
  admin: "PLATFORM_ADMIN",
};

export function sessionFor(role: Role, overrides: Partial<SessionView> = {}): SessionView {
  const membership = role === "recruiter" || role === "company-admin"
    ? {
        id: "00000000-0000-0000-0000-000000000010",
        companyId: "00000000-0000-0000-0000-000000000020",
        role: role === "company-admin" ? "COMPANY_ADMIN" as const : "RECRUITER" as const,
        active: true,
        verificationStatus: "VERIFIED",
      }
    : null;
  const permissions = role === "company-admin"
    ? ["EDIT_COMPANY", "MANAGE_MEMBERS", "MANAGE_JOBS", "MANAGE_APPLICATIONS", "DISCOVER_CANDIDATES"]
    : role === "recruiter"
      ? ["MANAGE_JOBS", "MANAGE_APPLICATIONS", "DISCOVER_CANDIDATES"]
      : role === "admin" ? ["ADMINISTER_PLATFORM"] : [];
  return {
    user: {
      id: "00000000-0000-0000-0000-000000000001",
      firstName: role === "candidate" ? "Amine" : "Sara",
      lastName: role === "candidate" ? "Bennani" : "El Mansouri",
      email: `${role}@example.com`,
      role: apiRole[role],
      enabled: true,
      emailVerified: true,
      version: 0,
    },
    membership,
    setupRequired: false,
    permissions,
    ...overrides,
  };
}

export function tokenFor(role: Role, overrides: Partial<SessionView> = {}): TokenResponse {
  return {
    accessToken: `access-${role}`,
    tokenType: "Bearer",
    expiresIn: 600,
    session: sessionFor(role, overrides),
  };
}

export const authConfig = {
  emailVerificationEnabled: false,
  termsVersion: "2026-09",
  passwordMinCharacters: 12,
  passwordMaxUtf8Bytes: 72,
};
