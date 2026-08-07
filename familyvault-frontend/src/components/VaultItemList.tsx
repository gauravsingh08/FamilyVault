import { Link } from 'react-router-dom'
import { useCategories } from '../categories/CategoryContext'
import type { VaultItemSummary } from '../types'

interface VaultItemListProps {
  items: VaultItemSummary[]
  onToggleFavorite?: (item: VaultItemSummary) => void
}

function launchUrl(url: string) {
  const href = /^https?:\/\//i.test(url) ? url : `https://${url}`
  window.open(href, '_blank', 'noopener,noreferrer')
}

export function VaultItemList({ items, onToggleFavorite }: VaultItemListProps) {
  const { labelFor } = useCategories()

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
        <div
          key={item.id}
          className="relative rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-5 transition hover:border-[var(--fv-accent)]/50 hover:bg-[var(--fv-panel)]"
        >
          <div className="absolute right-4 top-4 flex items-center gap-1">
            {onToggleFavorite && (
              <button
                type="button"
                aria-label={item.favorite ? 'Remove favorite' : 'Add favorite'}
                onClick={(e) => {
                  e.preventDefault()
                  e.stopPropagation()
                  onToggleFavorite(item)
                }}
                className={`rounded border border-[var(--fv-border)] p-1.5 ${
                  item.favorite
                    ? 'text-amber-500'
                    : 'text-[var(--fv-muted)] hover:text-amber-500'
                }`}
              >
                {item.favorite ? '★' : '☆'}
              </button>
            )}
            {item.url && (
              <button
                type="button"
                aria-label={`Open ${item.title} website`}
                onClick={(e) => {
                  e.preventDefault()
                  e.stopPropagation()
                  launchUrl(item.url!)
                }}
                className="rounded border border-[var(--fv-border)] p-1.5 text-[var(--fv-muted)] hover:border-[var(--fv-accent)] hover:text-[var(--fv-accent)]"
              >
                <LaunchIcon />
              </button>
            )}
          </div>
          <Link to={`/items/${item.id}`} className="block pr-16">
            <div className="mb-2 flex items-start justify-between gap-3">
              <h3 className="text-lg font-medium text-[var(--fv-text)]">{item.title}</h3>
              <span className="rounded bg-[var(--fv-surface)] px-2 py-1 text-xs tracking-wide text-[var(--fv-accent)]">
                {labelFor(item.category)}
              </span>
            </div>
            <p className="text-sm text-[var(--fv-muted)]">{item.username || 'No username'}</p>
            {item.expiresAt && (
              <p className="mt-2 text-xs text-amber-600">
                Expires {new Date(item.expiresAt).toLocaleDateString()}
              </p>
            )}
            <p className="mt-3 text-xs text-[var(--fv-muted)]">
              Updated {new Date(item.updatedAt).toLocaleString()}
            </p>
          </Link>
        </div>
      ))}
    </div>
  )
}

function LaunchIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M14 4h6v6M10 14 20 4M20 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1h5"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  )
}
