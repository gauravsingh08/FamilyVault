import { CategorySelect } from './CategorySelect'

interface SearchBarProps {
  query: string
  category: string
  onQueryChange: (value: string) => void
  onCategoryChange: (value: string) => void
}

export function SearchBar({ query, category, onQueryChange, onCategoryChange }: SearchBarProps) {
  return (
    <div className="flex flex-col gap-3 md:flex-row md:items-start">
      <input
        value={query}
        onChange={(e) => onQueryChange(e.target.value)}
        placeholder="Search title, username, notes…"
        className="flex-1 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)] px-4 py-3 text-[var(--fv-text)] outline-none placeholder:text-[var(--fv-muted)] focus:border-[var(--fv-accent)]"
      />
      <div className="md:w-64">
        <CategorySelect
          value={category}
          onChange={onCategoryChange}
          allowEmpty
          emptyLabel="All categories"
          allowCreate={false}
        />
      </div>
    </div>
  )
}
