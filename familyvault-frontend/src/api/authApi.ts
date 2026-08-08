import { apiRequest } from './client'
import type { AuthResponse, User } from '../types'

export interface RegisterPayload {
  email: string
  password: string
  firstName: string
  lastName: string
  familyName?: string
  invitationToken?: string
}

export interface LoginPayload {
  email: string
  password: string
}

export const authApi = {
  register(payload: RegisterPayload) {
    return apiRequest<AuthResponse>('/api/auth/register', {
      method: 'POST',
      body: payload,
      skipAuth: true,
    })
  },
  login(payload: LoginPayload) {
    return apiRequest<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: payload,
      skipAuth: true,
    })
  },
  refresh(refreshToken: string) {
    return apiRequest<AuthResponse>('/api/auth/refresh', {
      method: 'POST',
      body: { refreshToken },
      skipAuth: true,
    })
  },
  me() {
    return apiRequest<User>('/api/auth/me')
  },
  logout() {
    return apiRequest<void>('/api/auth/logout', { method: 'POST' })
  },
}
