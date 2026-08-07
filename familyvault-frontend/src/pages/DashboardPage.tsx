import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import { SearchBar } from '../components/SearchBar'
import { VaultItemList } from '../components/VaultItemList'
import type { VaultCategory, VaultItemSummary } from '../types'

export function DashboardPage() {
  const { activeFamilyId, user, canAddCredentials, activeFamilyRole } = useAuth()
  const [items, setItems] = useState<VaultItemSummary[]>([])
  const [query, setQuery] = useState('')
  const [category, setCategory] = useState<VaultCategory | ''>('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const family = user?.families.find((f) => f.familyId === activeFamilyId)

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
        .list(activeFamilyId, query, category)
        .then(setItems)
        .catch((err: Error) => setError(err.message))
        .finally(() => setLoading(false))
    }, 250)

    return () => window.clearTimeout(handle)
  }, [activeFamilyId, query, category])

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
            {activeFamilyRole === 'VIEWER'
              ? ' You have view-only access in this family.'
              : ''}
          </p>
        </div>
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

      <SearchBar
        query={query}
        category={category}
        onQueryChange={setQuery}
        onCategoryChange={setCategory}
      />

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {loading ? (
        <p className="text-[var(--fv-muted)]">Loading credentials…</p>
      ) : (
        <VaultItemList items={items} />
      )}
    </div>
  )
}
