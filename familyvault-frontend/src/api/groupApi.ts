import { apiRequest } from './client'
import type { SharePermission, VaultGroup, VaultGroupMember } from '../types'

export interface CreateGroupPayload {
  familyId: string
  name: string
  description?: string
  color?: string
  icon?: string
  restricted?: boolean
}

export interface UpdateGroupPayload {
  name: string
  description?: string
  color?: string
  icon?: string
  restricted?: boolean
}

export const groupApi = {
  list(familyId: string) {
    const params = new URLSearchParams({ familyId })
    return apiRequest<VaultGroup[]>(`/api/vault/groups?${params.toString()}`)
  },
  get(id: string) {
    return apiRequest<VaultGroup>(`/api/vault/groups/${id}`)
  },
  create(payload: CreateGroupPayload) {
    return apiRequest<VaultGroup>('/api/vault/groups', { method: 'POST', body: payload })
  },
  update(id: string, payload: UpdateGroupPayload) {
    return apiRequest<VaultGroup>(`/api/vault/groups/${id}`, { method: 'PUT', body: payload })
  },
  remove(id: string) {
    return apiRequest<void>(`/api/vault/groups/${id}`, { method: 'DELETE' })
  },
  listItemIds(id: string) {
    return apiRequest<string[]>(`/api/vault/groups/${id}/items`)
  },
  addItem(groupId: string, itemId: string) {
    return apiRequest<void>(`/api/vault/groups/${groupId}/items/${itemId}`, { method: 'POST' })
  },
  removeItem(groupId: string, itemId: string) {
    return apiRequest<void>(`/api/vault/groups/${groupId}/items/${itemId}`, { method: 'DELETE' })
  },
  listMembers(groupId: string) {
    return apiRequest<VaultGroupMember[]>(`/api/vault/groups/${groupId}/members`)
  },
  assignMember(groupId: string, userId: string, permission: SharePermission) {
    return apiRequest<VaultGroupMember>(`/api/vault/groups/${groupId}/members`, {
      method: 'POST',
      body: { userId, permission },
    })
  },
  unassignMember(groupId: string, userId: string) {
    return apiRequest<void>(`/api/vault/groups/${groupId}/members/${userId}`, { method: 'DELETE' })
  },
  listForItem(itemId: string) {
    return apiRequest<VaultGroup[]>(`/api/vault/items/${itemId}/groups`)
  },
}
