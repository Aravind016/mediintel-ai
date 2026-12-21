import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { Activity, ArrowLeft } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { extractErrorMessage } from '../../services/api'

export function RegisterPage() {
  const { user, register } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()
  const [form, setForm] = useState({
    fullName: '',
    email: '',
    password: '',
    phone: '',
    gender: 'MALE',
    age: '',
    bloodGroup: '',
    address: '',
    emergencyContactName: '',
    emergencyContactPhone: '',
  })
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  if (user) {
    return <Navigate to="/dashboard" replace />
  }

  const updateField = (key, val) => setForm((prev) => ({ ...prev, [key]: val }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (form.password.length < 8) {
      setError('Password must be at least 8 characters long')
      return
    }
    setSubmitting(true)
    try {
      const payload = {
        ...form,
        age: form.age ? Number(form.age) : null,
        bloodGroup: form.bloodGroup || null,
      }
      const created = await register(payload)
      showToast(`Registered! Patient ID: ${created.patientCode}`)
      navigate('/dashboard')
    } catch (err) {
      const msg = extractErrorMessage(err, 'Registration failed')
      setError(msg)
      showToast(msg, 'error')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="relative min-h-screen overflow-hidden bg-chat-canvas py-10 px-4">
      <div className="pointer-events-none absolute -top-24 right-10 w-96 h-96 rounded-full bg-teal-400/15 blur-3xl" />
      <div className="pointer-events-none absolute bottom-0 left-0 w-80 h-80 rounded-full bg-sky-400/12 blur-3xl" />
      <div className="relative z-10 max-w-2xl mx-auto animate-fade-up">
        <div className="flex items-center justify-between mb-6">
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-xl bg-gradient-to-br from-teal-500 to-[#0F5C6E] text-white flex items-center justify-center shadow-sm">
              <Activity className="w-4 h-4" />
            </div>
            <div>
              <p className="font-display text-sm font-bold text-slate-900">MediIntel AI</p>
              <p className="text-[11px] text-slate-500">Patient Portal Registration</p>
            </div>
          </div>
          <Link to="/login" className="btn-secondary">
            <ArrowLeft className="w-3.5 h-3.5" /> Back to Sign In
          </Link>
        </div>

        <div className="relative overflow-hidden bg-white/95 backdrop-blur-md rounded-2xl shadow-lift border border-slate-200/80 p-7 sm:p-9">
          <div className="absolute inset-x-0 top-0 h-1.5 bg-gradient-to-r from-[#0F5C6E] via-teal-500 to-cyan-500" />
          <div className="pb-5 mb-6 border-b border-slate-100">
            <h1 className="font-display text-2xl font-bold text-slate-900 tracking-tight">Patient Self-Registration</h1>
            <p className="text-[13px] text-slate-500 mt-1">
              Register to book appointments, access prescriptions, lab reports, and billing statements.
            </p>
          </div>

          {error && (
            <div className="mb-5 p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs font-medium text-rose-800">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-6">
            <div>
              <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-3">
                Account Information
              </h2>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="sm:col-span-2">
                  <label className="field-label">Full Name *</label>
                  <input
                    type="text"
                    required
                    minLength={2}
                    value={form.fullName}
                    onChange={(e) => updateField('fullName', e.target.value)}
                    className="field-input"
                  />
                </div>

                <div>
                  <label className="field-label">Email *</label>
                  <input
                    type="email"
                    required
                    value={form.email}
                    onChange={(e) => updateField('email', e.target.value)}
                    className="field-input"
                  />
                </div>

                <div>
                  <label className="field-label">Password (min 8 chars) *</label>
                  <input
                    type="password"
                    required
                    minLength={8}
                    value={form.password}
                    onChange={(e) => updateField('password', e.target.value)}
                    className="field-input"
                  />
                </div>
              </div>
            </div>

            <div className="pt-4 border-t border-slate-200/80">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-3">
                Demographics &amp; Emergency Contact
              </h2>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="field-label">Phone</label>
                  <input
                    type="text"
                    value={form.phone}
                    onChange={(e) => updateField('phone', e.target.value)}
                    className="field-input"
                  />
                </div>

                <div>
                  <label className="field-label">Gender *</label>
                  <select
                    value={form.gender}
                    onChange={(e) => updateField('gender', e.target.value)}
                    className="field-select w-full"
                  >
                    <option value="MALE">Male</option>
                    <option value="FEMALE">Female</option>
                    <option value="OTHER">Other</option>
                  </select>
                </div>

                <div>
                  <label className="field-label">Age</label>
                  <input
                    type="number"
                    min={0}
                    max={130}
                    value={form.age}
                    onChange={(e) => updateField('age', e.target.value)}
                    className="field-input"
                  />
                </div>

                <div>
                  <label className="field-label">Blood Group</label>
                  <select
                    value={form.bloodGroup}
                    onChange={(e) => updateField('bloodGroup', e.target.value)}
                    className="field-select w-full"
                  >
                    <option value="">Select...</option>
                    {['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'].map((bg) => (
                      <option key={bg} value={bg}>
                        {bg}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="sm:col-span-2">
                  <label className="field-label">Address</label>
                  <input
                    type="text"
                    value={form.address}
                    onChange={(e) => updateField('address', e.target.value)}
                    className="field-input"
                  />
                </div>

                <div>
                  <label className="field-label">Emergency Contact Name</label>
                  <input
                    type="text"
                    value={form.emergencyContactName}
                    onChange={(e) => updateField('emergencyContactName', e.target.value)}
                    className="field-input"
                  />
                </div>

                <div>
                  <label className="field-label">Emergency Contact Phone</label>
                  <input
                    type="text"
                    value={form.emergencyContactPhone}
                    onChange={(e) => updateField('emergencyContactPhone', e.target.value)}
                    className="field-input"
                  />
                </div>
              </div>
            </div>

            <div className="pt-2 flex flex-col sm:flex-row items-center justify-between gap-3">
              <p className="text-xs text-slate-600">
                Already registered?{' '}
                <Link to="/login" className="text-[#0F5C6E] font-semibold hover:underline">
                  Sign in
                </Link>
              </p>
              <button type="submit" disabled={submitting} className="btn-primary rounded-full w-full sm:w-auto px-6 h-10">
                {submitting ? 'Creating Account...' : 'Register as Patient'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  )
}
