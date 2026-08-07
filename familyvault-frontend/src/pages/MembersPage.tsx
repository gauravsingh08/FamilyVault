import { useEffect, useState, type FormEvent } from 'react'
import { familyApi } from '../api/familyApi'
import { useAuth } from '../auth/AuthContext'
import type { AssignableRole, FamilyMember, UserLookup } from '../types'

const ASSIGNABLE: AssignableRole[] = ['VIEWER', 'MEMBER', 'ADMIN']

export function MembersPage() {
  const { user, activeFamilyId, activeFamilyRole, canManageMembers, syncSession } = useAuth()
  const [members, setMembers] = useState<FamilyMember[]>([])
  const [query, setQuery] = useState('')
  const [role, setRole] = useState<AssignableRole>('VIEWER')
  const [lookup, setLookup] = useState<UserLookup | null>(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [loading, setLoading] = useState(true)

  const family = user?.families.find((f) => f.familyId === activeFamilyId)

  async function loadMembers() {
    if (!activeFamilyId) return
    setLoading(true)
    setError('')
    try {
      const data = await familyApi.listMembers(activeFamilyId)
      setMembers(data)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load members')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void loadMembers()
  }, [activeFamilyId])

  async function handleLookup(event: FormEvent) {
    event.preventDefault()
    if (!activeFamilyId) return
    setError('')
    setMessage('')
    setLookup(null)
    try {
      const trimmed = query.trim()
      const isUuid =
        /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
          trimmed,
        )
      const found = await familyApi.lookup(
        activeFamilyId,
        isUuid ? { userId: trimmed } : { email: trimmed },
      )
      setLookup(found)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'User not found')
    }
  }

  async function handleAdd() {
    if (!activeFamilyId || !lookup) return
    setError('')
    setMessage('')
    try {
      await familyApi.addMember(activeFamilyId, { userId: lookup.id, role })
      setMessage(`${lookup.firstName} added as ${role}. They should refresh/login to see this family.`)
      setLookup(null)
      setQuery('')
      await loadMembers()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to add member')
    }
  }

  async function handleRoleChange(member: FamilyMember, nextRole: AssignableRole) {
    if (!activeFamilyId) return
    setError('')
    try {
      await familyApi.updateRole(activeFamilyId, member.userId, nextRole)
      await loadMembers()
      if (member.userId === user?.id) {
        await syncSession()
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to update role')
    }
  }

  async function handleRemove(member: FamilyMember) {
    if (!activeFamilyId) return
    if (!window.confirm(`Remove ${member.firstName} ${member.lastName} from this family?`)) return
    setError('')
    try {
      await familyApi.removeMember(activeFamilyId, member.userId)
      await loadMembers()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to remove member')
    }
  }

  return (
    <div className="space-y-8">
      <div>
        <p className="text-sm uppercase tracking-[0.2em] text-[var(--fv-accent)]">Family</p>
        <h1 className="mt-1 text-3xl font-semibold text-[var(--fv-text)]">
          {family?.familyName ?? 'Members'}
        </h1>
        <p className="mt-2 text-[var(--fv-muted)]">
          Your role: <span className="text-[var(--fv-text)]">{activeFamilyRole}</span>
          {' · '}
          Your user ID:{' '}
          <code className="rounded bg-[var(--fv-surface)] px-2 py-1 text-xs text-[var(--fv-accent)]">
            {user?.id}
          </code>
        </p>
        <p className="mt-2 text-sm text-[var(--fv-muted)]">
          Share your user ID or email so owners of other families can add you. You can belong to
          multiple families — switch them from the header.
        </p>
      </div>

      {canManageMembers && (
        <section className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6 space-y-4">
          <h2 className="text-xl text-[var(--fv-text)]">Add registered member</h2>
          <p className="text-sm text-[var(--fv-muted)]">
            They must already have a FamilyVault account. Search by email or user ID, then choose a
            role: VIEWER (see only), MEMBER (add/edit own), ADMIN (manage members + credentials).
          </p>
          <form onSubmit={handleLookup} className="flex flex-col gap-3 md:flex-row">
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Email or user ID"
              className="field-input flex-1"
              required
            />
            <button
              type="submit"
              className="rounded border border-[var(--fv-border)] px-4 py-3 text-[var(--fv-text)] hover:border-[var(--fv-accent)]"
            >
              Lookup
            </button>
          </form>

          {lookup && (
            <div className="rounded border border-[var(--fv-border)] bg-[var(--fv-surface)] p-4 space-y-3">
              <p className="text-[var(--fv-text)]">
                {lookup.firstName} {lookup.lastName}{' '}
                <span className="text-[var(--fv-muted)]">({lookup.email})</span>
              </p>
              <p className="text-xs text-[var(--fv-muted)]">ID: {lookup.id}</p>
              <div className="flex flex-wrap gap-3">
                <select
                  value={role}
                  onChange={(e) => setRole(e.target.value as AssignableRole)}
                  className="field-input w-auto"
                >
                  {ASSIGNABLE.map((item) => (
                    <option key={item} value={item}>
                      {item}
                    </option>
                  ))}
                </select>
                <button
                  type="button"
                  onClick={() => void handleAdd()}
                  className="rounded bg-[var(--fv-accent)] px-4 py-2 font-medium text-[var(--fv-on-accent)]"
                >
                  Add to family
                </button>
              </div>
            </div>
          )}
        </section>
      )}

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {message && <p className="text-sm text-[var(--fv-accent)]">{message}</p>}

      <section className="overflow-x-auto rounded border border-[var(--fv-border)]">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-[var(--fv-surface)] text-[var(--fv-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">Member</th>
              <th className="px-4 py-3 font-medium">Email</th>
              <th className="px-4 py-3 font-medium">User ID</th>
              <th className="px-4 py-3 font-medium">Role</th>
              {canManageMembers && <th className="px-4 py-3 font-medium">Actions</th>}
            </tr>
          </thead>
          <tbody>
            {loading && (
              <tr>
                <td colSpan={5} className="px-4 py-8 text-[var(--fv-muted)]">
                  Loading…
                </td>
              </tr>
            )}
            {!loading &&
              members.map((member) => (
                <tr key={member.userId} className="border-t border-[var(--fv-border)]">
                  <td className="px-4 py-3 text-[var(--fv-text)]">
                    {member.firstName} {member.lastName}
                    {member.userId === user?.id ? (
                      <span className="ml-2 text-xs text-[var(--fv-accent)]">you</span>
                    ) : null}
                  </td>
                  <td className="px-4 py-3 text-[var(--fv-muted)]">{member.email}</td>
                  <td className="px-4 py-3 font-mono text-xs text-[var(--fv-text-soft)]">{member.userId}</td>
                  <td className="px-4 py-3">
                    {canManageMembers && member.role !== 'OWNER' ? (
                      <select
                        value={member.role}
                        onChange={(e) =>
                          void handleRoleChange(member, e.target.value as AssignableRole)
                        }
                        className="field-input w-auto py-1"
                      >
                        {ASSIGNABLE.map((item) => (
                          <option key={item} value={item}>
                            {item}
                          </option>
                        ))}
                      </select>
                    ) : (
                      <span className="text-[var(--fv-accent)]">{member.role}</span>
                    )}
                  </td>
                  {canManageMembers && (
                    <td className="px-4 py-3">
                      {member.role !== 'OWNER' && member.userId !== user?.id ? (
                        <button
                          type="button"
                          onClick={() => void handleRemove(member)}
                          className="text-[var(--fv-danger)] hover:opacity-80"
                        >
                          Remove
                        </button>
                      ) : (
                        <span className="text-[var(--fv-muted)]">—</span>
                      )}
                    </td>
                  )}
                </tr>
              ))}
          </tbody>
        </table>
      </section>
    </div>
  )
}
