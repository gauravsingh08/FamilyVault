import type { FamilyMember } from '../types'

function titleCaseCode(code: string) {
  return code
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ')
}

function parseDetails(details?: string | null): Record<string, string> {
  if (!details) return {}
  const result: Record<string, string> = {}
  for (const part of details.split(',')) {
    const trimmed = part.trim()
    const eq = trimmed.indexOf('=')
    if (eq === -1) continue
    result[trimmed.slice(0, eq).trim()] = trimmed.slice(eq + 1).trim()
  }
  return result
}

function memberName(
  userId: string | undefined,
  membersById: Map<string, FamilyMember>,
): string | undefined {
  if (!userId) return undefined
  const member = membersById.get(userId)
  if (!member) return undefined
  return `${member.firstName} ${member.lastName}`.trim()
}

export function formatAuditDetails(
  action: string,
  details: string | null | undefined,
  membersById: Map<string, FamilyMember>,
  categoryLabel?: (code: string) => string,
): string {
  if (!details) return '—'

  const parsed = parseDetails(details)
  const hasStructured = Object.keys(parsed).length > 0 && details.includes('=')

  if (action === 'SEARCH' && hasStructured) {
    const bits: string[] = []
    if (parsed.q) bits.push(`“${parsed.q}”`)
    if (parsed.category) {
      const label = categoryLabel?.(parsed.category) ?? titleCaseCode(parsed.category)
      bits.push(`in ${label}`)
    }
    if (parsed.groupId) bits.push('in a collection')
    if (bits.length === 0) return 'Opened credential list'
    return `Searched ${bits.join(' ')}`
  }

  if ((action === 'SHARE' || action === 'UNSHARE' || action === 'GROUP_ASSIGN' || action === 'GROUP_UNASSIGN') && hasStructured) {
    const name = memberName(parsed.user, membersById)
    const permission = parsed.permission ? ` (${parsed.permission})` : ''
    const group = parsed.group ? ` · ${parsed.group}` : ''
    if (action === 'SHARE') return `Shared with ${name ?? parsed.user ?? 'member'}${permission}`
    if (action === 'UNSHARE') return `Removed share for ${name ?? parsed.user ?? 'member'}`
    if (action === 'GROUP_ASSIGN') {
      return `Assigned ${name ?? parsed.user ?? 'member'}${permission}${group}`
    }
    return `Unassigned ${name ?? parsed.user ?? 'member'}${group}`
  }

  if ((action === 'GROUP_ITEM_ADD' || action === 'GROUP_ITEM_REMOVE') && hasStructured) {
    const group = parsed.group ?? 'group'
    const item = parsed.item
    if (action === 'GROUP_ITEM_ADD') {
      return item ? `Added “${item}” to ${group}` : `Added credential to ${group}`
    }
    return `Removed credential from ${group}`
  }

  if (action.startsWith('GROUP_') && !hasStructured) {
    return details
  }

  if (
    action === 'PASSWORD_UPDATED' ||
    action === 'PASSWORD_RESTORED' ||
    action === 'MOVED_TO_TRASH' ||
    action === 'RESTORED' ||
    action === 'PERMANENT_DELETE' ||
    action === 'PASSWORD_EXPIRY_UPDATED' ||
    action === 'QR_GENERATED' ||
    action === 'QR_REVOKED' ||
    action === 'QR_USED'
  ) {
    if (hasStructured) {
      const bits = Object.entries(parsed).map(([k, v]) => `${k}=${v}`)
      return bits.join(', ') || details
    }
    return details
  }

  // Legacy empty search rows
  if (action === 'SEARCH' && (details === 'q=, category=' || details === 'q=')) {
    return 'Opened credential list'
  }

  return details
}
