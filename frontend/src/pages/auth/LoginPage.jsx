import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { Activity, Building2, Lock, Mail, ShieldCheck } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { extractErrorMessage } from '../../services/api'

const DEV_ACCOUNTS = [
  { label: 'Admin', email: 'admin@mediintel.local' },
  { label: 'Doctor', email: 'dr.sharma@mediintel.local' },
  { label: 'Staff (Nurse)', email: 'nurse.anita@mediintel.local' },
  { label: 'Billing', email: 'billing.meera@mediintel.local' },
  { label: 'Patient', email: 'patient.arjun@mediintel.local' },
]

export function LoginPage() {
  const { user, login } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  if (user) {
    return <Navigate to="/dashboard" replace />
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (!email.trim() || !password) {
      setError('Email and password are required')
      return
    }
    setSubmitting(true)
    try {
      const loggedUser = await login({ email: email.trim(), password })
      showToast(`Welcome back, ${loggedUser.fullName}`)
      navigate('/dashboard')
    } catch (err) {
      const msg = extractErrorMessage(err, 'Invalid credentials')
      setError(msg)
      showToast(msg, 'error')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="min-h-screen flex flex-col lg:flex-row">
      <div className="hidden lg:flex lg:w-[46%] relative overflow-hidden bg-gradient-to-br from-[#061B23] via-[#0B3542] to-[#0F5C6E] bg-clinical-mesh text-white p-12 flex-col justify-between">
        <div className="pointer-events-none absolute -top-24 -right-24 w-96 h-96 rounded-full bg-teal-400/20 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-32 -left-20 w-80 h-80 rounded-full bg-cyan-400/15 blur-3xl" />

        <div className="relative z-10">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-white/12 border border-white/20 backdrop-blur-sm flex items-center justify-center shadow-lg">
              <Activity className="w-5 h-5 text-teal-300" />
            </div>
            <div>
              <p className="font-display font-bold text-lg tracking-tight">MediIntel AI</p>
              <p className="text-xs text-teal-200/80">Smart Hospital Management &amp; Intelligence</p>
            </div>
          </div>

          <div className="mt-16 max-w-lg space-y-5">
            <span className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/10 border border-white/15 text-[11px] font-semibold uppercase tracking-wider text-teal-200">
              Enterprise Clinical Operations
            </span>
            <h1 className="font-display text-3xl font-bold leading-tight tracking-tight">
              Modern Healthcare Workflows, Elevated by Operational AI
            </h1>
            <p className="text-sm text-teal-100/85 leading-relaxed">
              Unify appointments, transaction-safe ward bed allocations, diagnostics, billing, and natural-language hospital analytics in one calm, role-governed workspace.
            </p>

            <div className="grid grid-cols-2 gap-3 pt-4">
              {[
                { k: '5 Portals', v: 'Role-Enforced Access' },
                { k: '14 Modules', v: 'End-to-End Operations' },
                { k: '30 Ward Beds', v: 'ICU • General • Emergency' },
                { k: 'Gemini + ML', v: 'Live Charts & Forecasts' },
              ].map((stat) => (
                <div key={stat.k} className="p-3.5 rounded-2xl bg-white/8 border border-white/12 backdrop-blur-sm">
                  <p className="font-display text-sm font-bold text-white">{stat.k}</p>
                  <p className="text-[11px] text-teal-200/80 mt-0.5">{stat.v}</p>
                </div>
              ))}
            </div>
          </div>
        </div>

        <div className="relative z-10 space-y-2.5 border-t border-white/15 pt-6 text-xs text-teal-100/85">
          <div className="flex items-center gap-2.5">
            <ShieldCheck className="w-4 h-4 text-teal-300 shrink-0" />
            <span>BCrypt + JWT Authentication for Admin, Doctor, Staff, Billing &amp; Patient</span>
          </div>
          <div className="flex items-center gap-2.5">
            <Building2 className="w-4 h-4 text-teal-300 shrink-0" />
            <span>MediIntel Multispecialty Hospital • Production Clinical Suite</span>
          </div>
        </div>
      </div>

      <div className="relative flex-1 flex items-center justify-center p-5 sm:p-10 overflow-hidden bg-chat-canvas">
        <div className="pointer-events-none absolute -top-20 right-10 w-80 h-80 rounded-full bg-teal-400/15 blur-3xl" />
        <div className="pointer-events-none absolute bottom-0 left-10 w-72 h-72 rounded-full bg-sky-400/12 blur-3xl" />
        <div className="relative z-10 max-w-md w-full bg-white/95 backdrop-blur-md rounded-2xl shadow-lift border border-slate-200/80 p-7 sm:p-9 animate-fade-up">
          <div className="flex items-center gap-3 lg:hidden mb-6 pb-4 border-b border-slate-100">
            <div className="w-9 h-9 rounded-xl bg-gradient-to-br from-teal-500 to-[#0F5C6E] text-white flex items-center justify-center">
              <Activity className="w-4 h-4" />
            </div>
            <div>
              <p className="font-display text-sm font-bold text-slate-900">MediIntel AI</p>
              <p className="text-[11px] text-slate-500">Hospital Management Platform</p>
            </div>
          </div>

          <h2 className="font-display text-2xl font-bold text-slate-900 tracking-tight">Welcome back</h2>
          <p className="text-[13px] text-slate-500 mt-1 mb-6">
            Sign in with your hospital credentials to enter your workspace.
          </p>

          {error && (
            <div className="mb-4 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label className="field-label">Email Address</label>
              <div className="relative">
                <Mail className="w-4 h-4 text-slate-400 absolute left-3.5 top-3" />
                <input
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="name@mediintel.local"
                  className="field-input pl-10"
                  required
                />
              </div>
            </div>

            <div>
              <label className="field-label">Password</label>
              <div className="relative">
                <Lock className="w-4 h-4 text-slate-400 absolute left-3.5 top-3" />
                <input
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className="field-input pl-10"
                  required
                />
              </div>
            </div>

            <button type="submit" disabled={submitting} className="btn-primary w-full h-11 text-sm">
              {submitting ? 'Signing in...' : 'Sign In'}
            </button>
          </form>

          <div className="mt-7 pt-5 border-t border-slate-100">
            <p className="text-[11px] font-bold uppercase tracking-wider text-slate-400 mb-2.5">
              Quick-Fill Seeded Accounts (Password@123)
            </p>
            <div className="flex flex-wrap gap-1.5">
              {DEV_ACCOUNTS.map((acc) => {
                const selected = email === acc.email
                return (
                  <button
                    key={acc.email}
                    type="button"
                    onClick={() => {
                      setEmail(acc.email)
                      setPassword('Password@123')
                    }}
                    className={`px-3.5 py-1.5 text-xs font-medium rounded-full border transition-all ${
                      selected
                        ? 'bg-[#0F5C6E] text-white border-[#0F5C6E] shadow-sm'
                        : 'border-slate-200 bg-slate-50 hover:bg-[#F0F7F9] hover:border-[#CBE2E7] hover:text-[#0F5C6E] text-slate-700'
                    }`}
                  >
                    {acc.label}
                  </button>
                )
              })}
            </div>
          </div>

          <p className="mt-6 text-center text-xs text-slate-500">
            New patient?{' '}
            <Link to="/register" className="text-[#0F5C6E] font-semibold hover:underline">
              Create a patient portal account
            </Link>
          </p>
        </div>
      </div>
    </div>
  )
}
