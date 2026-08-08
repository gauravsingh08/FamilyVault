export type RoleName = 'OWNER' | 'ADMIN' | 'MEMBER' | 'VIEWER'

export type AssignableRole = 'ADMIN' | 'MEMBER' | 'VIEWER'

export type SharePermission = 'VIEW' | 'EDIT'

export type InvitationStatus = 'PENDING' | 'ACCEPTED' | 'EXPIRED' | 'CANCELLED'

export type PasswordStrength = 'WEAK' | 'MEDIUM' | 'STRONG'

export type QrType = 'WIFI' | 'URL' | 'SECURE_SHARE'

export interface ProfileImageMeta {
  objectKey: string
  originalFileName: string
  contentType: string
  fileSize: number
  uploadedAt: string
  replaced: boolean
}

export interface ProfileImageUrl {
  url: string
  expiresAt: string
}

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
  hasProfileImage?: boolean
  families: FamilyMembership[]
}

export interface AuthResponse {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresInMs: number
  user: User
}

export interface Invitation {
  id: string
  familyId: string
  familyName: string
  invitedEmail: string
  invitedBy: string
  role: AssignableRole
  token: string
  status: InvitationStatus
  expiresAt: string
  createdAt: string
}

export interface InvitationPreview {
  id: string
  familyId: string
  familyName: string
  invitedEmail: string
  role: AssignableRole
  status: InvitationStatus
  expiresAt: string
  accountExists: boolean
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
  favorite: boolean
  expiresAt?: string | null
  remindBeforeDays?: number | null
  updatedAt: string
}

export interface VaultItem extends VaultItemSummary {
  secret: string
  notes?: string | null
  deleted: boolean
  deletedAt?: string | null
  createdAt: string
}

export interface PasswordHistoryEntry {
  id: string
  credentialId: string
  changedBy: string
  changedAt: string
}

export interface HealthItem {
  id: string
  title: string
  category: string
  strength: PasswordStrength
  recommendation: string
}

export interface DuplicateGroup {
  recommendation: string
  items: HealthItem[]
}

export interface PasswordHealth {
  weakCount: number
  mediumCount: number
  strongCount: number
  duplicateCount: number
  reusedCount: number
  weakPasswords: HealthItem[]
  mediumPasswords: HealthItem[]
  strongPasswords: HealthItem[]
  duplicatePasswords: DuplicateGroup[]
  reusedPasswords: DuplicateGroup[]
}

export interface QrToken {
  id: string
  vaultItemId: string
  qrType: QrType
  token: string
  payload: string
  expiresAt: string
  maxUses?: number | null
  useCount: number
  revoked: boolean
  createdAt: string
}

export interface QrRedeem {
  vaultItemId: string
  title: string
  username?: string | null
  secret: string
  url?: string | null
  qrType: QrType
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
