import type { ApiRole, SessionView, TokenResponse } from "../src/auth-api";
import type { Role } from "../src/data";

const apiRole: Record<Role, ApiRole> = {
  candidate: "CANDIDATE",
  recruiter: "RECRUITER",
  "company-admin": "COMPANY_ADMIN",
  admin: "PLATFORM_ADMIN",
};

export function sessionFor(role: Role, overrides: Partial<SessionView> = {}): SessionView {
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
    membership: null,
    setupRequired: false,
    permissions: [],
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
