import { apiRequest } from './client'
import type {
  AssignableRole,
  FamilyMember,
  Invitation,
  InvitationPreview,
  InvitationStatus,
  UserLookup,
} from '../types'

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
  invite(familyId: string, email: string, role: AssignableRole) {
    return apiRequest<Invitation>(`/api/auth/families/${familyId}/invitations`, {
      method: 'POST',
      body: { email, role },
    })
  },
  listInvitations(familyId: string, status?: InvitationStatus) {
    const params = new URLSearchParams()
    if (status) params.set('status', status)
    const qs = params.toString()
    return apiRequest<Invitation[]>(
      `/api/auth/families/${familyId}/invitations${qs ? `?${qs}` : ''}`,
    )
  },
  resendInvitation(familyId: string, invitationId: string) {
    return apiRequest<Invitation>(
      `/api/auth/families/${familyId}/invitations/${invitationId}/resend`,
      { method: 'POST' },
    )
  },
  cancelInvitation(familyId: string, invitationId: string) {
    return apiRequest<Invitation>(
      `/api/auth/families/${familyId}/invitations/${invitationId}`,
      { method: 'DELETE' },
    )
  },
  previewInvitation(token: string) {
    return apiRequest<InvitationPreview>(`/api/auth/invitations/${token}`, { skipAuth: true })
  },
  acceptInvitation(token: string) {
    return apiRequest<FamilyMember>(`/api/auth/invitations/${token}/accept`, { method: 'POST' })
  },
}
