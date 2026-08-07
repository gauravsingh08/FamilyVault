import { apiRequest } from './client'
import type { CategoryDef } from '../types'

export const categoryApi = {
  list(familyId: string) {
    const params = new URLSearchParams({ familyId })
    return apiRequest<CategoryDef[]>(`/api/vault/categories?${params.toString()}`)
  },
  create(familyId: string, label: string) {
    return apiRequest<CategoryDef>('/api/vault/categories', {
      method: 'POST',
      body: { familyId, label },
    })
  },
  remove(id: string) {
    return apiRequest<void>(`/api/vault/categories/${id}`, { method: 'DELETE' })
  },
}
