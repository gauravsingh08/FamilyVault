import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { familyApi } from '../api/familyApi'
import { groupApi } from '../api/groupApi'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import { useCategories } from '../categories/CategoryContext'
import { MemberAvatar } from '../components/MemberAvatar'
import type {
  FamilyMember,
  SharePermission,
  VaultGroup,
  VaultGroupMember,
  VaultItemSummary,
} from '../types'

export function GroupDetailPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const { canAddCredentials, user } = useAuth()
  const { labelFor } = useCategories()
  const [group, setGroup] = useState<VaultGroup | null>(null)
  const [items, setItems] = useState<VaultItemSummary[]>([])
  const [allItems, setAllItems] = useState<VaultItemSummary[]>([])
  const [members, setMembers] = useState<FamilyMember[]>([])
  const [assignments, setAssignments] = useState<VaultGroupMember[]>([])
  const [itemQuery, setItemQuery] = useState('')
  const [memberId, setMemberId] = useState('')
  const [permission, setPermission] = useState<SharePermission>('VIEW')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [editing, setEditing] = useState(false)
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [restricted, setRestricted] = useState(false)

  const membersById = useMemo(() => new Map(members.map((m) => [m.userId, m])), [members])
  const itemIds = useMemo(() => new Set(items.map((i) => i.id)), [items])
  const assignedIds = useMemo(() => new Set(assignments.map((a) => a.userId)), [assignments])

  const addableItems = useMemo(() => {
    const q = itemQuery.trim().toLowerCase()
    return allItems
      .filter((item) => !itemIds.has(item.id))
      .filter(
        (item) =>
          !q ||
          item.title.toLowerCase().includes(q) ||
          (item.username ?? '').toLowerCase().includes(q),
      )
      .slice(0, 8)
  }, [allItems, itemIds, itemQuery])

  const assignableMembers = useMemo(
    () => members.filter((m) => !assignedIds.has(m.userId) && m.userId !== user?.id),
    [members, assignedIds, user?.id],
  )

  async function load() {
    setLoading(true)
    try {
      const groupData = await groupApi.get(id)
      setGroup(groupData)
      setName(groupData.name)
      setDescription(groupData.description ?? '')
      setRestricted(groupData.restricted)

      const [itemIdList, memberList, assignmentList, familyItems] = await Promise.all([
        groupApi.listItemIds(id),
        familyApi.listMembers(groupData.familyId),
        groupApi.listMembers(id),
        vaultApi.list(groupData.familyId),
      ])
      setMembers(memberList)
      setAssignments(assignmentList)
      setAllItems(familyItems)
      const inGroup = familyItems.filter((item) => itemIdList.includes(item.id))
      setItems(inGroup)
      setError('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load group')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [id])

  async function handleSave() {
    if (!group) return
    try {
      const updated = await groupApi.update(group.id, {
        name: name.trim(),
        description: description.trim() || undefined,
        color: group.color ?? undefined,
        restricted,
      })
      setGroup(updated)
      setEditing(false)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save group')
    }
  }

  async function handleAddItem(itemId: string) {
    try {
      await groupApi.addItem(id, itemId)
      setItemQuery('')
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to add credential')
    }
  }

  async function handleRemoveItem(itemId: string) {
    try {
      await groupApi.removeItem(id, itemId)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to remove credential')
    }
  }

  async function handleAssign() {
    if (!memberId) return
    try {
      await groupApi.assignMember(id, memberId, permission)
      setMemberId('')
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to assign member')
    }
  }

  async function handleUnassign(userId: string) {
    try {
      await groupApi.unassignMember(id, userId)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to remove member')
    }
  }

  async function handleDelete() {
    if (!group) return
    if (!window.confirm(`Delete group “${group.name}”?`)) return
    await groupApi.remove(group.id)
    navigate('/groups')
  }

  if (loading) return <p className="text-[var(--fv-muted)]">Loading…</p>
  if (error && !group) return <p className="text-[var(--fv-danger)]">{error}</p>
  if (!group) return null

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link to="/groups" className="text-sm text-[var(--fv-muted)] hover:text-[var(--fv-text)]">
            ← Back to groups
          </Link>
          <div className="mt-3 flex items-center gap-3">
            <span
              className="h-3.5 w-3.5 rounded-full"
              style={{ backgroundColor: group.color || 'var(--fv-accent)' }}
            />
            <h1 className="text-3xl font-semibold text-[var(--fv-text)]">{group.name}</h1>
          </div>
          <p className="mt-2 text-[var(--fv-muted)]">
            {group.description || 'No description'}
            {group.restricted ? ' · Restricted' : ''}
          </p>
        </div>
        {canAddCredentials && (
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setEditing((v) => !v)}
              className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm text-[var(--fv-text)]"
            >
              {editing ? 'Cancel' : 'Edit'}
            </button>
            <button
              type="button"
              onClick={() => void handleDelete()}
              className="rounded border border-[var(--fv-danger)]/40 px-3 py-2 text-sm text-[var(--fv-danger)]"
            >
              Delete
            </button>
          </div>
        )}
      </div>

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}

      {editing && (
        <div className="space-y-3 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5">
          <input
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="field-input"
          />
          <input
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Description"
            className="field-input"
          />
          <label className="flex items-center gap-2 text-sm text-[var(--fv-text-soft)]">
            <input
              type="checkbox"
              checked={restricted}
              onChange={(e) => setRestricted(e.target.checked)}
            />
            Restricted group
          </label>
          <button
            type="button"
            onClick={() => void handleSave()}
            className="rounded bg-[var(--fv-accent)] px-4 py-2 text-sm font-medium text-[var(--fv-on-accent)]"
          >
            Save changes
          </button>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="space-y-4 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5">
          <h2 className="text-lg font-medium text-[var(--fv-text)]">Credentials</h2>
          {canAddCredentials && (
            <div className="space-y-2">
              <input
                value={itemQuery}
                onChange={(e) => setItemQuery(e.target.value)}
                placeholder="Search credentials to add…"
                className="field-input"
              />
              {itemQuery && addableItems.length > 0 && (
                <ul className="overflow-hidden rounded border border-[var(--fv-border)]">
                  {addableItems.map((item) => (
                    <li key={item.id} className="flex items-center justify-between border-t border-[var(--fv-border)] px-3 py-2 first:border-t-0">
                      <div>
                        <p className="text-sm text-[var(--fv-text)]">{item.title}</p>
                        <p className="text-xs text-[var(--fv-muted)]">{labelFor(item.category)}</p>
                      </div>
                      <button
                        type="button"
                        onClick={() => void handleAddItem(item.id)}
                        className="text-sm text-[var(--fv-accent)]"
                      >
                        Add
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
          {items.length === 0 ? (
            <p className="text-sm text-[var(--fv-muted)]">No credentials in this group yet.</p>
          ) : (
            <ul className="space-y-2">
              {items.map((item) => (
                <li
                  key={item.id}
                  className="flex items-center justify-between rounded border border-[var(--fv-border)] px-3 py-2"
                >
                  <Link to={`/items/${item.id}`} className="min-w-0">
                    <p className="truncate text-sm text-[var(--fv-text)]">{item.title}</p>
                    <p className="text-xs text-[var(--fv-muted)]">{labelFor(item.category)}</p>
                  </Link>
                  {canAddCredentials && (
                    <button
                      type="button"
                      onClick={() => void handleRemoveItem(item.id)}
                      className="text-xs text-[var(--fv-danger)]"
                    >
                      Remove
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="space-y-4 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5">
          <h2 className="text-lg font-medium text-[var(--fv-text)]">Assigned members</h2>
          {canAddCredentials && (
            <div className="flex flex-col gap-2">
              <select
                value={memberId}
                onChange={(e) => setMemberId(e.target.value)}
                className="field-input"
              >
                <option value="">Select member…</option>
                {assignableMembers.map((member) => (
                  <option key={member.userId} value={member.userId}>
                    {member.firstName} {member.lastName}
                  </option>
                ))}
              </select>
              <div className="flex gap-2">
                <select
                  value={permission}
                  onChange={(e) => setPermission(e.target.value as SharePermission)}
                  className="field-input min-w-[7rem] flex-1"
                >
                  <option value="VIEW">VIEW</option>
                  <option value="EDIT">EDIT</option>
                </select>
                <button
                  type="button"
                  onClick={() => void handleAssign()}
                  disabled={!memberId}
                  className="shrink-0 rounded bg-[var(--fv-accent)] px-4 py-2 text-sm font-medium text-[var(--fv-on-accent)] disabled:opacity-60"
                >
                  Assign
                </button>
              </div>
            </div>
          )}
          {assignments.length === 0 ? (
            <p className="text-sm text-[var(--fv-muted)]">No members assigned yet.</p>
          ) : (
            <ul className="space-y-2">
              {assignments.map((assignment) => {
                const member = membersById.get(assignment.userId)
                return (
                  <li
                    key={assignment.userId}
                    className="flex items-center justify-between rounded border border-[var(--fv-border)] px-3 py-2"
                  >
                    <div className="flex items-center gap-3">
                      <MemberAvatar
                        userId={assignment.userId}
                        firstName={member?.firstName}
                        lastName={member?.lastName}
                        showName
                      />
                      <span className="text-xs uppercase tracking-wide text-[var(--fv-accent)]">
                        {assignment.permission}
                      </span>
                    </div>
                    {canAddCredentials && (
                      <button
                        type="button"
                        onClick={() => void handleUnassign(assignment.userId)}
                        className="text-xs text-[var(--fv-danger)]"
                      >
                        Remove
                      </button>
                    )}
                  </li>
                )
              })}
            </ul>
          )}
        </section>
      </div>
    </div>
  )
}
