import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import type { VaultItemSummary } from '../types'

export function TrashPage() {
  const { activeFamilyId, activeFamilyRole } = useAuth()
  const [items, setItems] = useState<VaultItemSummary[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const canPermanentDelete = activeFamilyRole === 'OWNER' || activeFamilyRole === 'ADMIN'

  async function load() {
    if (!activeFamilyId) return
    setLoading(true)
    setError('')
    try {
      setItems(await vaultApi.listTrash(activeFamilyId))
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load trash')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [activeFamilyId])

  async function restore(id: string) {
    await vaultApi.restore(id)
    await load()
  }

  async function permanentDelete(id: string) {
    if (!window.confirm('Permanently delete this credential and all related data?')) return
    await vaultApi.permanentDelete(id)
    await load()
  }

  return (
    <div className="space-y-6">
      <div>
        <Link to="/" className="text-sm text-[var(--fv-muted)] hover:text-[var(--fv-text)]">
          ← Back to dashboard
        </Link>
        <h1 className="mt-3 text-3xl font-semibold text-[var(--fv-text)]">Trash</h1>
        <p className="mt-2 text-[var(--fv-muted)]">
          Restore credentials or permanently delete them. Shares, groups, and history are kept on
          restore.
        </p>
      </div>

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {loading ? (
        <p className="text-[var(--fv-muted)]">Loading trash…</p>
      ) : items.length === 0 ? (
        <p className="text-[var(--fv-muted)]">Trash is empty.</p>
      ) : (
        <div className="space-y-3">
          {items.map((item) => (
            <div
              key={item.id}
              className="flex flex-wrap items-center justify-between gap-3 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 px-4 py-3"
            >
              <div>
                <Link to={`/items/${item.id}`} className="font-medium text-[var(--fv-text)] hover:underline">
                  {item.title}
                </Link>
                <p className="text-sm text-[var(--fv-muted)]">{item.username || 'No username'}</p>
              </div>
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => void restore(item.id)}
                  className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm"
                >
                  Restore
                </button>
                {canPermanentDelete && (
                  <button
                    type="button"
                    onClick={() => void permanentDelete(item.id)}
                    className="rounded border border-[var(--fv-danger)]/40 px-3 py-2 text-sm text-[var(--fv-danger)]"
                  >
                    Delete forever
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
