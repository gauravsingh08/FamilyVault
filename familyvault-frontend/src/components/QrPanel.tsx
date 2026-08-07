import { useEffect, useState } from 'react'
import QRCode from 'qrcode'
import type { QrToken } from '../types'

interface QrPanelProps {
  tokens: QrToken[]
  onGenerate: (type: 'WIFI' | 'URL' | 'SECURE_SHARE') => Promise<void>
  onRevoke: (qrId: string) => Promise<void>
  onRegenerate: (qrId: string) => Promise<void>
}

export function QrPanel({ tokens, onGenerate, onRevoke, onRegenerate }: QrPanelProps) {
  const [images, setImages] = useState<Record<string, string>>({})

  useEffect(() => {
    let cancelled = false
    async function render() {
      const next: Record<string, string> = {}
      for (const token of tokens) {
        if (!token.payload || token.revoked) continue
        next[token.id] = await QRCode.toDataURL(token.payload, { width: 180, margin: 1 })
      }
      if (!cancelled) setImages(next)
    }
    void render()
    return () => {
      cancelled = true
    }
  }, [tokens])

  return (
    <div className="space-y-4 rounded border border-[var(--fv-border)] bg-[var(--fv-panel)]/80 p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-medium text-[var(--fv-text)]">QR codes</h2>
          <p className="text-sm text-[var(--fv-muted)]">
            WiFi includes the WiFi standard payload. Website QR is URL-only. Secure share QR contains
            a temporary token, never username/password by default.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => void onGenerate('WIFI')}
            className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm"
          >
            WiFi QR
          </button>
          <button
            type="button"
            onClick={() => void onGenerate('URL')}
            className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm"
          >
            Website QR
          </button>
          <button
            type="button"
            onClick={() => void onGenerate('SECURE_SHARE')}
            className="rounded border border-[var(--fv-border)] px-3 py-2 text-sm"
          >
            Secure share QR
          </button>
        </div>
      </div>

      {tokens.length === 0 && <p className="text-sm text-[var(--fv-muted)]">No QR tokens yet.</p>}

      <div className="grid gap-4 md:grid-cols-2">
        {tokens.map((token) => (
          <div key={token.id} className="rounded border border-[var(--fv-border)] p-4">
            <p className="text-sm font-medium text-[var(--fv-text)]">{token.qrType}</p>
            <p className="text-xs text-[var(--fv-muted)]">
              Expires {new Date(token.expiresAt).toLocaleString()} · Uses {token.useCount}
              {token.maxUses != null ? `/${token.maxUses}` : ''}
              {token.revoked ? ' · REVOKED' : ''}
            </p>
            {images[token.id] && !token.revoked && (
              <img src={images[token.id]} alt={`${token.qrType} QR`} className="mt-3 rounded bg-white p-2" />
            )}
            {token.qrType === 'SECURE_SHARE' && !token.revoked && (
              <p className="mt-2 break-all text-xs text-[var(--fv-muted)]">
                Redeem: {window.location.origin}/qr/{token.token}
              </p>
            )}
            <div className="mt-3 flex gap-2">
              {!token.revoked && (
                <>
                  <button
                    type="button"
                    onClick={() => void onRevoke(token.id)}
                    className="text-sm text-[var(--fv-danger)]"
                  >
                    Revoke
                  </button>
                  <button
                    type="button"
                    onClick={() => void onRegenerate(token.id)}
                    className="text-sm text-[var(--fv-accent)]"
                  >
                    Regenerate
                  </button>
                </>
              )}
            </div>
          </div>
        ))}
      </div>
    </div>
  )
}
