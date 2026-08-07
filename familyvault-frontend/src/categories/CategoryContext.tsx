import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react'
import { categoryApi } from '../api/categoryApi'
import { useAuth } from '../auth/AuthContext'
import type { CategoryDef } from '../types'

interface CategoryContextValue {
  categories: CategoryDef[]
  loading: boolean
  refresh: () => Promise<void>
  createCategory: (label: string) => Promise<CategoryDef>
  labelFor: (code: string) => string
}

const CategoryContext = createContext<CategoryContextValue | null>(null)

export function CategoryProvider({ children }: { children: ReactNode }) {
  const { activeFamilyId } = useAuth()
  const [categories, setCategories] = useState<CategoryDef[]>([])
  const [loading, setLoading] = useState(false)

  const refresh = useCallback(async () => {
    if (!activeFamilyId) {
      setCategories([])
      return
    }
    setLoading(true)
    try {
      const list = await categoryApi.list(activeFamilyId)
      setCategories(list)
    } finally {
      setLoading(false)
    }
  }, [activeFamilyId])

  useEffect(() => {
    void refresh().catch(() => setCategories([]))
  }, [refresh])

  const createCategory = useCallback(
    async (label: string) => {
      if (!activeFamilyId) {
        throw new Error('Select a family first')
      }
      const created = await categoryApi.create(activeFamilyId, label)
      setCategories((prev) => {
        const without = prev.filter((c) => c.code !== created.code)
        return [...without, created].sort((a, b) => {
          if (a.system !== b.system) return a.system ? -1 : 1
          return a.label.localeCompare(b.label)
        })
      })
      return created
    },
    [activeFamilyId],
  )

  const labelFor = useCallback(
    (code: string) => categories.find((c) => c.code === code)?.label ?? code.replaceAll('_', ' '),
    [categories],
  )

  const value = useMemo(
    () => ({ categories, loading, refresh, createCategory, labelFor }),
    [categories, loading, refresh, createCategory, labelFor],
  )

  return <CategoryContext.Provider value={value}>{children}</CategoryContext.Provider>
}

export function useCategories() {
  const ctx = useContext(CategoryContext)
  if (!ctx) {
    throw new Error('useCategories must be used within CategoryProvider')
  }
  return ctx
}
