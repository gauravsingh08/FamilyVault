function hashColor(seed: string): string {
  let hash = 0
  for (let i = 0; i < seed.length; i += 1) {
    hash = seed.charCodeAt(i) + ((hash << 5) - hash)
  }
  const hue = Math.abs(hash) % 360
  return `hsl(${hue} 42% 42%)`
}

export function initialsFor(firstName?: string | null, lastName?: string | null, fallback = '?') {
  const first = (firstName ?? '').trim()
  const last = (lastName ?? '').trim()
  if (first || last) {
    return `${first.charAt(0)}${last.charAt(0)}`.toUpperCase() || first.slice(0, 2).toUpperCase()
  }
  return fallback
}

interface MemberAvatarProps {
  userId: string
  firstName?: string | null
  lastName?: string | null
  showName?: boolean
  size?: 'sm' | 'md'
  title?: string
}

export function MemberAvatar({
  userId,
  firstName,
  lastName,
  showName = false,
  size = 'sm',
  title,
}: MemberAvatarProps) {
  const name = [firstName, lastName].filter(Boolean).join(' ').trim()
  const initials = initialsFor(firstName, lastName, userId.slice(0, 2).toUpperCase())
  const dim = size === 'sm' ? 'h-7 w-7 text-[10px]' : 'h-9 w-9 text-xs'
  const label = name || userId.slice(0, 8)

  return (
    <span className="inline-flex items-center gap-2" title={title ?? `${label} (${userId})`}>
      <span
        className={`inline-flex ${dim} items-center justify-center rounded-full font-semibold text-white`}
        style={{ backgroundColor: hashColor(userId) }}
      >
        {initials}
      </span>
      {showName && <span className="text-sm text-[var(--fv-text-soft)]">{label}</span>}
    </span>
  )
}

interface MemberAvatarStackProps {
  members: Array<{ userId: string; firstName?: string | null; lastName?: string | null }>
  max?: number
}

export function MemberAvatarStack({ members, max = 3 }: MemberAvatarStackProps) {
  const visible = members.slice(0, max)
  const remaining = members.length - visible.length
  return (
    <span className="inline-flex items-center">
      {visible.map((member, index) => (
        <span key={member.userId} className={index === 0 ? '' : '-ml-2'} style={{ zIndex: max - index }}>
          <MemberAvatar
            userId={member.userId}
            firstName={member.firstName}
            lastName={member.lastName}
          />
        </span>
      ))}
      {remaining > 0 && (
        <span className="-ml-2 inline-flex h-7 w-7 items-center justify-center rounded-full bg-[var(--fv-surface)] text-[10px] text-[var(--fv-muted)] ring-2 ring-[var(--fv-panel)]">
          +{remaining}
        </span>
      )}
    </span>
  )
}
