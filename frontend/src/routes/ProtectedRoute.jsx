import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { LoadingState } from '../components/LoadingState'
import { ShieldAlert } from 'lucide-react'

export function ProtectedRoute({ children, allowedRoles }) {
  const { user, loading } = useAuth()

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#F6F8FA]">
        <LoadingState message="Verifying session..." />
      </div>
    )
  }

  if (!user) {
    return <Navigate to="/login" replace />
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return (
      <div className="min-h-[60vh] flex items-center justify-center p-6">
        <div className="max-w-md w-full bg-white rounded-lg border border-slate-200 p-7 text-center shadow-card">
          <div className="w-10 h-10 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 flex items-center justify-center mx-auto mb-3">
            <ShieldAlert className="w-5 h-5" />
          </div>
          <h2 className="text-base font-semibold text-slate-900">Access Restricted</h2>
          <p className="mt-1.5 text-[13px] text-slate-600">
            Your role (<strong>{user.role}</strong>) does not have permission to view this page.
          </p>
          <Link to="/dashboard" className="btn-primary mt-5">
            Back to My Dashboard
          </Link>
        </div>
      </div>
    )
  }

  return children
}
