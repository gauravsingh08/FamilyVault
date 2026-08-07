interface UrlFieldProps {
  value: string
  onChange: (value: string) => void
}

function stripScheme(value: string) {
  return value.replace(/^https?:\/\//i, '')
}

export function normalizeUrl(value: string): string {
  const trimmed = value.trim()
  if (!trimmed) return ''
  if (/^https?:\/\//i.test(trimmed)) return trimmed
  return `https://${trimmed}`
}

export function UrlField({ value, onChange }: UrlFieldProps) {
  const display = stripScheme(value)

  function update(nextDisplay: string) {
    if (!nextDisplay.trim()) {
      onChange('')
      return
    }
    onChange(`https://${nextDisplay}`)
  }

  function applyWww() {
    const current = stripScheme(value).replace(/^www\./i, '')
    update(`www.${current}`)
  }

  function applyCom() {
    let current = stripScheme(value).trim()
    if (!current) {
      update('www.example.com')
      return
    }
    if (/\.[a-z]{2,}$/i.test(current)) {
      current = current.replace(/\.[a-z]{2,}$/i, '.com')
    } else {
      current = `${current}.com`
    }
    update(current)
  }

  return (
    <div className="space-y-2">
      <div className="flex overflow-hidden rounded border border-[var(--fv-border)] bg-[var(--fv-panel)] focus-within:border-[var(--fv-accent)]">
        <span className="flex items-center bg-[var(--fv-surface)] px-3 text-sm text-[var(--fv-muted)]">
          https://
        </span>
        <input
          value={display}
          onChange={(e) => update(e.target.value)}
          onBlur={() => {
            if (value.trim()) onChange(normalizeUrl(value))
          }}
          placeholder="www.example.com"
          className="min-w-0 flex-1 bg-transparent px-3 py-3 text-[var(--fv-text)] outline-none placeholder:text-[var(--fv-muted)]"
        />
      </div>
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={applyWww}
          className="rounded border border-[var(--fv-border)] px-2.5 py-1 text-xs text-[var(--fv-muted)] hover:border-[var(--fv-accent)] hover:text-[var(--fv-accent)]"
        >
          www.
        </button>
        <button
          type="button"
          onClick={applyCom}
          className="rounded border border-[var(--fv-border)] px-2.5 py-1 text-xs text-[var(--fv-muted)] hover:border-[var(--fv-accent)] hover:text-[var(--fv-accent)]"
        >
          .com
        </button>
      </div>
    </div>
  )
}
