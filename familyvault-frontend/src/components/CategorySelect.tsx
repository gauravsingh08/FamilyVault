import { useEffect, useMemo, useRef, useState } from 'react'
import { useCategories } from '../categories/CategoryContext'
import type { CategoryDef } from '../types'

interface CategorySelectProps {
  value: string
  onChange: (code: string) => void
  allowEmpty?: boolean
  emptyLabel?: string
  allowCreate?: boolean
}

export function CategorySelect({
  value,
  onChange,
  allowEmpty = false,
  emptyLabel = 'All categories',
  allowCreate = true,
}: CategorySelectProps) {
  const { categories, createCategory, labelFor } = useCategories()
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [creating, setCreating] = useState(false)
  const [error, setError] = useState('')
  const rootRef = useRef<HTMLDivElement>(null)
  const inputRef = useRef<HTMLInputElement>(null)

  const selectedLabel = value ? labelFor(value) : emptyLabel

  const matches = useMemo(() => {
    const q = query.trim().toLowerCase()
    const filtered = categories.filter((c) => {
      if (!q) return true
      return c.label.toLowerCase().includes(q) || c.code.toLowerCase().includes(q)
    })
    return filtered.slice(0, 10)
  }, [categories, query])

  const canCreate =
    allowCreate &&
    query.trim().length > 0 &&
    !categories.some(
      (c) =>
        c.label.toLowerCase() === query.trim().toLowerCase() ||
        c.code.toLowerCase() === query.trim().toUpperCase().replace(/[^A-Z0-9]+/g, '_'),
    )

  useEffect(() => {
    function onDocClick(event: MouseEvent) {
      if (!rootRef.current?.contains(event.target as Node)) {
        setOpen(false)
        setQuery('')
        setError('')
      }
    }
    document.addEventListener('mousedown', onDocClick)
    return () => document.removeEventListener('mousedown', onDocClick)
  }, [])

  async function handleCreate() {
    setCreating(true)
    setError('')
    try {
      const created = await createCategory(query.trim())
      onChange(created.code)
      setOpen(false)
      setQuery('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to create category')
    } finally {
      setCreating(false)
    }
  }

  function selectCategory(category: CategoryDef | null) {
    onChange(category?.code ?? '')
    setOpen(false)
    setQuery('')
    setError('')
  }

  return (
    <div ref={rootRef} className="relative">
      <button
        type="button"
        onClick={() => {
          setOpen((v) => !v)
          window.setTimeout(() => inputRef.current?.focus(), 0)
        }}
        className="flex w-full items-center justify-between rounded border border-[var(--fv-border)] bg-[var(--fv-panel)] px-4 py-3 text-left text-[var(--fv-text)] outline-none focus:border-[var(--fv-accent)]"
      >
        <span className={value ? '' : 'text-[var(--fv-muted)]'}>{selectedLabel}</span>
        <span className="text-[var(--fv-muted)]">▾</span>
      </button>

      {open && (
        <div className="absolute z-30 mt-1 w-full overflow-hidden rounded border border-[var(--fv-border)] bg-[var(--fv-panel)] shadow-lg">
          <div className="border-b border-[var(--fv-border)] p-2">
            <input
              ref={inputRef}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search categories…"
              className="w-full rounded border border-[var(--fv-border)] bg-[var(--fv-surface)] px-3 py-2 text-sm text-[var(--fv-text)] outline-none placeholder:text-[var(--fv-muted)] focus:border-[var(--fv-accent)]"
            />
          </div>
          <ul className="max-h-64 overflow-y-auto py-1">
            {allowEmpty && (
              <li>
                <button
                  type="button"
                  onClick={() => selectCategory(null)}
                  className="flex w-full px-3 py-2 text-left text-sm text-[var(--fv-muted)] hover:bg-[var(--fv-surface)]"
                >
                  {emptyLabel}
                </button>
              </li>
            )}
            {matches.map((category) => (
              <li key={category.id}>
                <button
                  type="button"
                  onClick={() => selectCategory(category)}
                  className={`flex w-full items-center justify-between px-3 py-2 text-left text-sm hover:bg-[var(--fv-surface)] ${
                    category.code === value ? 'text-[var(--fv-accent)]' : 'text-[var(--fv-text)]'
                  }`}
                >
                  <span>{category.label}</span>
                  {!category.system && (
                    <span className="text-xs text-[var(--fv-muted)]">Custom</span>
                  )}
                </button>
              </li>
            ))}
            {matches.length === 0 && !canCreate && (
              <li className="px-3 py-2 text-sm text-[var(--fv-muted)]">No matches</li>
            )}
            {canCreate && (
              <li>
                <button
                  type="button"
                  disabled={creating}
                  onClick={() => void handleCreate()}
                  className="flex w-full px-3 py-2 text-left text-sm text-[var(--fv-accent)] hover:bg-[var(--fv-surface)] disabled:opacity-60"
                >
                  {creating ? 'Creating…' : `+ Create “${query.trim()}”`}
                </button>
              </li>
            )}
          </ul>
          {error && <p className="border-t border-[var(--fv-border)] px-3 py-2 text-xs text-[var(--fv-danger)]">{error}</p>}
        </div>
      )}
    </div>
  )
}
