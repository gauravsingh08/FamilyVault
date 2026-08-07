import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { familyApi } from '../api/familyApi'
import { groupApi } from '../api/groupApi'
import { useAuth } from '../auth/AuthContext'
import { MemberAvatarStack } from '../components/MemberAvatar'
import type { FamilyMember, VaultGroup } from '../types'

const GROUP_COLORS = ['#2F6F6A', '#3D5A80', '#8B5E3C', '#5C6B73', '#6B4F7A', '#4A6FA5']

export function GroupsPage() {
  const { activeFamilyId, canAddCredentials } = useAuth()
  const [groups, setGroups] = useState<VaultGroup[]>([])
  const [members, setMembers] = useState<FamilyMember[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [creating, setCreating] = useState(false)
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [restricted, setRestricted] = useState(false)
  const [color, setColor] = useState(GROUP_COLORS[0])
  const [saving, setSaving] = useState(false)

  const membersById = useMemo(() => new Map(members.map((m) => [m.userId, m])), [members])

  async function load() {
    if (!activeFamilyId) return
    setLoading(true)
    try {
      const [groupList, memberList] = await Promise.all([
        groupApi.list(activeFamilyId),
        familyApi.listMembers(activeFamilyId),
      ])
      setGroups(groupList)
      setMembers(memberList)
      setError('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load groups')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [activeFamilyId])

  async function handleCreate(event: FormEvent) {
    event.preventDefault()
    if (!activeFamilyId) return
    setSaving(true)
    try {
      await groupApi.create({
        familyId: activeFamilyId,
        name: name.trim(),
        description: description.trim() || undefined,
        color,
        restricted,
      })
      setName('')
      setDescription('')
      setRestricted(false)
      setCreating(false)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to create group')
    } finally {
      setSaving(false)
    }
  }

  async function handleDelete(group: VaultGroup) {
    if (!window.confirm(`Delete group “${group.name}”? Credentials stay; only the collection is removed.`)) {
      return
    }
    try {
      await groupApi.remove(group.id)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to delete group')
    }
  }

  if (!activeFamilyId) {
    return <p className="text-[var(--fv-muted)]">Select a family first.</p>
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-sm uppercase tracking-[0.2em] text-[var(--fv-accent)]">Groups</p>
          <h1 className="mt-1 text-3xl font-semibold text-[var(--fv-text)]">Collections</h1>
          <p className="mt-2 text-[var(--fv-muted)]">
            Bundle related credentials, then assign the whole collection to family members.
          </p>
        </div>
        {canAddCredentials && (
          <button
            type="button"
            onClick={() => setCreating((v) => !v)}
            className="rounded bg-[var(--fv-accent)] px-4 py-3 font-medium text-[var(--fv-on-accent)]"
          >
            {creating ? 'Cancel' : 'New group'}
          </button>
        )}
      </div>

      {creating && (
        <form
          onSubmit={(e) => void handleCreate(e)}
          className="space-y-4 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5"
        >
          <div className="grid gap-4 md:grid-cols-2">
            <label className="block space-y-2 text-sm">
              <span className="text-[var(--fv-muted)]">Name</span>
              <input
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="WiFi"
                className="field-input"
              />
            </label>
            <label className="block space-y-2 text-sm">
              <span className="text-[var(--fv-muted)]">Color</span>
              <div className="flex flex-wrap gap-2 pt-1">
                {GROUP_COLORS.map((c) => (
                  <button
                    key={c}
                    type="button"
                    onClick={() => setColor(c)}
                    className={`h-8 w-8 rounded-full border-2 ${
                      color === c ? 'border-[var(--fv-text)]' : 'border-transparent'
                    }`}
                    style={{ backgroundColor: c }}
                    aria-label={`Color ${c}`}
                  />
                ))}
              </div>
            </label>
          </div>
          <label className="block space-y-2 text-sm">
            <span className="text-[var(--fv-muted)]">Description</span>
            <input
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Home and office networks"
              className="field-input"
            />
          </label>
          <label className="flex items-center gap-2 text-sm text-[var(--fv-text-soft)]">
            <input
              type="checkbox"
              checked={restricted}
              onChange={(e) => setRestricted(e.target.checked)}
            />
            Restricted — only assigned members, OWNER/ADMIN, and creators can see credentials in this group
          </label>
          <button
            type="submit"
            disabled={saving}
            className="rounded bg-[var(--fv-accent)] px-4 py-2 font-medium text-[var(--fv-on-accent)] disabled:opacity-60"
          >
            {saving ? 'Creating…' : 'Create group'}
          </button>
        </form>
      )}

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {loading ? (
        <p className="text-[var(--fv-muted)]">Loading groups…</p>
      ) : groups.length === 0 ? (
        <div className="rounded border border-dashed border-[var(--fv-border)] px-6 py-16 text-center text-[var(--fv-muted)]">
          No groups yet. Create one to organize credentials like WiFi or Banking.
        </div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {groups.map((group) => {
            const assigned = group.memberUserIds
              .map((id) => membersById.get(id))
              .filter(Boolean) as FamilyMember[]
            return (
              <div
                key={group.id}
                className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5"
              >
                <div className="mb-3 flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <span
                      className="h-3 w-3 rounded-full"
                      style={{ backgroundColor: group.color || 'var(--fv-accent)' }}
                    />
                    <div>
                      <Link
                        to={`/groups/${group.id}`}
                        className="text-lg font-medium text-[var(--fv-text)] hover:text-[var(--fv-accent)]"
                      >
                        {group.name}
                      </Link>
                      {group.restricted && (
                        <p className="text-xs uppercase tracking-wide text-[var(--fv-muted)]">
                          Restricted
                        </p>
                      )}
                    </div>
                  </div>
                  {canAddCredentials && (
                    <button
                      type="button"
                      onClick={() => void handleDelete(group)}
                      className="text-xs text-[var(--fv-danger)]"
                    >
                      Delete
                    </button>
                  )}
                </div>
                <p className="min-h-[2.5rem] text-sm text-[var(--fv-muted)]">
                  {group.description || 'No description'}
                </p>
                <div className="mt-4 flex items-center justify-between gap-3">
                  <p className="text-sm text-[var(--fv-text-soft)]">
                    {group.itemCount} credential{group.itemCount === 1 ? '' : 's'}
                  </p>
                  <MemberAvatarStack members={assigned} />
                </div>
                <Link
                  to={`/groups/${group.id}`}
                  className="mt-4 inline-block text-sm text-[var(--fv-accent)] hover:underline"
                >
                  Open group →
                </Link>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
