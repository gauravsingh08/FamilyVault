import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

export function LoginPage() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const inviteToken = searchParams.get('invite') || ''
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  if (user) {
    return <Navigate to={inviteToken ? `/invite/${inviteToken}` : '/'} replace />
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError('')
    setLoading(true)
    try {
      await login({ email, password })
      navigate(inviteToken ? `/invite/${inviteToken}` : '/')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Login failed')
    } finally {
      setLoading(false)
    }
  }

  return (
    <AuthLayout
      title="Welcome back"
      subtitle="Sign in to your family vault."
      footer={
        <>
          New here?{' '}
          <Link to="/register" className="text-[var(--fv-accent)] hover:underline">
            Create an account
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <input
          required
          type="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          placeholder="Email"
          className="field-input w-full"
        />
        <input
          required
          type="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          placeholder="Password"
          className="field-input w-full"
        />
        {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
        <button
          type="submit"
          disabled={loading}
          className="w-full rounded bg-[var(--fv-accent)] px-4 py-3 font-medium text-[var(--fv-on-accent)] disabled:opacity-60"
        >
          {loading ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
    </AuthLayout>
  )
}

export function AuthLayout({
  title,
  subtitle,
  footer,
  children,
}: {
  title: string
  subtitle: string
  footer?: React.ReactNode
  children: React.ReactNode
}) {
  return (
    <div className="app-bg flex items-center justify-center px-4">
      <div className="w-full max-w-md">
        <p className="mb-2 text-sm uppercase tracking-[0.28em] text-[var(--fv-accent)]">FamilyVault</p>
        <h1 className="mb-2 text-4xl font-semibold text-[var(--fv-text)]">{title}</h1>
        <p className="mb-8 text-[var(--fv-muted)]">{subtitle}</p>
        <div className="rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/90 p-6 shadow-sm">
          {children}
        </div>
        {footer && <p className="mt-6 text-center text-sm text-[var(--fv-muted)]">{footer}</p>}
      </div>
    </div>
  )
}
