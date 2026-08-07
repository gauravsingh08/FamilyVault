import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { vaultApi } from '../api/vaultApi'
import { useAuth } from '../auth/AuthContext'
import { ShareModal } from '../components/ShareModal'
import { VaultItemForm, type VaultFormValues } from '../components/VaultItemForm'
import type { VaultItem } from '../types'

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
    const created = await vaultApi.create({
      familyId: activeFamilyId!,
      title: values.title,
      category: values.category,
      username: values.username || undefined,
      secret: values.secret,
      notes: values.notes || undefined,
      url: values.url || undefined,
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
  const [item, setItem] = useState<VaultItem | null>(null)
  const [editing, setEditing] = useState(false)
  const [shareOpen, setShareOpen] = useState(false)
  const [showSecret, setShowSecret] = useState(false)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    setLoading(true)
    void vaultApi
      .get(id)
      .then(setItem)
      .catch((err: Error) => setError(err.message))
      .finally(() => setLoading(false))
  }, [id])

  async function handleUpdate(values: VaultFormValues) {
    const updated = await vaultApi.update(id, {
      title: values.title,
      category: values.category,
      username: values.username || undefined,
      secret: values.secret,
      notes: values.notes || undefined,
      url: values.url || undefined,
    })
    setItem(updated)
    setEditing(false)
  }

  async function handleDelete() {
    if (!window.confirm('Delete this credential?')) return
    await vaultApi.remove(id)
    navigate('/')
  }

  if (loading) return <p className="text-[var(--fv-muted)]">Loading…</p>
  if (error) return <p className="text-[var(--fv-danger)]">{error}</p>
  if (!item) return null

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link to="/" className="text-sm text-[var(--fv-muted)] hover:text-[var(--fv-text)]">
            ← Back to dashboard
          </Link>
          <h1 className="mt-3 text-3xl font-semibold text-[var(--fv-text)]">{item.title}</h1>
          <p className="mt-1 text-[var(--fv-accent)]">{item.category.replaceAll('_', ' ')}</p>
        </div>
        <div className="flex flex-wrap gap-2">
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
              Delete
            </button>
          )}
        </div>
      </div>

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
          <Detail label="URL" value={item.url || '—'} />
          <Detail label="Notes" value={item.notes || '—'} />
        </div>
      )}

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
