import { apiRequest } from './client'
import type { AssignableRole, FamilyMember, UserLookup } from '../types'

export interface FamilyListItem {
  id: string
  name: string
  role: string
  createdAt: string
}

export const familyApi = {
  listMine() {
    return apiRequest<FamilyListItem[]>('/api/auth/families')
  },
  create(name: string) {
    return apiRequest<FamilyListItem>('/api/auth/families', {
      method: 'POST',
      body: { name },
    })
  },
  listMembers(familyId: string) {
    return apiRequest<FamilyMember[]>(`/api/auth/families/${familyId}/members`)
  },
  lookup(familyId: string, params: { email?: string; userId?: string }) {
    const search = new URLSearchParams()
    if (params.email) search.set('email', params.email)
    if (params.userId) search.set('userId', params.userId)
    return apiRequest<UserLookup>(
      `/api/auth/families/${familyId}/members/lookup?${search.toString()}`,
    )
  },
  addMember(familyId: string, payload: { email?: string; userId?: string; role: AssignableRole }) {
    return apiRequest<FamilyMember>(`/api/auth/families/${familyId}/members`, {
      method: 'POST',
      body: payload,
    })
  },
  updateRole(familyId: string, userId: string, role: AssignableRole) {
    return apiRequest<FamilyMember>(`/api/auth/families/${familyId}/members/${userId}`, {
      method: 'PUT',
      body: { role },
    })
  },
  removeMember(familyId: string, userId: string) {
    return apiRequest<void>(`/api/auth/families/${familyId}/members/${userId}`, {
      method: 'DELETE',
    })
  },
}
