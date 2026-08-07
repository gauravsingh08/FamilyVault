import { apiRequest } from './client'
import type {
  AuditLog,
  PageResponse,
  PasswordHealth,
  PasswordHistoryEntry,
  QrRedeem,
  QrToken,
  QrType,
  SharePermission,
  ShareResponse,
  VaultItem,
  VaultItemSummary,
} from '../types'

export interface VaultItemPayload {
  familyId: string
  title: string
  category: string
  username?: string
  secret: string
  notes?: string
  url?: string
  expiresAt?: string | null
  remindBeforeDays?: number | null
}

export interface UpdateVaultItemPayload {
  title: string
  category: string
  username?: string
  secret: string
  notes?: string
  url?: string
  expiresAt?: string | null
  remindBeforeDays?: number | null
}

export const vaultApi = {
  list(familyId: string, q?: string, category?: string, groupId?: string, favoritesOnly?: boolean) {
    const params = new URLSearchParams({ familyId })
    if (q) params.set('q', q)
    if (category) params.set('category', category)
    if (groupId) params.set('groupId', groupId)
    if (favoritesOnly) params.set('favoritesOnly', 'true')
    return apiRequest<VaultItemSummary[]>(`/api/vault/items?${params.toString()}`)
  },
  listTrash(familyId: string) {
    const params = new URLSearchParams({ familyId })
    return apiRequest<VaultItemSummary[]>(`/api/vault/items/trash?${params.toString()}`)
  },
  passwordHealth(familyId: string) {
    const params = new URLSearchParams({ familyId })
    return apiRequest<PasswordHealth>(`/api/vault/items/health?${params.toString()}`)
  },
  get(id: string) {
    return apiRequest<VaultItem>(`/api/vault/items/${id}`)
  },
  create(payload: VaultItemPayload) {
    return apiRequest<VaultItem>('/api/vault/items', { method: 'POST', body: payload })
  },
  update(id: string, payload: UpdateVaultItemPayload) {
    return apiRequest<VaultItem>(`/api/vault/items/${id}`, { method: 'PUT', body: payload })
  },
  remove(id: string) {
    return apiRequest<void>(`/api/vault/items/${id}`, { method: 'DELETE' })
  },
  restore(id: string) {
    return apiRequest<VaultItem>(`/api/vault/items/${id}/restore`, { method: 'POST' })
  },
  permanentDelete(id: string) {
    return apiRequest<void>(`/api/vault/items/${id}/permanent`, { method: 'DELETE' })
  },
  toggleFavorite(id: string) {
    return apiRequest<VaultItem>(`/api/vault/items/${id}/favorite`, { method: 'POST' })
  },
  history(id: string) {
    return apiRequest<PasswordHistoryEntry[]>(`/api/vault/items/${id}/history`)
  },
  restorePassword(id: string, historyId: string) {
    return apiRequest<VaultItem>(`/api/vault/items/${id}/history/${historyId}/restore`, {
      method: 'POST',
    })
  },
  updateExpiry(id: string, expiresAt: string | null, remindBeforeDays: number | null) {
    return apiRequest<VaultItem>(`/api/vault/items/${id}/expiry`, {
      method: 'PUT',
      body: { expiresAt, remindBeforeDays },
    })
  },
  listQr(id: string) {
    return apiRequest<QrToken[]>(`/api/vault/items/${id}/qr`)
  },
  generateQr(id: string, qrType: QrType, expiresInDays?: number, maxUses?: number) {
    return apiRequest<QrToken>(`/api/vault/items/${id}/qr`, {
      method: 'POST',
      body: { qrType, expiresInDays, maxUses },
    })
  },
  revokeQr(id: string, qrId: string) {
    return apiRequest<QrToken>(`/api/vault/items/${id}/qr/${qrId}/revoke`, { method: 'POST' })
  },
  regenerateQr(id: string, qrId: string) {
    return apiRequest<QrToken>(`/api/vault/items/${id}/qr/${qrId}/regenerate`, { method: 'POST' })
  },
  redeemQr(token: string) {
    return apiRequest<QrRedeem>(`/api/vault/qr/${token}`, { skipAuth: true })
  },
  listShares(id: string) {
    return apiRequest<ShareResponse[]>(`/api/vault/items/${id}/shares`)
  },
  share(id: string, userId: string, permission: SharePermission) {
    return apiRequest<ShareResponse>(`/api/vault/items/${id}/shares`, {
      method: 'POST',
      body: { userId, permission },
    })
  },
  unshare(id: string, userId: string) {
    return apiRequest<void>(`/api/vault/items/${id}/shares/${userId}`, { method: 'DELETE' })
  },
  audit(familyId: string, page = 0, size = 20) {
    const params = new URLSearchParams({
      familyId,
      page: String(page),
      size: String(size),
    })
    return apiRequest<PageResponse<AuditLog>>(`/api/vault/audit?${params.toString()}`)
  },
}
