import { API_BASE, ApiError } from './client'
import { tokenStorage } from '../auth/tokenStorage'
import type { ProfileImageMeta, ProfileImageUrl } from '../types'
import { authApi } from './authApi'

async function authorizedFetch(path: string, init: RequestInit = {}): Promise<Response> {
  const headers = new Headers(init.headers)
  const token = tokenStorage.getAccessToken()
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }

  let response = await fetch(`${API_BASE}${path}`, { ...init, headers })
  if (response.status === 401) {
    try {
      const refreshToken = tokenStorage.getRefreshToken()
      if (refreshToken) {
        const refreshed = await authApi.refresh(refreshToken)
        tokenStorage.setTokens(refreshed.accessToken, refreshed.refreshToken)
        headers.set('Authorization', `Bearer ${refreshed.accessToken}`)
        response = await fetch(`${API_BASE}${path}`, { ...init, headers })
      }
    } catch {
      tokenStorage.clear()
    }
  }
  return response
}

async function parseJson<T>(response: Response): Promise<T> {
  if (response.status === 204) {
    return undefined as T
  }
  const text = await response.text()
  const data = text ? JSON.parse(text) : null
  if (!response.ok) {
    throw new ApiError(response.status, data?.message ?? `Request failed (${response.status})`, data?.details)
  }
  return data as T
}

export const profileApi = {
  upload(file: File) {
    const body = new FormData()
    body.append('file', file)
    return authorizedFetch('/api/users/me/profile-image', {
      method: 'POST',
      body,
    }).then((response) => parseJson<ProfileImageMeta>(response))
  },
  getUrl() {
    return authorizedFetch('/api/users/me/profile-image').then((response) =>
      parseJson<ProfileImageUrl>(response),
    )
  },
  delete() {
    return authorizedFetch('/api/users/me/profile-image', { method: 'DELETE' }).then((response) =>
      parseJson<void>(response),
    )
  },
}
