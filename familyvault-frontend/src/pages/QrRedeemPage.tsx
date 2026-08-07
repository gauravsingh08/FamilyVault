import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { vaultApi } from '../api/vaultApi'
import { AuthLayout } from './LoginPage'
import type { QrRedeem } from '../types'

export function QrRedeemPage() {
  const { token = '' } = useParams()
  const [data, setData] = useState<QrRedeem | null>(null)
  const [error, setError] = useState('')
  const [showSecret, setShowSecret] = useState(false)

  useEffect(() => {
    void vaultApi
      .redeemQr(token)
      .then(setData)
      .catch((err: Error) => setError(err.message))
  }, [token])

  return (
    <AuthLayout title="Secure share" subtitle="Temporary credential access via QR token.">
      {error && <p className="text-sm text-[var(--fv-danger)]">{error}</p>}
      {data && (
        <div className="space-y-3">
          <p className="text-lg font-medium text-[var(--fv-text)]">{data.title}</p>
          <p className="text-sm text-[var(--fv-muted)]">Username: {data.username || '—'}</p>
          <div className="flex flex-wrap items-center gap-3">
            <code className="rounded bg-[var(--fv-surface)] px-3 py-2 text-[var(--fv-text)]">
              {showSecret ? data.secret : '••••••••••••'}
            </code>
            <button
              type="button"
              onClick={() => setShowSecret((v) => !v)}
              className="text-sm text-[var(--fv-accent)]"
            >
              {showSecret ? 'Hide' : 'Reveal'}
            </button>
          </div>
          {data.url && (
            <a href={data.url} className="text-sm text-[var(--fv-accent)] hover:underline">
              {data.url}
            </a>
          )}
          <Link to="/login" className="mt-4 inline-block text-sm text-[var(--fv-muted)]">
            Go to FamilyVault
          </Link>
        </div>
      )}
    </AuthLayout>
  )
}
