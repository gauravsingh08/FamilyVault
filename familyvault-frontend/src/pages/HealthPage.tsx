import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import type { PasswordHealth } from '../types'

export function HealthPage() {
  const { activeFamilyId } = useAuth()
  const [health, setHealth] = useState<PasswordHealth | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    if (!activeFamilyId) return
    setLoading(true)
    void vaultApi
      .passwordHealth(activeFamilyId)
      .then(setHealth)
      .catch((err: Error) => setError(err.message))
      .finally(() => setLoading(false))
  }, [activeFamilyId])

  return (
    <div className="space-y-6">
      <div>
        <Link to="/" className="text-sm text-[var(--fv-muted)] hover:text-[var(--fv-text)]">
          ← Back to dashboard
        </Link>
        <h1 className="mt-3 text-3xl font-semibold text-[var(--fv-text)]">Password health</h1>
        <p className="mt-2 text-[var(--fv-muted)]">
          Strength, duplicates, and reuse are analyzed inside FamilyVault. Passwords never leave the
          application.
        </p>
      </div>

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {loading && <p className="text-[var(--fv-muted)]">Analyzing…</p>}

      {health && (
        <>
          <section className="grid gap-3 sm:grid-cols-3">
            <Card title="Weak" count={health.weakCount} badge="Rotate soon" />
            <Card title="Duplicate" count={health.duplicateCount} badge="Make unique" />
            <Card title="Reused" count={health.reusedCount} badge="Stop reuse" />
          </section>

          <HealthSection title="Weak passwords" items={health.weakPasswords} />
          <HealthSection title="Duplicate groups" groups={health.duplicatePasswords} />
          <HealthSection title="Reused by same user" groups={health.reusedPasswords} />
        </>
      )}
    </div>
  )
}

function Card({ title, count, badge }: { title: string; count: number; badge: string }) {
  return (
    <div className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-4">
      <p className="text-sm text-[var(--fv-muted)]">{title}</p>
      <p className="mt-1 text-3xl font-semibold text-[var(--fv-text)]">{count}</p>
      <span className="mt-2 inline-block rounded bg-[var(--fv-surface)] px-2 py-1 text-xs text-[var(--fv-accent)]">
        {badge}
      </span>
    </div>
  )
}

function HealthSection({
  title,
  items,
  groups,
}: {
  title: string
  items?: PasswordHealth['weakPasswords']
  groups?: PasswordHealth['duplicatePasswords']
}) {
  return (
    <section className="space-y-3 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5">
      <h2 className="text-lg font-medium text-[var(--fv-text)]">{title}</h2>
      {items && items.length === 0 && <p className="text-sm text-[var(--fv-muted)]">None</p>}
      {items?.map((item) => (
        <div key={item.id} className="flex flex-wrap items-center justify-between gap-2">
          <Link to={`/items/${item.id}`} className="text-[var(--fv-text)] hover:underline">
            {item.title}
          </Link>
          <span className="text-xs text-[var(--fv-muted)]">{item.recommendation}</span>
        </div>
      ))}
      {groups?.map((group, index) => (
        <div key={index} className="space-y-2 rounded border border-[var(--fv-border)] p-3">
          <p className="text-xs text-[var(--fv-accent)]">{group.recommendation}</p>
          {group.items.map((item) => (
            <Link
              key={item.id}
              to={`/items/${item.id}`}
              className="block text-sm text-[var(--fv-text)] hover:underline"
            >
              {item.title}
            </Link>
          ))}
        </div>
      ))}
      {groups && groups.length === 0 && <p className="text-sm text-[var(--fv-muted)]">None</p>}
    </section>
  )
}
