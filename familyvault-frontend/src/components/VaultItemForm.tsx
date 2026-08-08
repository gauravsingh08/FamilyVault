import { useState, type FormEvent, type ReactNode } from 'react'
import type { VaultItem } from '../types'
import { CategorySelect } from './CategorySelect'
import { UrlField, normalizeUrl } from './UrlField'

export interface VaultFormValues {
  title: string
  category: string
  username: string
  secret: string
  notes: string
  url: string
  expiresAt: string
  remindBeforeDays: string
}

interface VaultItemFormProps {
  initial?: Partial<VaultItem>
  submitLabel: string
  onSubmit: (values: VaultFormValues) => Promise<void>
  onCancel?: () => void
}

function toLocalDateInput(value?: string | null) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return date.toISOString().slice(0, 10)
}

export function VaultItemForm({ initial, submitLabel, onSubmit, onCancel }: VaultItemFormProps) {
  const [values, setValues] = useState<VaultFormValues>({
    title: initial?.title ?? '',
    category: initial?.category ?? 'CUSTOM',
    username: initial?.username ?? '',
    secret: initial?.secret ?? '',
    notes: initial?.notes ?? '',
    url: initial?.url ?? '',
    expiresAt: toLocalDateInput(initial?.expiresAt),
    remindBeforeDays:
      initial?.remindBeforeDays != null ? String(initial.remindBeforeDays) : '',
  })
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError('')
    setSaving(true)
    try {
      await onSubmit({
        ...values,
        url: values.url ? normalizeUrl(values.url) : '',
      })
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save item')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      <Field label="Title">
        <input
          required
          value={values.title}
          onChange={(e) => setValues({ ...values, title: e.target.value })}
          className="field-input"
        />
      </Field>
      <Field label="Category">
        <CategorySelect
          value={values.category}
          onChange={(category) => setValues({ ...values, category })}
          allowEmpty={false}
          allowCreate
        />
      </Field>
      <Field label="Username / account">
        <input
          value={values.username}
          onChange={(e) => setValues({ ...values, username: e.target.value })}
          className="field-input"
        />
      </Field>
      <Field label="Secret / password">
        <input
          required
          type="password"
          value={values.secret}
          onChange={(e) => setValues({ ...values, secret: e.target.value })}
          className="field-input"
        />
      </Field>
      <Field label="URL">
        <UrlField value={values.url} onChange={(url) => setValues({ ...values, url })} />
      </Field>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label="Expires on (optional)">
          <input
            type="date"
            value={values.expiresAt}
            onChange={(e) => setValues({ ...values, expiresAt: e.target.value })}
            className="field-input"
          />
        </Field>
        <Field label="Remind before (days)">
          <input
            type="number"
            min={0}
            value={values.remindBeforeDays}
            onChange={(e) => setValues({ ...values, remindBeforeDays: e.target.value })}
            className="field-input"
            placeholder="14"
          />
        </Field>
      </div>
      <Field label="Notes">
        <textarea
          rows={3}
          value={values.notes}
          onChange={(e) => setValues({ ...values, notes: e.target.value })}
          className="field-input"
        />
      </Field>

      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}

      <div className="flex gap-3">
        <button
          type="submit"
          disabled={saving}
          className="rounded bg-[var(--fv-accent)] px-4 py-2 font-medium text-[var(--fv-on-accent)] disabled:opacity-60"
        >
          {saving ? 'Saving…' : submitLabel}
        </button>
        {onCancel && (
          <button
            type="button"
            onClick={onCancel}
            className="rounded border border-[var(--fv-border)] px-4 py-2 text-[var(--fv-muted)]"
          >
            Cancel
          </button>
        )}
      </div>
    </form>
  )
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="block space-y-2 text-sm">
      <span className="text-[var(--fv-muted)]">{label}</span>
      {children}
    </label>
  )
}
