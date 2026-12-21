import { Navigate, Route, Routes } from 'react-router-dom'
import { ProtectedRoute } from './ProtectedRoute'
import { DashboardLayout } from '../layouts/DashboardLayout'
import { LoginPage } from '../pages/auth/LoginPage'
import { RegisterPage } from '../pages/auth/RegisterPage'
import { RoleDashboardRouter } from '../dashboards/RoleDashboardRouter'
import { UsersPage } from '../pages/modules/UsersPage'
import { PatientsPage } from '../pages/modules/PatientsPage'
import { DoctorsPage } from '../pages/modules/DoctorsPage'
import { AppointmentsPage } from '../pages/modules/AppointmentsPage'
import { BedsAdmissionsPage } from '../pages/modules/BedsAdmissionsPage'
import { DiagnosticsPage } from '../pages/modules/DiagnosticsPage'
import { EquipmentPage } from '../pages/modules/EquipmentPage'
import { InventoryPage } from '../pages/modules/InventoryPage'
import { MedicalRecordsPage } from '../pages/modules/MedicalRecordsPage'
import { BillingPage } from '../pages/modules/BillingPage'
import { NotificationsPage } from '../pages/modules/NotificationsPage'
import { AdminAuditSettingsPage } from '../pages/modules/AdminAuditSettingsPage'
import { ProfilePage } from '../pages/modules/ProfilePage'
import { AiHubPlaceholderPage } from '../pages/modules/AiHubPlaceholderPage'

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />

      <Route
        path="/"
        element={
          <ProtectedRoute>
            <DashboardLayout />
          </ProtectedRoute>
        }
      >
        <Route index element={<Navigate to="/dashboard" replace />} />
        <Route path="dashboard" element={<RoleDashboardRouter />} />
        <Route
          path="users"
          element={
            <ProtectedRoute allowedRoles={['ADMIN']}>
              <UsersPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="patients"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'DOCTOR', 'STAFF', 'BILLING']}>
              <PatientsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="doctors"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'DOCTOR', 'STAFF', 'PATIENT']}>
              <DoctorsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="appointments"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'DOCTOR', 'STAFF', 'PATIENT']}>
              <AppointmentsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="beds-admissions"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'STAFF', 'PATIENT']}>
              <BedsAdmissionsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="diagnostics"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'DOCTOR', 'STAFF', 'PATIENT']}>
              <DiagnosticsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="equipment"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'STAFF']}>
              <EquipmentPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="inventory"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'STAFF']}>
              <InventoryPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="medical-records"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'DOCTOR', 'PATIENT']}>
              <MedicalRecordsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="billing"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'BILLING', 'PATIENT']}>
              <BillingPage />
            </ProtectedRoute>
          }
        />
        <Route path="notifications" element={<NotificationsPage />} />
        <Route
          path="ai-intelligence"
          element={
            <ProtectedRoute allowedRoles={['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT']}>
              <AiHubPlaceholderPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="admin-audit"
          element={
            <ProtectedRoute allowedRoles={['ADMIN']}>
              <AdminAuditSettingsPage />
            </ProtectedRoute>
          }
        />
        <Route path="profile" element={<ProfilePage />} />
      </Route>

      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  )
}
