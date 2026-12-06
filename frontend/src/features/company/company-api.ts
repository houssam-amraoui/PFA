import { apiRequest, type UserIdentity } from "../auth/auth-api";

export type VerificationStatus = "PENDING" | "VERIFIED" | "REJECTED";
export type MembershipRole = "RECRUITER" | "COMPANY_ADMIN";
export type InvitationStatus = "PENDING" | "ACCEPTED" | "EXPIRED" | "REVOKED";

export type CompanyInput = {
  name: string;
  description: string | null;
  industry: string | null;
  website: string | null;
  city: string | null;
  country: string | null;
};

export type CompanyView = CompanyInput & {
  id: string;
  logoUrl: string | null;
  version: number;
  verificationStatus: VerificationStatus;
  verificationReason: string | null;
  createdAt: string;
  updatedAt: string;
  capabilities: {
    canEdit: boolean;
    canManageMembers: boolean;
    canPublish: boolean;
  };
};

export type MemberView = {
  id: string;
  companyId: string;
  user: UserIdentity;
  role: MembershipRole;
  active: boolean;
  version: number;
  createdAt: string;
  canChangeActive: boolean;
};

export type InvitationView = {
  id: string;
  companyId: string;
  email: string;
  status: InvitationStatus;
  expiresAt: string;
  createdAt: string;
};

export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

function queryString(values: Record<string, string | number | boolean | undefined>) {
  const query = new URLSearchParams();
  Object.entries(values).forEach(([key, value]) => {
    if (value !== undefined && value !== "") query.set(key, String(value));
  });
  const serialized = query.toString();
  return serialized ? `?${serialized}` : "";
}

export const companyApi = {
  create: (input: CompanyInput) =>
    apiRequest<CompanyView>("/companies", {
      method: "POST",
      body: JSON.stringify(input),
    }),
  get: (companyId: string) =>
    apiRequest<CompanyView>(`/companies/${companyId}`),
  update: (companyId: string, input: CompanyInput & { version: number }) =>
    apiRequest<CompanyView>(`/companies/${companyId}`, {
      method: "PUT",
      body: JSON.stringify(input),
    }),
  members: (
    companyId: string,
    values: {
      q?: string;
      active?: boolean;
      role?: MembershipRole;
      sort?: "createdAt,asc" | "createdAt,desc" | "lastName,asc" | "lastName,desc";
      page?: number;
      size?: number;
    },
  ) =>
    apiRequest<Page<MemberView>>(
      `/companies/${companyId}/members${queryString(values)}`,
    ),
  member: (companyId: string, memberId: string) =>
    apiRequest<MemberView>(`/companies/${companyId}/members/${memberId}`),
  updateMember: (
    companyId: string,
    memberId: string,
    input: { active: boolean; version: number },
  ) =>
    apiRequest<MemberView>(`/companies/${companyId}/members/${memberId}`, {
      method: "PATCH",
      body: JSON.stringify(input),
    }),
  invite: (companyId: string, email: string) =>
    apiRequest<InvitationView>(`/companies/${companyId}/members`, {
      method: "POST",
      body: JSON.stringify({ email }),
    }),
  invitations: (
    companyId: string,
    values: {
      q?: string;
      status?: InvitationStatus;
      sort?: "createdAt,asc" | "createdAt,desc" | "expiresAt,asc" | "expiresAt,desc";
      page?: number;
      size?: number;
    },
  ) =>
    apiRequest<Page<InvitationView>>(
      `/companies/${companyId}/invitations${queryString(values)}`,
    ),
};

export const companyQueryKey = (companyId: string) => ["company", companyId] as const;
export const membersQueryKey = (companyId: string) => ["company", companyId, "members"] as const;
export const invitationsQueryKey = (companyId: string) => ["company", companyId, "invitations"] as const;
