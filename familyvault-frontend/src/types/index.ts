export type RoleName = 'OWNER' | 'ADMIN' | 'MEMBER' | 'VIEWER'

export type AssignableRole = 'ADMIN' | 'MEMBER' | 'VIEWER'

export type SharePermission = 'VIEW' | 'EDIT'

export interface FamilyMembership {
  familyId: string
  familyName: string
  role: RoleName
}

export interface FamilyMember {
  userId: string
  email: string
  firstName: string
  lastName: string
  role: RoleName
  joinedAt: string
}

export interface UserLookup {
  id: string
  email: string
  firstName: string
  lastName: string
}

export interface User {
  id: string
  email: string
  firstName: string
  lastName: string
  families: FamilyMembership[]
}

export interface AuthResponse {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresInMs: number
  user: User
}

export interface CategoryDef {
  id: string
  familyId?: string | null
  code: string
  label: string
  icon?: string | null
  system: boolean
  createdAt: string
}

export interface VaultItemSummary {
  id: string
  familyId: string
  createdBy: string
  title: string
  category: string
  username?: string | null
  url?: string | null
  canEdit: boolean
  canShare: boolean
  canDelete: boolean
  updatedAt: string
}

export interface VaultItem extends VaultItemSummary {
  secret: string
  notes?: string | null
  createdAt: string
}

export interface VaultGroup {
  id: string
  familyId: string
  name: string
  description?: string | null
  color?: string | null
  icon?: string | null
  restricted: boolean
  createdBy: string
  itemCount: number
  memberUserIds: string[]
  createdAt: string
  updatedAt: string
}

export interface VaultGroupMember {
  groupId: string
  userId: string
  permission: SharePermission
  assignedBy: string
  assignedAt: string
}

export interface ShareResponse {
  id: string
  vaultItemId: string
  sharedWithUserId: string
  permission: SharePermission
  sharedBy: string
  createdAt: string
}

export interface AuditLog {
  id: string
  familyId: string
  vaultItemId?: string | null
  actorUserId: string
  action: string
  details?: string | null
  createdAt: string
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}
