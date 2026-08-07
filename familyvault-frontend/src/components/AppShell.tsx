import { useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { useTheme } from '../theme/ThemeContext'

const navItems = [
  { to: '/', label: 'Dashboard', end: true, icon: DashboardIcon },
  { to: '/groups', label: 'Groups', end: false, icon: GroupsIcon },
  { to: '/members', label: 'Members', end: false, icon: MembersIcon },
  { to: '/health', label: 'Health', end: false, icon: HealthIcon },
  { to: '/trash', label: 'Trash', end: false, icon: TrashIcon },
  { to: '/audit', label: 'Audit', end: false, icon: AuditIcon },
] as const

export function AppShell() {
  const { user, activeFamilyId, setActiveFamilyId, logout } = useAuth()
  const { theme, toggleTheme } = useTheme()
  const [mobileOpen, setMobileOpen] = useState(false)
  const activeFamily = user?.families.find((f) => f.familyId === activeFamilyId)

  function closeMobile() {
    setMobileOpen(false)
  }

  return (
    <div className="app-bg">
      {mobileOpen && (
        <button
          type="button"
          aria-label="Close menu"
          className="fixed inset-0 z-30 bg-black/40 lg:hidden"
          onClick={closeMobile}
        />
      )}

      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-64 flex-col border-r border-[var(--fv-sidebar-border)] bg-[var(--fv-sidebar)] transition-transform duration-200 lg:translate-x-0 ${
          mobileOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="border-b border-[var(--fv-sidebar-border)] px-5 py-5">
          <Link to="/" onClick={closeMobile} className="block">
            <p className="text-xs font-semibold uppercase tracking-[0.22em] text-[var(--fv-accent)]">
              FamilyVault
            </p>
            <p className="mt-1 text-lg font-semibold tracking-tight text-[var(--fv-text)]">
              Secure vault
            </p>
          </Link>
        </div>

        <nav className="flex-1 space-y-1 px-3 py-4">
          {navItems.map(({ to, label, end, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              onClick={closeMobile}
              className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
            >
              <Icon />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="space-y-2 border-t border-[var(--fv-sidebar-border)] p-3">
          <button
            type="button"
            onClick={toggleTheme}
            className="nav-link w-full"
            aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} mode`}
          >
            {theme === 'dark' ? <SunIcon /> : <MoonIcon />}
            <span>{theme === 'dark' ? 'Light mode' : 'Dark mode'}</span>
          </button>

          <div className="rounded-lg px-3 py-2">
            <p className="truncate text-sm font-medium text-[var(--fv-text)]">
              {user?.firstName} {user?.lastName}
            </p>
            <p className="truncate text-xs text-[var(--fv-muted)]">
              {activeFamily ? `${activeFamily.familyName} · ${activeFamily.role}` : user?.email}
            </p>
          </div>

          <button
            type="button"
            onClick={() => void logout()}
            className="nav-link w-full text-[var(--fv-danger)] hover:text-[var(--fv-danger)]"
          >
            <LogoutIcon />
            <span>Log out</span>
          </button>
        </div>
      </aside>

      <div className="lg:pl-64">
        <header className="sticky top-0 z-20 border-b border-[var(--fv-border)] bg-[color-mix(in_srgb,var(--fv-sidebar)_88%,transparent)] backdrop-blur">
          <div className="flex items-center justify-between gap-4 px-4 py-3 sm:px-6">
            <div className="flex items-center gap-3">
              <button
                type="button"
                className="rounded-md border border-[var(--fv-border)] px-3 py-2 text-sm text-[var(--fv-text)] lg:hidden"
                onClick={() => setMobileOpen(true)}
                aria-label="Open menu"
              >
                Menu
              </button>
              <div className="hidden sm:block">
                <p className="text-sm font-medium text-[var(--fv-text)]">Workspace</p>
                <p className="text-xs text-[var(--fv-muted)]">
                  Manage credentials, members, and activity
                </p>
              </div>
            </div>

            {user && user.families.length > 0 && (
              <label className="flex min-w-0 items-center gap-2 text-sm text-[var(--fv-muted)]">
                <span className="hidden md:inline">Family</span>
                <select
                  value={activeFamilyId ?? ''}
                  onChange={(e) => setActiveFamilyId(e.target.value)}
                  className="max-w-[14rem] truncate rounded-md border border-[var(--fv-border)] bg-[var(--fv-panel)] px-3 py-2 text-[var(--fv-text)] outline-none focus:border-[var(--fv-accent)] sm:max-w-xs"
                >
                  {user.families.map((family) => (
                    <option key={family.familyId} value={family.familyId}>
                      {family.familyName} ({family.role})
                    </option>
                  ))}
                </select>
              </label>
            )}
          </div>
        </header>

        <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
          <Outlet />
        </main>
      </div>
    </div>
  )
}

function DashboardIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M4 13h7V4H4v9Zm9 7h7V11h-7v9ZM4 20h7v-5H4v5Zm9-11h7V4h-7v5Z"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  )
}

function GroupsIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M4 6h7v7H4V6Zm9 0h7v4h-7V6ZM4 15h7v3H4v-3Zm9-3h7v6h-7v-6Z"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  )
}

function MembersIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  )
}

function AuditIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M8 6h11M8 12h11M8 18h11M4 6h.01M4 12h.01M4 18h.01"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
      />
    </svg>
  )
}

function HealthIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M12 21s-7-4.5-7-10a4 4 0 0 1 7-2 4 4 0 0 1 7 2c0 5.5-7 10-7 10Z"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  )
}

function TrashIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  )
}

function SunIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <circle cx="12" cy="12" r="4" stroke="currentColor" strokeWidth="1.6" />
      <path
        d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
      />
    </svg>
  )
}

function MoonIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M21 14.5A8.5 8.5 0 0 1 9.5 3 7 7 0 1 0 21 14.5Z"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  )
}

function LogoutIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  )
}
