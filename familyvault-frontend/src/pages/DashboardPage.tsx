import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { familyApi } from '../api/familyApi'
import { groupApi } from '../api/groupApi'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import { MemberAvatarStack } from '../components/MemberAvatar'
import { SearchBar } from '../components/SearchBar'
import { VaultItemList } from '../components/VaultItemList'
import type { FamilyMember, PasswordHealth, VaultGroup, VaultItemSummary } from '../types'

export function DashboardPage() {
  const { activeFamilyId, user, canAddCredentials, activeFamilyRole } = useAuth()
  const [items, setItems] = useState<VaultItemSummary[]>([])
  const [groups, setGroups] = useState<VaultGroup[]>([])
  const [members, setMembers] = useState<FamilyMember[]>([])
  const [health, setHealth] = useState<PasswordHealth | null>(null)
  const [query, setQuery] = useState('')
  const [category, setCategory] = useState('')
  const [groupId, setGroupId] = useState('')
  const [favoritesOnly, setFavoritesOnly] = useState(false)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const family = user?.families.find((f) => f.familyId === activeFamilyId)
  const membersById = useMemo(() => new Map(members.map((m) => [m.userId, m])), [members])
  const activeGroup = groups.find((g) => g.id === groupId)

  const now = Date.now()
  const favorites = items.filter((item) => item.favorite)
  const expiringSoon = items.filter((item) => {
    if (!item.expiresAt) return false
    const expires = new Date(item.expiresAt).getTime()
    const days = item.remindBeforeDays ?? 14
    const remindMs = days * 24 * 60 * 60 * 1000
    return expires >= now && expires - now <= remindMs
  })
  const expired = items.filter((item) => item.expiresAt && new Date(item.expiresAt).getTime() < now)

  useEffect(() => {
    if (!activeFamilyId) {
      setGroups([])
      setMembers([])
      setHealth(null)
      return
    }
    void Promise.all([
      groupApi.list(activeFamilyId),
      familyApi.listMembers(activeFamilyId),
      vaultApi.passwordHealth(activeFamilyId).catch(() => null),
    ])
      .then(([groupList, memberList, healthData]) => {
        setGroups(groupList)
        setMembers(memberList)
        setHealth(healthData)
      })
      .catch(() => {
        setGroups([])
        setMembers([])
        setHealth(null)
      })
  }, [activeFamilyId])

  useEffect(() => {
    if (!activeFamilyId) {
      setItems([])
      setLoading(false)
      return
    }

    const handle = window.setTimeout(() => {
      setLoading(true)
      setError('')
      void vaultApi
        .list(activeFamilyId, query, category, groupId || undefined, favoritesOnly || undefined)
        .then(setItems)
        .catch((err: Error) => setError(err.message))
        .finally(() => setLoading(false))
    }, 250)

    return () => window.clearTimeout(handle)
  }, [activeFamilyId, query, category, groupId, favoritesOnly])

  function refreshFavorite(item: VaultItemSummary) {
    void vaultApi.toggleFavorite(item.id).then(() => {
      setItems((prev) =>
        prev.map((i) => (i.id === item.id ? { ...i, favorite: !i.favorite } : i)),
      )
    })
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-sm uppercase tracking-[0.2em] text-[var(--fv-accent)]">Dashboard</p>
          <h1 className="mt-1 text-3xl font-semibold text-[var(--fv-text)]">
            {family?.familyName ?? 'Your family vault'}
          </h1>
          <p className="mt-2 text-[var(--fv-muted)]">
            Securely manage shared credentials for your household.
            {activeFamilyRole === 'VIEWER' ? ' You have view-only access in this family.' : ''}
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link
            to="/trash"
            className="rounded border border-[var(--fv-border)] px-4 py-3 text-sm text-[var(--fv-text)]"
          >
            Trash
          </Link>
          <Link
            to="/health"
            className="rounded border border-[var(--fv-border)] px-4 py-3 text-sm text-[var(--fv-text)]"
          >
            Password health
          </Link>
          {canAddCredentials ? (
            <Link
              to="/items/new"
              className="rounded bg-[var(--fv-accent)] px-4 py-3 font-medium text-[var(--fv-on-accent)]"
            >
              Add credential
            </Link>
          ) : (
            <span className="rounded border border-[var(--fv-border)] px-4 py-3 text-sm text-[var(--fv-muted)]">
              View only
            </span>
          )}
        </div>
      </div>

      {(health || expiringSoon.length > 0 || expired.length > 0) && (
        <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard label="Weak passwords" value={health?.weakCount ?? 0} tone="danger" />
          <StatCard label="Duplicate passwords" value={health?.duplicateCount ?? 0} tone="warn" />
          <StatCard label="Expiring soon" value={expiringSoon.length} tone="warn" />
          <StatCard label="Expired" value={expired.length} tone="danger" />
        </section>
      )}

      {favorites.length > 0 && !favoritesOnly && (
        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-medium uppercase tracking-[0.16em] text-[var(--fv-muted)]">
              Favorites
            </h2>
            <button
              type="button"
              onClick={() => setFavoritesOnly(true)}
              className="text-sm text-[var(--fv-accent)] hover:underline"
            >
              Show only favorites
            </button>
          </div>
          <VaultItemList items={favorites.slice(0, 4)} onToggleFavorite={refreshFavorite} />
        </section>
      )}

      <section className="space-y-3">
        <div className="flex items-center justify-between gap-3">
          <h2 className="text-sm font-medium uppercase tracking-[0.16em] text-[var(--fv-muted)]">
            Collections
          </h2>
          <Link to="/groups" className="text-sm text-[var(--fv-accent)] hover:underline">
            Manage groups
          </Link>
        </div>
        <div className="flex gap-2 overflow-x-auto pb-1">
          <button
            type="button"
            onClick={() => setGroupId('')}
            className={`shrink-0 rounded-full border px-4 py-2 text-sm transition ${
              !groupId
                ? 'border-[var(--fv-accent)] bg-[var(--fv-accent)]/15 text-[var(--fv-accent)]'
                : 'border-[var(--fv-border)] text-[var(--fv-muted)] hover:border-[var(--fv-accent)]/50'
            }`}
          >
            All
          </button>
          {groups.map((group) => {
            const assigned = group.memberUserIds
              .map((id) => membersById.get(id))
              .filter(Boolean) as FamilyMember[]
            const active = groupId === group.id
            return (
              <button
                key={group.id}
                type="button"
                onClick={() => setGroupId(group.id)}
                className={`flex shrink-0 items-center gap-2 rounded-full border px-4 py-2 text-sm transition ${
                  active
                    ? 'border-[var(--fv-accent)] bg-[var(--fv-accent)]/15 text-[var(--fv-accent)]'
                    : 'border-[var(--fv-border)] text-[var(--fv-text-soft)] hover:border-[var(--fv-accent)]/50'
                }`}
              >
                <span
                  className="h-2.5 w-2.5 rounded-full"
                  style={{ backgroundColor: group.color || 'var(--fv-accent)' }}
                />
                <span>{group.name}</span>
                <span className="text-xs text-[var(--fv-muted)]">{group.itemCount}</span>
                {group.restricted && <LockIcon />}
                {assigned.length > 0 && <MemberAvatarStack members={assigned} max={2} />}
              </button>
            )
          })}
          {groups.length === 0 && (
            <p className="py-2 text-sm text-[var(--fv-muted)]">
              No groups yet. Create a collection like WiFi or Banking.
            </p>
          )}
        </div>
        {activeGroup && (
          <div className="flex items-center gap-2 text-sm text-[var(--fv-muted)]">
            <span>
              Showing <span className="text-[var(--fv-text)]">{activeGroup.name}</span>
            </span>
            <button
              type="button"
              onClick={() => setGroupId('')}
              className="rounded border border-[var(--fv-border)] px-2 py-0.5 text-xs hover:border-[var(--fv-accent)]"
            >
              Clear
            </button>
          </div>
        )}
      </section>

      <div className="flex flex-wrap items-end gap-3">
        <div className="min-w-0 flex-1">
          <SearchBar
            query={query}
            category={category}
            onQueryChange={setQuery}
            onCategoryChange={setCategory}
          />
        </div>
        <button
          type="button"
          onClick={() => setFavoritesOnly((v) => !v)}
          className={`mb-0.5 rounded border px-3 py-2 text-sm ${
            favoritesOnly
              ? 'border-[var(--fv-accent)] bg-[var(--fv-accent)]/15 text-[var(--fv-accent)]'
              : 'border-[var(--fv-border)] text-[var(--fv-muted)]'
          }`}
        >
          ★ Favorites
        </button>
      </div>

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {loading ? (
        <p className="text-[var(--fv-muted)]">Loading credentials…</p>
      ) : (
        <VaultItemList items={items} onToggleFavorite={refreshFavorite} />
      )}
    </div>
  )
}

function StatCard({
  label,
  value,
  tone,
}: {
  label: string
  value: number
  tone: 'danger' | 'warn'
}) {
  const color = tone === 'danger' ? 'text-[var(--fv-danger)]' : 'text-amber-600'
  return (
    <div className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 px-4 py-3">
      <p className="text-xs uppercase tracking-[0.14em] text-[var(--fv-muted)]">{label}</p>
      <p className={`mt-1 text-2xl font-semibold ${color}`}>{value}</p>
    </div>
  )
}

function LockIcon() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M7 11V8a5 5 0 0 1 10 0v3M6 11h12v10H6V11Z"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  )
}
