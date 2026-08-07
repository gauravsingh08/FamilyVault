import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { groupApi } from '../api/groupApi'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import { useCategories } from '../categories/CategoryContext'
import { QrPanel } from '../components/QrPanel'
import { ShareModal } from '../components/ShareModal'
import { VaultItemForm, type VaultFormValues } from '../components/VaultItemForm'
import type { PasswordHistoryEntry, QrToken, QrType, VaultGroup, VaultItem } from '../types'

function expiryPayload(values: VaultFormValues) {
  return {
    expiresAt: values.expiresAt ? new Date(`${values.expiresAt}T00:00:00`).toISOString() : null,
    remindBeforeDays: values.remindBeforeDays ? Number(values.remindBeforeDays) : null,
  }
}

export function NewVaultItemPage() {
  const { activeFamilyId, canAddCredentials } = useAuth()
  const navigate = useNavigate()

  if (!activeFamilyId) {
    return <p className="text-[var(--fv-muted)]">Select a family first.</p>
  }

  if (!canAddCredentials) {
    return (
      <p className="text-[var(--fv-muted)]">
        Your VIEWER role cannot add credentials in this family.
      </p>
    )
  }

  async function handleCreate(values: VaultFormValues) {
    const expiry = expiryPayload(values)
    const created = await vaultApi.create({
      familyId: activeFamilyId!,
      title: values.title,
      category: values.category,
      username: values.username || undefined,
      secret: values.secret,
      notes: values.notes || undefined,
      url: values.url || undefined,
      expiresAt: expiry.expiresAt,
      remindBeforeDays: expiry.remindBeforeDays,
    })
    navigate(`/items/${created.id}`)
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <div>
        <Link to="/" className="text-sm text-[var(--fv-muted)] hover:text-[var(--fv-text)]">
          ← Back to dashboard
        </Link>
        <h1 className="mt-3 text-3xl font-semibold text-[var(--fv-text)]">Add credential</h1>
      </div>
      <div className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6">
        <VaultItemForm submitLabel="Create" onSubmit={handleCreate} onCancel={() => navigate('/')} />
      </div>
    </div>
  )
}

export function VaultItemPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const { canAddCredentials, user, activeFamilyRole } = useAuth()
  const { labelFor } = useCategories()
  const [item, setItem] = useState<VaultItem | null>(null)
  const [groups, setGroups] = useState<VaultGroup[]>([])
  const [allGroups, setAllGroups] = useState<VaultGroup[]>([])
  const [history, setHistory] = useState<PasswordHistoryEntry[]>([])
  const [qrTokens, setQrTokens] = useState<QrToken[]>([])
  const [editing, setEditing] = useState(false)
  const [shareOpen, setShareOpen] = useState(false)
  const [showSecret, setShowSecret] = useState(false)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [addingGroupId, setAddingGroupId] = useState('')

  async function loadGroups(familyId: string, itemId: string) {
    const [itemGroups, familyGroups] = await Promise.all([
      groupApi.listForItem(itemId),
      groupApi.list(familyId),
    ])
    setGroups(itemGroups)
    setAllGroups(familyGroups)
  }

  async function loadExtras(itemId: string, canShare: boolean) {
    const [historyList, qrList] = await Promise.all([
      vaultApi.history(itemId),
      canShare ? vaultApi.listQr(itemId).catch(() => []) : Promise.resolve([]),
    ])
    setHistory(historyList)
    setQrTokens(qrList)
  }

  useEffect(() => {
    setLoading(true)
    void vaultApi
      .get(id)
      .then(async (data) => {
        setItem(data)
        await loadGroups(data.familyId, data.id)
        await loadExtras(data.id, data.canShare)
      })
      .catch((err: Error) => setError(err.message))
      .finally(() => setLoading(false))
  }, [id])

  async function handleUpdate(values: VaultFormValues) {
    const expiry = expiryPayload(values)
    const updated = await vaultApi.update(id, {
      title: values.title,
      category: values.category,
      username: values.username || undefined,
      secret: values.secret,
      notes: values.notes || undefined,
      url: values.url || undefined,
      expiresAt: expiry.expiresAt,
      remindBeforeDays: expiry.remindBeforeDays,
    })
    setItem(updated)
    setEditing(false)
    await loadExtras(updated.id, updated.canShare)
  }

  async function handleDelete() {
    if (!window.confirm('Move this credential to trash?')) return
    await vaultApi.remove(id)
    navigate('/trash')
  }

  async function handleRestore() {
    const restored = await vaultApi.restore(id)
    setItem(restored)
  }

  async function handleFavorite() {
    if (!item) return
    const updated = await vaultApi.toggleFavorite(item.id)
    setItem(updated)
  }

  async function handleRestorePassword(historyId: string) {
    if (!window.confirm('Restore this previous password? Current password will be saved to history.')) {
      return
    }
    const updated = await vaultApi.restorePassword(id, historyId)
    setItem(updated)
    await loadExtras(id, updated.canShare)
  }

  async function handleAddToGroup() {
    if (!addingGroupId || !item) return
    try {
      await groupApi.addItem(addingGroupId, item.id)
      setAddingGroupId('')
      await loadGroups(item.familyId, item.id)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to add to group')
    }
  }

  async function handleRemoveFromGroup(groupId: string) {
    if (!item) return
    try {
      await groupApi.removeItem(groupId, item.id)
      await loadGroups(item.familyId, item.id)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to remove from group')
    }
  }

  if (loading) return <p className="text-[var(--fv-muted)]">Loading…</p>
  if (error && !item) return <p className="text-[var(--fv-danger)]">{error}</p>
  if (!item) return null

  const availableGroups = allGroups.filter((g) => !groups.some((ig) => ig.id === g.id))
  const href = item.url
    ? /^https?:\/\//i.test(item.url)
      ? item.url
      : `https://${item.url}`
    : null
  const canRestorePassword =
    activeFamilyRole === 'OWNER' || item.createdBy === user?.id

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link to="/" className="text-sm text-[var(--fv-muted)] hover:text-[var(--fv-text)]">
            ← Back to dashboard
          </Link>
          <h1 className="mt-3 text-3xl font-semibold text-[var(--fv-text)]">{item.title}</h1>
          <p className="mt-1 text-[var(--fv-accent)]">{labelFor(item.category)}</p>
          {item.deleted && (
            <p className="mt-2 text-sm text-[var(--fv-danger)]">This credential is in trash.</p>
          )}
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => void handleFavorite()}
            className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm"
          >
            {item.favorite ? '★ Favorited' : '☆ Favorite'}
          </button>
          {item.deleted ? (
            <button
              type="button"
              onClick={() => void handleRestore()}
              className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm"
            >
              Restore
            </button>
          ) : (
            <>
              {item.canEdit && (
                <button
                  type="button"
                  onClick={() => setEditing((v) => !v)}
                  className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm text-[var(--fv-text)]"
                >
                  {editing ? 'Cancel edit' : 'Edit'}
                </button>
              )}
              {item.canShare && (
                <button
                  type="button"
                  onClick={() => setShareOpen(true)}
                  className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm text-[var(--fv-text)]"
                >
                  Share
                </button>
              )}
              {item.canDelete && (
                <button
                  type="button"
                  onClick={() => void handleDelete()}
                  className="rounded border border-[var(--fv-danger)]/40 px-3 py-2 text-sm text-[var(--fv-danger)]"
                >
                  Move to trash
                </button>
              )}
            </>
          )}
        </div>
      </div>

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}

      {editing ? (
        <div className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6">
          <VaultItemForm
            initial={item}
            submitLabel="Save changes"
            onSubmit={handleUpdate}
            onCancel={() => setEditing(false)}
          />
        </div>
      ) : (
        <div className="space-y-4 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6">
          <Detail label="Username" value={item.username || '—'} />
          <div>
            <p className="mb-1 text-sm text-[var(--fv-muted)]">Secret</p>
            <div className="flex flex-wrap items-center gap-3">
              <code className="rounded bg-[var(--fv-surface)] px-3 py-2 text-[var(--fv-text)]">
                {showSecret ? item.secret : '••••••••••••'}
              </code>
              <button
                type="button"
                onClick={() => setShowSecret((v) => !v)}
                className="text-sm text-[var(--fv-accent)]"
              >
                {showSecret ? 'Hide' : 'Reveal'}
              </button>
              <button
                type="button"
                onClick={() => void navigator.clipboard.writeText(item.secret)}
                className="text-sm text-[var(--fv-accent)]"
              >
                Copy
              </button>
            </div>
          </div>
          <div>
            <p className="mb-1 text-sm text-[var(--fv-muted)]">URL</p>
            {href ? (
              <a
                href={href}
                target="_blank"
                rel="noopener noreferrer"
                className="text-[var(--fv-accent)] hover:underline"
              >
                {item.url}
              </a>
            ) : (
              <p className="text-[var(--fv-text)]">—</p>
            )}
          </div>
          <Detail
            label="Expires"
            value={
              item.expiresAt
                ? `${new Date(item.expiresAt).toLocaleDateString()}${
                    item.remindBeforeDays != null
                      ? ` (remind ${item.remindBeforeDays} days before)`
                      : ''
                  }`
                : '—'
            }
          />
          <Detail label="Notes" value={item.notes || '—'} />
        </div>
      )}

      <div className="space-y-3 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6">
        <h2 className="text-lg font-medium text-[var(--fv-text)]">Password history</h2>
        {history.length === 0 && <p className="text-sm text-[var(--fv-muted)]">No history yet.</p>}
        <ul className="space-y-2">
          {history.map((entry) => (
            <li
              key={entry.id}
              className="flex flex-wrap items-center justify-between gap-2 text-sm"
            >
              <span className="text-[var(--fv-muted)]">
                Changed {new Date(entry.changedAt).toLocaleString()}
              </span>
              {canRestorePassword && !item.deleted && (
                <button
                  type="button"
                  onClick={() => void handleRestorePassword(entry.id)}
                  className="text-[var(--fv-accent)]"
                >
                  Restore
                </button>
              )}
            </li>
          ))}
        </ul>
      </div>

      {!item.deleted && item.canShare && (
        <QrPanel
          tokens={qrTokens}
          onGenerate={async (qrType: QrType) => {
            const created = await vaultApi.generateQr(
              item.id,
              qrType,
              qrType === 'SECURE_SHARE' ? 1 : 7,
              qrType === 'SECURE_SHARE' ? 1 : undefined,
            )
            setQrTokens((prev) => [created, ...prev])
          }}
          onRevoke={async (qrId) => {
            const updated = await vaultApi.revokeQr(item.id, qrId)
            setQrTokens((prev) => prev.map((t) => (t.id === qrId ? updated : t)))
          }}
          onRegenerate={async (qrId) => {
            const created = await vaultApi.regenerateQr(item.id, qrId)
            setQrTokens((prev) => [created, ...prev.map((t) => (t.id === qrId ? { ...t, revoked: true } : t))])
          }}
        />
      )}

      <div className="space-y-3 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6">
        <h2 className="text-lg font-medium text-[var(--fv-text)]">Groups</h2>
        <div className="flex flex-wrap gap-2">
          {groups.map((group) => (
            <span
              key={group.id}
              className="inline-flex items-center gap-2 rounded-full border border-[var(--fv-border)] px-3 py-1 text-sm text-[var(--fv-text-soft)]"
            >
              <span
                className="h-2 w-2 rounded-full"
                style={{ backgroundColor: group.color || 'var(--fv-accent)' }}
              />
              <Link to={`/groups/${group.id}`} className="hover:text-[var(--fv-accent)]">
                {group.name}
              </Link>
              {canAddCredentials && (
                <button
                  type="button"
                  onClick={() => void handleRemoveFromGroup(group.id)}
                  className="text-xs text-[var(--fv-danger)]"
                  aria-label={`Remove from ${group.name}`}
                >
                  ×
                </button>
              )}
            </span>
          ))}
          {groups.length === 0 && (
            <p className="text-sm text-[var(--fv-muted)]">Not in any group yet.</p>
          )}
        </div>
        {canAddCredentials && availableGroups.length > 0 && !item.deleted && (
          <div className="flex flex-col gap-2 sm:flex-row">
            <select
              value={addingGroupId}
              onChange={(e) => setAddingGroupId(e.target.value)}
              className="field-input flex-1"
            >
              <option value="">Add to group…</option>
              {availableGroups.map((group) => (
                <option key={group.id} value={group.id}>
                  {group.name}
                </option>
              ))}
            </select>
            <button
              type="button"
              disabled={!addingGroupId}
              onClick={() => void handleAddToGroup()}
              className="rounded bg-[var(--fv-accent)] px-4 py-2 text-sm font-medium text-[var(--fv-on-accent)] disabled:opacity-60"
            >
              Add
            </button>
          </div>
        )}
      </div>

      <ShareModal itemId={item.id} open={shareOpen} onClose={() => setShareOpen(false)} />
    </div>
  )
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <p className="mb-1 text-sm text-[var(--fv-muted)]">{label}</p>
      <p className="text-[var(--fv-text)]">{value}</p>
    </div>
  )
}
