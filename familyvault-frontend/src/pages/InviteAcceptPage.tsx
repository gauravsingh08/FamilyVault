import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { familyApi } from '../api/familyApi'
import { useAuth } from '../auth/AuthContext'
import { AuthLayout } from './LoginPage'
import type { InvitationPreview } from '../types'

export function InviteAcceptPage() {
  const { token = '' } = useParams()
  const { user, syncSession } = useAuth()
  const navigate = useNavigate()
  const [preview, setPreview] = useState<InvitationPreview | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    if (!token) {
      setError('Missing invitation token')
      setLoading(false)
      return
    }
    void familyApi
      .previewInvitation(token)
      .then(setPreview)
      .catch((err: Error) => setError(err.message))
      .finally(() => setLoading(false))
  }, [token])

  async function acceptExisting() {
    setError('')
    try {
      await familyApi.acceptInvitation(token)
      await syncSession()
      navigate('/')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to accept invitation')
    }
  }

  if (loading) {
    return (
      <AuthLayout title="Invitation" subtitle="Loading invitation details…">
        <p className="text-[var(--fv-muted)]">Please wait…</p>
      </AuthLayout>
    )
  }

  if (error && !preview) {
    return (
      <AuthLayout title="Invitation" subtitle="This invite could not be opened.">
        <p className="text-sm text-[var(--fv-danger)]">{error}</p>
        <Link to="/login" className="mt-4 inline-block text-[var(--fv-accent)]">
          Go to login
        </Link>
      </AuthLayout>
    )
  }

  if (!preview) return null

  return (
    <AuthLayout
      title={`Join ${preview.familyName}`}
      subtitle={`You've been invited as ${preview.role}. Status: ${preview.status}`}
    >
      <div className="space-y-4">
        <p className="text-sm text-[var(--fv-muted)]">
          Invited email: <span className="text-[var(--fv-text)]">{preview.invitedEmail}</span>
        </p>
        <p className="text-sm text-[var(--fv-muted)]">
          Expires: {new Date(preview.expiresAt).toLocaleString()}
        </p>

        {preview.status !== 'PENDING' && (
          <p className="text-sm text-[var(--fv-danger)]">This invitation is {preview.status}.</p>
        )}

        {preview.status === 'PENDING' && preview.accountExists && user && (
          <button
            type="button"
            onClick={() => void acceptExisting()}
            className="w-full rounded bg-[var(--fv-accent)] px-4 py-3 font-medium text-[var(--fv-on-accent)]"
          >
            Accept and join family
          </button>
        )}

        {preview.status === 'PENDING' && preview.accountExists && !user && (
          <p className="text-sm text-[var(--fv-muted)]">
            Account exists.{' '}
            <Link
              to={`/login?invite=${encodeURIComponent(token)}`}
              className="text-[var(--fv-accent)] hover:underline"
            >
              Sign in
            </Link>{' '}
            then open this invitation link again.
          </p>
        )}

        {preview.status === 'PENDING' && !preview.accountExists && (
          <p className="text-sm text-[var(--fv-muted)]">
            No account yet.{' '}
            <Link
              to={`/register?invite=${encodeURIComponent(token)}`}
              className="text-[var(--fv-accent)] hover:underline"
            >
              Register to join
            </Link>
          </p>
        )}

        {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      </div>
    </AuthLayout>
  )
}
