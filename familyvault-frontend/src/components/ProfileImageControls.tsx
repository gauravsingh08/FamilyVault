import { useEffect, useRef, useState } from 'react'
import { profileApi } from '../api/profileApi'
import { useAuth } from '../auth/AuthContext'
import { MemberAvatar } from './MemberAvatar'

const MAX_BYTES = 5 * 1024 * 1024
const ALLOWED_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp'])

export function ProfileImageControls() {
  const { user, syncSession } = useAuth()
  const inputRef = useRef<HTMLInputElement>(null)
  const [imageUrl, setImageUrl] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')

  useEffect(() => {
    let cancelled = false
    async function load() {
      if (!user?.hasProfileImage) {
        setImageUrl(null)
        return
      }
      try {
        const result = await profileApi.getUrl()
        if (!cancelled) {
          setImageUrl(result.url)
        }
      } catch {
        if (!cancelled) {
          setImageUrl(null)
        }
      }
    }
    void load()
    return () => {
      cancelled = true
    }
  }, [user?.id, user?.hasProfileImage])

  async function handleFile(file: File | undefined) {
    if (!file) return
    setError('')
    setMessage('')
    if (!ALLOWED_TYPES.has(file.type)) {
      setError('Only JPEG, PNG, or WebP images are allowed.')
      return
    }
    if (file.size > MAX_BYTES) {
      setError('Image must be 5 MB or smaller.')
      return
    }
    setLoading(true)
    try {
      await profileApi.upload(file)
      await syncSession()
      const result = await profileApi.getUrl()
      setImageUrl(result.url)
      setMessage(user?.hasProfileImage ? 'Profile image replaced.' : 'Profile image uploaded.')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to upload profile image')
    } finally {
      setLoading(false)
      if (inputRef.current) {
        inputRef.current.value = ''
      }
    }
  }

  async function handleDelete() {
    if (!window.confirm('Remove your profile image?')) return
    setLoading(true)
    setError('')
    setMessage('')
    try {
      await profileApi.delete()
      setImageUrl(null)
      await syncSession()
      setMessage('Profile image removed.')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to delete profile image')
    } finally {
      setLoading(false)
    }
  }

  if (!user) return null

  return (
    <div className="space-y-2 rounded-lg border border-[var(--fv-sidebar-border)] px-3 py-3">
      <div className="flex items-center gap-3">
        <MemberAvatar
          userId={user.id}
          firstName={user.firstName}
          lastName={user.lastName}
          imageUrl={imageUrl}
          size="lg"
        />
        <div className="min-w-0">
          <p className="truncate text-sm font-medium text-[var(--fv-text)]">
            {user.firstName} {user.lastName}
          </p>
          <p className="truncate text-xs text-[var(--fv-muted)]">{user.email}</p>
        </div>
      </div>

      <input
        ref={inputRef}
        type="file"
        accept="image/jpeg,image/png,image/webp"
        className="hidden"
        onChange={(event) => void handleFile(event.target.files?.[0])}
      />

      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          disabled={loading}
          onClick={() => inputRef.current?.click()}
          className="rounded border border-[var(--fv-border)] px-2 py-1 text-xs text-[var(--fv-text)] hover:border-[var(--fv-accent)] disabled:opacity-50"
        >
          {user.hasProfileImage ? 'Replace' : 'Upload'}
        </button>
        {user.hasProfileImage && (
          <button
            type="button"
            disabled={loading}
            onClick={() => void handleDelete()}
            className="rounded border border-[var(--fv-border)] px-2 py-1 text-xs text-[var(--fv-danger)] disabled:opacity-50"
          >
            Delete
          </button>
        )}
      </div>

      {loading && <p className="text-xs text-[var(--fv-muted)]">Working…</p>}
      {error && <p className="text-xs text-[var(--fv-danger)]">{error}</p>}
      {message && <p className="text-xs text-[var(--fv-accent)]">{message}</p>}
    </div>
  )
}
