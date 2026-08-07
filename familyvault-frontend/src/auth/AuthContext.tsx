import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react'
import { authApi, type LoginPayload, type RegisterPayload } from '../api/authApi'
import type { RoleName, User } from '../types'
import { tokenStorage } from './tokenStorage'

interface AuthContextValue {
  user: User | null
  loading: boolean
  activeFamilyId: string | null
  activeFamilyRole: RoleName | null
  canManageMembers: boolean
  canAddCredentials: boolean
  setActiveFamilyId: (familyId: string) => void
  login: (payload: LoginPayload) => Promise<void>
  register: (payload: RegisterPayload) => Promise<void>
  logout: () => Promise<void>
  refreshUser: () => Promise<void>
  syncSession: () => Promise<void>
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined)
const FAMILY_KEY = 'fv_active_family'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)
  const [activeFamilyId, setActiveFamilyIdState] = useState<string | null>(
    localStorage.getItem(FAMILY_KEY),
  )

  const setActiveFamilyId = useCallback((familyId: string) => {
    localStorage.setItem(FAMILY_KEY, familyId)
    setActiveFamilyIdState(familyId)
  }, [])

  const applyUser = useCallback(
    (next: User) => {
      setUser(next)
      const saved = localStorage.getItem(FAMILY_KEY)
      const exists = next.families.some((f) => f.familyId === saved)
      if (exists && saved) {
        setActiveFamilyIdState(saved)
      } else if (next.families[0]) {
        setActiveFamilyId(next.families[0].familyId)
      } else {
        setActiveFamilyIdState(null)
        localStorage.removeItem(FAMILY_KEY)
      }
    },
    [setActiveFamilyId],
  )

  const syncSession = useCallback(async () => {
    const refreshToken = tokenStorage.getRefreshToken()
    if (!refreshToken) {
      throw new Error('No session')
    }
    const response = await authApi.refresh(refreshToken)
    tokenStorage.setTokens(response.accessToken, response.refreshToken)
    applyUser(response.user)
  }, [applyUser])

  const refreshUser = useCallback(async () => {
    const token = tokenStorage.getAccessToken()
    if (!token) {
      setUser(null)
      return
    }
    // Refresh JWT so familyIds/familyRoles match latest memberships.
    try {
      await syncSession()
    } catch {
      const me = await authApi.me()
      applyUser(me)
    }
  }, [applyUser, syncSession])

  useEffect(() => {
    refreshUser()
      .catch(() => {
        tokenStorage.clear()
        setUser(null)
      })
      .finally(() => setLoading(false))
  }, [refreshUser])

  const login = useCallback(
    async (payload: LoginPayload) => {
      const response = await authApi.login(payload)
      tokenStorage.setTokens(response.accessToken, response.refreshToken)
      applyUser(response.user)
    },
    [applyUser],
  )

  const register = useCallback(
    async (payload: RegisterPayload) => {
      const response = await authApi.register(payload)
      tokenStorage.setTokens(response.accessToken, response.refreshToken)
      applyUser(response.user)
    },
    [applyUser],
  )

  const logout = useCallback(async () => {
    try {
      await authApi.logout()
    } catch {
      // clear local session even if API logout fails
    }
    tokenStorage.clear()
    localStorage.removeItem(FAMILY_KEY)
    setUser(null)
    setActiveFamilyIdState(null)
  }, [])

  const activeFamilyRole =
    user?.families.find((f) => f.familyId === activeFamilyId)?.role ?? null
  const canManageMembers = activeFamilyRole === 'OWNER' || activeFamilyRole === 'ADMIN'
  const canAddCredentials =
    activeFamilyRole === 'OWNER' ||
    activeFamilyRole === 'ADMIN' ||
    activeFamilyRole === 'MEMBER'

  const value = useMemo(
    () => ({
      user,
      loading,
      activeFamilyId,
      activeFamilyRole,
      canManageMembers,
      canAddCredentials,
      setActiveFamilyId,
      login,
      register,
      logout,
      refreshUser,
      syncSession,
    }),
    [
      user,
      loading,
      activeFamilyId,
      activeFamilyRole,
      canManageMembers,
      canAddCredentials,
      setActiveFamilyId,
      login,
      register,
      logout,
      refreshUser,
      syncSession,
    ],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider')
  }
  return ctx
}
