import { Link } from 'react-router-dom'
import type { VaultItemSummary } from '../types'

interface VaultItemListProps {
  items: VaultItemSummary[]
}

export function VaultItemList({ items }: VaultItemListProps) {
  if (items.length === 0) {
    return (
      <div className="rounded border border-dashed border-[var(--fv-border)] px-6 py-16 text-center text-[var(--fv-muted)]">
        No credentials yet. Add your first family credential to get started.
      </div>
    )
  }

  return (
    <div className="grid gap-4 md:grid-cols-2">
      {items.map((item) => (
        <Link
          key={item.id}
          to={`/items/${item.id}`}
          className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5 transition hover:border-[var(--fv-accent)]/50 hover:bg-[var(--fv-panel)]"
        >
          <div className="mb-2 flex items-start justify-between gap-3">
            <h3 className="text-lg font-medium text-[var(--fv-text)]">{item.title}</h3>
            <span className="rounded bg-[var(--fv-surface)] px-2 py-1 text-xs tracking-wide text-[var(--fv-accent)]">
              {item.category.replaceAll('_', ' ')}
            </span>
          </div>
          <p className="text-sm text-[var(--fv-muted)]">{item.username || 'No username'}</p>
          <p className="mt-3 text-xs text-[var(--fv-muted)]">
            Updated {new Date(item.updatedAt).toLocaleString()}
          </p>
        </Link>
      ))}
    </div>
  )
}
