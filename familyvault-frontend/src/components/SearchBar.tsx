import type { VaultCategory } from '../types'
import { CATEGORIES } from '../types'

interface SearchBarProps {
  query: string
  category: VaultCategory | ''
  onQueryChange: (value: string) => void
  onCategoryChange: (value: VaultCategory | '') => void
}

export function SearchBar({ query, category, onQueryChange, onCategoryChange }: SearchBarProps) {
  return (
    <div className="flex flex-col gap-3 md:flex-row">
      <input
        value={query}
        onChange={(e) => onQueryChange(e.target.value)}
        placeholder="Search title, username, notes…"
        className="flex-1 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)] px-4 py-3 text-[var(--fv-text)] outline-none placeholder:text-[var(--fv-muted)] focus:border-[var(--fv-accent)]"
      />
      <select
        value={category}
        onChange={(e) => onCategoryChange(e.target.value as VaultCategory | '')}
        className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)] px-4 py-3 text-[var(--fv-text)] outline-none"
      >
        <option value="">All categories</option>
        {CATEGORIES.map((item) => (
          <option key={item} value={item}>
            {item.replaceAll('_', ' ')}
          </option>
        ))}
      </select>
    </div>
  )
}
