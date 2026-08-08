import { useEffect, useState, type FormEvent } from 'react'
import { familyApi } from '../api/familyApi'
import { useAuth } from '../auth/AuthContext'
import type { AssignableRole, FamilyMember, Invitation } from '../types'

const ASSIGNABLE: AssignableRole[] = ['VIEWER', 'MEMBER', 'ADMIN']

export function MembersPage() {
  const { user, activeFamilyId, activeFamilyRole, canManageMembers, syncSession } = useAuth()
  const [members, setMembers] = useState<FamilyMember[]>([])
  const [invitations, setInvitations] = useState<Invitation[]>([])
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<AssignableRole>('VIEWER')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [loading, setLoading] = useState(true)

  const family = user?.families.find((f) => f.familyId === activeFamilyId)

  async function load() {
    if (!activeFamilyId) return
    setLoading(true)
    setError('')
    try {
      const memberList = await familyApi.listMembers(activeFamilyId)
      setMembers(memberList)
      if (canManageMembers) {
        const invites = await familyApi.listInvitations(activeFamilyId)
        setInvitations(invites)
      } else {
        setInvitations([])
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load members')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [activeFamilyId, canManageMembers])

  async function handleInvite(event: FormEvent) {
    event.preventDefault()
    if (!activeFamilyId) return
    setError('')
    setMessage('')
    try {
      const invitation = await familyApi.invite(activeFamilyId, email.trim(), role)
      const link = `${window.location.origin}/invite/${invitation.token}`
      setMessage(`Invitation created. Share this link: ${link}`)
      setEmail('')
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to send invitation')
    }
  }

  async function handleResend(invitation: Invitation) {
    if (!activeFamilyId) return
    try {
      const updated = await familyApi.resendInvitation(activeFamilyId, invitation.id)
      setMessage(`Resent. New link: ${window.location.origin}/invite/${updated.token}`)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to resend invitation')
    }
  }

  async function handleCancel(invitation: Invitation) {
    if (!activeFamilyId) return
    try {
      await familyApi.cancelInvitation(activeFamilyId, invitation.id)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to cancel invitation')
    }
  }

  async function handleRoleChange(member: FamilyMember, nextRole: AssignableRole) {
    if (!activeFamilyId) return
    setError('')
    try {
      await familyApi.updateRole(activeFamilyId, member.userId, nextRole)
      await load()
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
      await load()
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
        </p>
      </div>

      {canManageMembers && (
        <section className="space-y-4 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6">
          <h2 className="text-xl text-[var(--fv-text)]">Invite member</h2>
          <p className="text-sm text-[var(--fv-muted)]">
            Invite by email. If they already have an account they can accept immediately; otherwise
            they register first and join automatically.
          </p>
          <form
            onSubmit={handleInvite}
            className="grid gap-3 md:grid-cols-[minmax(0,1fr)_10rem_auto] md:items-stretch"
          >
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="Email address"
              className="field-input min-w-0"
              required
            />
            <select
              value={role}
              onChange={(e) => setRole(e.target.value as AssignableRole)}
              className="field-input"
            >
              {ASSIGNABLE.map((item) => (
                <option key={item} value={item}>
                  {item}
                </option>
              ))}
            </select>
            <button
              type="submit"
              className="rounded bg-[var(--fv-accent)] px-4 py-3 font-medium text-[var(--fv-on-accent)] whitespace-nowrap"
            >
              Send invite
            </button>
          </form>
        </section>
      )}

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {message && (
        <p className="break-all text-sm text-[var(--fv-accent)]">{message}</p>
      )}

      {canManageMembers && invitations.length > 0 && (
        <section className="space-y-3">
          <h2 className="text-lg text-[var(--fv-text)]">Invitations</h2>
          <div className="overflow-x-auto rounded border border-[var(--fv-border)]">
            <table className="min-w-full text-left text-sm">
              <thead className="bg-[var(--fv-surface)] text-[var(--fv-muted)]">
                <tr>
                  <th className="px-4 py-3 font-medium">Email</th>
                  <th className="px-4 py-3 font-medium">Role</th>
                  <th className="px-4 py-3 font-medium">Status</th>
                  <th className="px-4 py-3 font-medium">Expires</th>
                  <th className="px-4 py-3 font-medium">Actions</th>
                </tr>
              </thead>
              <tbody>
                {invitations.map((invitation) => (
                  <tr key={invitation.id} className="border-t border-[var(--fv-border)]">
                    <td className="px-4 py-3 text-[var(--fv-text)]">{invitation.invitedEmail}</td>
                    <td className="px-4 py-3">{invitation.role}</td>
                    <td className="px-4 py-3">{invitation.status}</td>
                    <td className="px-4 py-3 text-[var(--fv-muted)]">
                      {new Date(invitation.expiresAt).toLocaleString()}
                    </td>
                    <td className="px-4 py-3 space-x-3">
                      {(invitation.status === 'PENDING' || invitation.status === 'EXPIRED') && (
                        <button
                          type="button"
                          onClick={() => void handleResend(invitation)}
                          className="text-[var(--fv-accent)]"
                        >
                          Resend
                        </button>
                      )}
                      {invitation.status === 'PENDING' && (
                        <button
                          type="button"
                          onClick={() => void handleCancel(invitation)}
                          className="text-[var(--fv-danger)]"
                        >
                          Cancel
                        </button>
                      )}
                      {invitation.status === 'PENDING' && (
                        <button
                          type="button"
                          onClick={() =>
                            void navigator.clipboard.writeText(
                              `${window.location.origin}/invite/${invitation.token}`,
                            )
                          }
                          className="text-[var(--fv-muted)]"
                        >
                          Copy link
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      <section className="overflow-x-auto rounded border border-[var(--fv-border)]">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-[var(--fv-surface)] text-[var(--fv-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">Member</th>
              <th className="px-4 py-3 font-medium">Email</th>
              <th className="px-4 py-3 font-medium">Role</th>
              {canManageMembers && <th className="px-4 py-3 font-medium">Actions</th>}
            </tr>
          </thead>
          <tbody>
            {loading && (
              <tr>
                <td colSpan={4} className="px-4 py-8 text-[var(--fv-muted)]">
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
