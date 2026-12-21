import { useAuth } from '../context/AuthContext'
import { AdminDashboard } from './AdminDashboard'
import { DoctorDashboard } from './DoctorDashboard'
import { StaffDashboard } from './StaffDashboard'
import { BillingDashboard } from './BillingDashboard'
import { PatientDashboard } from './PatientDashboard'

export function RoleDashboardRouter() {
  const { user } = useAuth()

  switch (user?.role) {
    case 'ADMIN':
      return <AdminDashboard />
    case 'DOCTOR':
      return <DoctorDashboard />
    case 'STAFF':
      return <StaffDashboard />
    case 'BILLING':
      return <BillingDashboard />
    case 'PATIENT':
      return <PatientDashboard />
    default:
      return null
  }
}
