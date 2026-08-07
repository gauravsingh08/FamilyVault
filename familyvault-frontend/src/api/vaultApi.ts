import { apiRequest } from './client'
import type {
  AuditLog,
  PageResponse,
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
}

export interface UpdateVaultItemPayload {
  title: string
  category: string
  username?: string
  secret: string
  notes?: string
  url?: string
}

export const vaultApi = {
  list(familyId: string, q?: string, category?: string, groupId?: string) {
    const params = new URLSearchParams({ familyId })
    if (q) params.set('q', q)
    if (category) params.set('category', category)
    if (groupId) params.set('groupId', groupId)
    return apiRequest<VaultItemSummary[]>(`/api/vault/items?${params.toString()}`)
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
