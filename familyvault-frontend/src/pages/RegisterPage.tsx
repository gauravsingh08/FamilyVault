import { useEffect, useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom'
import { familyApi } from '../api/familyApi'
import { useAuth } from '../auth/AuthContext'
import { AuthLayout } from './LoginPage'
import type { InvitationPreview } from '../types'

export function RegisterPage() {
  const { user, register } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const inviteToken = searchParams.get('invite') || ''
  const [invite, setInvite] = useState<InvitationPreview | null>(null)
  const [form, setForm] = useState({
    email: '',
    password: '',
    firstName: '',
    lastName: '',
    familyName: '',
  })
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (!inviteToken) return
    void familyApi
      .previewInvitation(inviteToken)
      .then((preview) => {
        setInvite(preview)
        setForm((prev) => ({ ...prev, email: preview.invitedEmail }))
      })
      .catch((err: Error) => setError(err.message))
  }, [inviteToken])

  if (user && !inviteToken) {
    return <Navigate to="/" replace />
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError('')
    setLoading(true)
    try {
      await register({
        email: form.email,
        password: form.password,
        firstName: form.firstName,
        lastName: form.lastName,
        familyName: inviteToken ? undefined : form.familyName,
        invitationToken: inviteToken || undefined,
      })
      navigate('/')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Registration failed')
    } finally {
      setLoading(false)
    }
  }

  return (
    <AuthLayout
      title={invite ? `Join ${invite.familyName}` : 'Create your vault'}
      subtitle={
        invite
          ? `Register to accept your ${invite.role} invitation.`
          : 'Register and start a family credential space.'
      }
      footer={
        <>
          Already have an account?{' '}
          <Link to="/login" className="text-[var(--fv-accent)] hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-3">
        <div className="grid grid-cols-2 gap-3">
          <input
            required
            value={form.firstName}
            onChange={(e) => setForm({ ...form, firstName: e.target.value })}
            placeholder="First name"
            className="field-input"
          />
          <input
            required
            value={form.lastName}
            onChange={(e) => setForm({ ...form, lastName: e.target.value })}
            placeholder="Last name"
            className="field-input"
          />
        </div>
        {!inviteToken && (
          <input
            required
            value={form.familyName}
            onChange={(e) => setForm({ ...form, familyName: e.target.value })}
            placeholder="Family name"
            className="field-input w-full"
          />
        )}
        <input
          required
          type="email"
          value={form.email}
          onChange={(e) => setForm({ ...form, email: e.target.value })}
          placeholder="Email"
          className="field-input w-full"
          readOnly={Boolean(inviteToken)}
        />
        <input
          required
          type="password"
          minLength={8}
          value={form.password}
          onChange={(e) => setForm({ ...form, password: e.target.value })}
          placeholder="Password (min 8 chars)"
          className="field-input w-full"
        />
        {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
        <button
          type="submit"
          disabled={loading}
          className="w-full rounded bg-[var(--fv-accent)] px-4 py-3 font-medium text-[var(--fv-on-accent)] disabled:opacity-60"
        >
          {loading ? 'Creating…' : inviteToken ? 'Register & join' : 'Create account'}
        </button>
      </form>
    </AuthLayout>
  )
}
