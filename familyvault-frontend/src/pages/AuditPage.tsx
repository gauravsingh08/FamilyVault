import { useEffect, useState } from 'react'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import type { AuditLog } from '../types'

export function AuditPage() {
  const { activeFamilyId, user } = useAuth()
  const [logs, setLogs] = useState<AuditLog[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const role = user?.families.find((f) => f.familyId === activeFamilyId)?.role
  const canView = role === 'OWNER' || role === 'ADMIN'

  useEffect(() => {
    if (!activeFamilyId || !canView) {
      setLoading(false)
      return
    }
    setLoading(true)
    void vaultApi
      .audit(activeFamilyId)
      .then((page) => setLogs(page.content))
      .catch((err: Error) => setError(err.message))
      .finally(() => setLoading(false))
  }, [activeFamilyId, canView])

  if (!canView) {
    return (
      <p className="text-[var(--fv-muted)]">
        Audit logs are available to OWNER and ADMIN roles only.
      </p>
    )
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-sm uppercase tracking-[0.2em] text-[var(--fv-accent)]">Audit</p>
        <h1 className="mt-1 text-3xl font-semibold text-[var(--fv-text)]">Activity log</h1>
      </div>

      {loading && <p className="text-[var(--fv-muted)]">Loading…</p>}
      {error && <p className="text-[var(--fv-danger)]">{error}</p>}

      <div className="overflow-x-auto rounded border border-[var(--fv-border)]">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-[var(--fv-surface)] text-[var(--fv-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">When</th>
              <th className="px-4 py-3 font-medium">Action</th>
              <th className="px-4 py-3 font-medium">Actor</th>
              <th className="px-4 py-3 font-medium">Details</th>
            </tr>
          </thead>
          <tbody>
            {logs.map((log) => (
              <tr key={log.id} className="border-t border-[var(--fv-border)]">
                <td className="px-4 py-3 text-[var(--fv-text-soft)]">
                  {new Date(log.createdAt).toLocaleString()}
                </td>
                <td className="px-4 py-3 text-[var(--fv-accent)]">{log.action}</td>
                <td className="px-4 py-3 text-[var(--fv-text-soft)]">{log.actorUserId}</td>
                <td className="px-4 py-3 text-[var(--fv-muted)]">{log.details || '—'}</td>
              </tr>
            ))}
            {!loading && logs.length === 0 && (
              <tr>
                <td colSpan={4} className="px-4 py-8 text-center text-[var(--fv-muted)]">
                  No audit events yet.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}
