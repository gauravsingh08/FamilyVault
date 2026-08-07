import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { CategoryProvider } from './categories/CategoryContext'
import { AppShell } from './components/AppShell'
import { AuditPage } from './pages/AuditPage'
import { DashboardPage } from './pages/DashboardPage'
import { GroupDetailPage } from './pages/GroupDetailPage'
import { GroupsPage } from './pages/GroupsPage'
import { HealthPage } from './pages/HealthPage'
import { InviteAcceptPage } from './pages/InviteAcceptPage'
import { LoginPage } from './pages/LoginPage'
import { MembersPage } from './pages/MembersPage'
import { QrRedeemPage } from './pages/QrRedeemPage'
import { RegisterPage } from './pages/RegisterPage'
import { TrashPage } from './pages/TrashPage'
import { NewVaultItemPage, VaultItemPage } from './pages/VaultItemPage'
import { ThemeProvider } from './theme/ThemeContext'

function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/invite/:token" element={<InviteAcceptPage />} />
            <Route path="/qr/:token" element={<QrRedeemPage />} />
            <Route element={<ProtectedRoute />}>
              <Route
                element={
                  <CategoryProvider>
                    <AppShell />
                  </CategoryProvider>
                }
              >
                <Route index element={<DashboardPage />} />
                <Route path="members" element={<MembersPage />} />
                <Route path="groups" element={<GroupsPage />} />
                <Route path="groups/:id" element={<GroupDetailPage />} />
                <Route path="items/new" element={<NewVaultItemPage />} />
                <Route path="items/:id" element={<VaultItemPage />} />
                <Route path="trash" element={<TrashPage />} />
                <Route path="health" element={<HealthPage />} />
                <Route path="audit" element={<AuditPage />} />
              </Route>
            </Route>
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </ThemeProvider>
  )
}

export default App
