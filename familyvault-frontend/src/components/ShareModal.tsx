import { useEffect, useState, type FormEvent } from 'react'
import { vaultApi } from '../api/vaultApi'
import type { SharePermission, ShareResponse } from '../types'

interface ShareModalProps {
  itemId: string
  open: boolean
  onClose: () => void
}

export function ShareModal({ itemId, open, onClose }: ShareModalProps) {
  const [shares, setShares] = useState<ShareResponse[]>([])
  const [userId, setUserId] = useState('')
  const [permission, setPermission] = useState<SharePermission>('VIEW')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (!open) return
    void vaultApi
      .listShares(itemId)
      .then(setShares)
      .catch((err: Error) => setError(err.message))
  }, [open, itemId])

  if (!open) return null

  async function handleShare(event: FormEvent) {
    event.preventDefault()
    setError('')
    setLoading(true)
    try {
      await vaultApi.share(itemId, userId.trim(), permission)
      const next = await vaultApi.listShares(itemId)
      setShares(next)
      setUserId('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to share')
    } finally {
      setLoading(false)
    }
  }

  async function handleUnshare(targetUserId: string) {
    setError('')
    try {
      await vaultApi.unshare(itemId, targetUserId)
      setShares((prev) => prev.filter((share) => share.sharedWithUserId !== targetUserId))
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to remove share')
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 px-4">
      <div className="w-full max-w-lg rounded border border-[var(--fv-border)] bg-[var(--fv-panel)] p-6 shadow-2xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-xl font-medium text-[var(--fv-text)]">Share credential</h2>
          <button
            type="button"
            onClick={onClose}
            className="text-[var(--fv-muted)] hover:text-[var(--fv-text)]"
          >
            Close
          </button>
        </div>

        <form onSubmit={handleShare} className="mb-6 space-y-3">
          <input
            required
            value={userId}
            onChange={(e) => setUserId(e.target.value)}
            placeholder="Family member user ID (UUID)"
            className="field-input w-full"
          />
          <select
            value={permission}
            onChange={(e) => setPermission(e.target.value as SharePermission)}
            className="field-input w-full"
          >
            <option value="VIEW">VIEW</option>
            <option value="EDIT">EDIT</option>
          </select>
          <button
            type="submit"
            disabled={loading}
            className="rounded bg-[var(--fv-accent)] px-4 py-2 font-medium text-[var(--fv-on-accent)] disabled:opacity-60"
          >
            {loading ? 'Sharing…' : 'Share'}
          </button>
        </form>

        {error && <p className="mb-3 text-sm text-[var(--fv-danger)]">{error}</p>}

        <ul className="space-y-2 text-sm">
          {shares.length === 0 && <li className="text-[var(--fv-muted)]">No shares yet.</li>}
          {shares.map((share) => (
            <li
              key={share.id}
              className="flex items-center justify-between rounded border border-[var(--fv-border)] px-3 py-2"
            >
              <span>
                {share.sharedWithUserId}
                <span className="ml-2 text-[var(--fv-accent)]">{share.permission}</span>
              </span>
              <button
                type="button"
                onClick={() => void handleUnshare(share.sharedWithUserId)}
                className="text-[var(--fv-danger)] hover:opacity-80"
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}
