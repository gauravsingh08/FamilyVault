import { useEffect, useMemo, useState } from 'react'
import { familyApi } from '../api/familyApi'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import { useCategories } from '../categories/CategoryContext'
import { MemberAvatar } from '../components/MemberAvatar'
import type { AuditLog, FamilyMember } from '../types'
import { formatAuditDetails } from '../utils/auditFormat'

export function AuditPage() {
  const { activeFamilyId, user } = useAuth()
  const { labelFor } = useCategories()
  const [logs, setLogs] = useState<AuditLog[]>([])
  const [members, setMembers] = useState<FamilyMember[]>([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)

  const role = user?.families.find((f) => f.familyId === activeFamilyId)?.role
  const canView = role === 'OWNER' || role === 'ADMIN'
  const membersById = useMemo(() => new Map(members.map((m) => [m.userId, m])), [members])

  useEffect(() => {
    if (!activeFamilyId || !canView) {
      setLoading(false)
      return
    }
    setLoading(true)
    setPage(0)
    void Promise.all([vaultApi.audit(activeFamilyId, 0), familyApi.listMembers(activeFamilyId)])
      .then(([auditPage, memberList]) => {
        setLogs(auditPage.content)
        setTotalPages(auditPage.totalPages)
        setMembers(memberList)
      })
      .catch((err: Error) => setError(err.message))
      .finally(() => setLoading(false))
  }, [activeFamilyId, canView])

  async function loadMore() {
    if (!activeFamilyId || page + 1 >= totalPages) return
    setLoadingMore(true)
    try {
      const next = page + 1
      const auditPage = await vaultApi.audit(activeFamilyId, next)
      setLogs((prev) => [...prev, ...auditPage.content])
      setPage(next)
      setTotalPages(auditPage.totalPages)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load more')
    } finally {
      setLoadingMore(false)
    }
  }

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
            {logs.map((log) => {
              const actor = membersById.get(log.actorUserId)
              return (
                <tr key={log.id} className="border-t border-[var(--fv-border)]">
                  <td className="px-4 py-3 text-[var(--fv-text-soft)]">
                    {new Date(log.createdAt).toLocaleString()}
                  </td>
                  <td className="px-4 py-3 text-[var(--fv-accent)]">{log.action}</td>
                  <td className="px-4 py-3">
                    <MemberAvatar
                      userId={log.actorUserId}
                      firstName={actor?.firstName}
                      lastName={actor?.lastName}
                      showName
                    />
                  </td>
                  <td className="px-4 py-3 text-[var(--fv-muted)]">
                    {formatAuditDetails(log.action, log.details, membersById, labelFor)}
                  </td>
                </tr>
              )
            })}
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

      {page + 1 < totalPages && (
        <button
          type="button"
          disabled={loadingMore}
          onClick={() => void loadMore()}
          className="rounded border border-[var(--fv-border)] px-4 py-2 text-sm text-[var(--fv-text)] disabled:opacity-60"
        >
          {loadingMore ? 'Loading…' : 'Load more'}
        </button>
      )}
    </div>
  )
}
