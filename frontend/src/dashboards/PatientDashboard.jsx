import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Bell, CalendarDays, CreditCard, FileHeart, FlaskConical, User } from 'lucide-react'
import {
  appointmentsApi,
  billingApi,
  diagnosticsApi,
  medicalRecordsApi,
  notificationsApi,
  patientsApi,
} from '../services/hospitalApi'
import { SectionCard } from '../components/SectionCard'
import { StatCard } from '../components/StatCard'
import { StatusBadge } from '../components/StatusBadge'
import { LoadingState } from '../components/LoadingState'

export function PatientDashboard() {
  const [loading, setLoading] = useState(true)
  const [profile, setProfile] = useState(null)
  const [appointments, setAppointments] = useState([])
  const [records, setRecords] = useState([])
  const [tests, setTests] = useState([])
  const [bills, setBills] = useState([])
  const [notifications, setNotifications] = useState([])

  useEffect(() => {
    Promise.all([
      patientsApi.getMe(),
      appointmentsApi.list({ page: 0, size: 10 }),
      medicalRecordsApi.list({ page: 0, size: 5 }),
      diagnosticsApi.listTests({ page: 0, size: 6 }),
      billingApi.list({ page: 0, size: 10 }),
      notificationsApi.list({ page: 0, size: 5 }).catch(() => ({ content: [] })),
    ])
      .then(([prof, appts, recs, diags, b, notifs]) => {
        setProfile(prof)
        setAppointments(appts.content || [])
        setRecords(recs.content || [])
        setTests(diags.content || [])
        setBills(b.content || [])
        setNotifications(notifs.content || [])
      })
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <LoadingState message="Loading your patient portal..." />

  const activeAppts = appointments.filter((a) => a.status === 'SCHEDULED' || a.status === 'CONFIRMED').length
  const unpaidTotal = bills.reduce((sum, b) => sum + Number(b.balanceDue || 0), 0)
  const prescriptions = records.flatMap((r) =>
    (r.prescriptions || []).map((rx) => ({ ...rx, doctorName: r.doctorName })),
  )

  return (
    <div className="space-y-6 animate-fade-up">
      <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-[#0A313D] via-[#0F5C6E] to-[#06B6D4] bg-clinical-mesh text-white p-6 sm:p-7 shadow-lift">
        <div className="pointer-events-none absolute -right-12 -top-12 w-64 h-64 rounded-full bg-cyan-300/20 blur-3xl" />
        <div className="pointer-events-none absolute left-1/3 -bottom-16 w-56 h-56 rounded-full bg-teal-400/15 blur-2xl" />
        <div className="relative z-10 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white/12 border border-white/15 text-[11px] font-semibold uppercase tracking-wider text-teal-200">
              Personal Health Portal
            </span>
            <h2 className="font-display text-2xl sm:text-3xl font-bold tracking-tight mt-2.5">
              {profile ? `Hello, ${profile.fullName}` : 'Patient Health Portal'}
            </h2>
            <p className="text-xs sm:text-[13px] text-teal-100/85 mt-1 max-w-2xl">
              Book specialist consultations, review prescriptions and laboratory updates, or manage billing statements.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 shrink-0">
            <Link to="/ai-intelligence" className="inline-flex items-center gap-1.5 h-10 px-4 rounded-full bg-white/12 hover:bg-white/20 border border-white/20 text-white text-xs font-semibold backdrop-blur-sm transition-all">
              AI Care Assistant
            </Link>
            <Link to="/appointments" className="inline-flex items-center gap-1.5 h-10 px-5 rounded-full bg-white text-[#0F5C6E] hover:bg-teal-50 text-xs font-bold shadow-md transition-all">
              Book Appointment
            </Link>
          </div>
        </div>
      </div>

      {profile && (
        <div className="bg-white/95 border border-slate-200/80 rounded-2xl shadow-card p-5 flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3.5">
            <div className="w-11 h-11 rounded-2xl bg-gradient-to-br from-[#F0F7F9] to-cyan-50 border border-[#CBE2E7] text-[#0F5C6E] flex items-center justify-center shrink-0">
              <User className="w-5 h-5" />
            </div>
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-display text-sm font-bold text-slate-900">{profile.fullName}</span>
                <span className="font-mono text-xs font-semibold text-[#0F5C6E] bg-[#F0F7F9] border border-[#CBE2E7] px-2.5 py-0.5 rounded-full">
                  {profile.patientCode}
                </span>
              </div>
              <p className="text-xs text-slate-500 mt-0.5">
                {profile.age ?? '—'} yrs • {profile.gender} • Blood Group:{' '}
                <strong className="text-slate-700">{profile.bloodGroup || 'Not recorded'}</strong>
                {profile.emergencyContactName ? ` • Emergency: ${profile.emergencyContactName}` : ''}
              </p>
            </div>
          </div>
          {profile.allergies && (
            <div className="px-3.5 py-1.5 rounded-full bg-rose-50 border border-rose-200 text-xs text-rose-800">
              <strong>Allergies:</strong> {profile.allergies}
            </div>
          )}
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          title="Active Appointments"
          value={`${activeAppts} / 4`}
          progress={(activeAppts / 4) * 100}
          subtitle="Maximum 4 concurrent active"
          icon={CalendarDays}
          accent="sky"
        />
        <StatCard title="Medical Records" value={records.length} subtitle={`${prescriptions.length} prescription item(s)`} icon={FileHeart} accent="emerald" />
        <StatCard title="Laboratory Tests" value={tests.length} subtitle="Ordered diagnostics" icon={FlaskConical} accent="neutral" />
        <StatCard
          title="Balance Due"
          value={`₹${unpaidTotal.toLocaleString()}`}
          subtitle={unpaidTotal > 0 ? 'Pending settlement' : 'All bills settled'}
          icon={CreditCard}
          accent={unpaidTotal > 0 ? 'rose' : 'emerald'}
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="My Appointments"
          action={<Link to="/appointments" className="text-xs font-medium text-[#0F5C6E] hover:underline">Manage</Link>}
          noPadding
          className="lg:col-span-7"
        >
          {appointments.length === 0 ? (
            <div className="p-5 text-xs text-slate-500">No appointments booked yet.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Doctor</th>
                    <th>Date &amp; Time</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {appointments.slice(0, 5).map((a) => (
                    <tr key={a.id}>
                      <td>
                        <p className="font-medium text-slate-900">{a.doctorName}</p>
                        <p className="text-[11px] text-slate-500">{a.departmentName}</p>
                      </td>
                      <td className="tabular-nums text-slate-600">
                        {a.appointmentDate} • {String(a.startTime).slice(0, 5)}
                      </td>
                      <td><StatusBadge value={a.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </SectionCard>

        <SectionCard
          title="Notifications"
          action={
            <Link to="/notifications" className="text-xs font-medium text-[#0F5C6E] hover:underline flex items-center gap-1">
              <Bell className="w-3.5 h-3.5" /> View All
            </Link>
          }
          className="lg:col-span-5"
        >
          {notifications.length === 0 ? (
            <p className="text-xs text-slate-500">No recent notifications.</p>
          ) : (
            <div className="space-y-2">
              {notifications.map((n) => (
                <div
                  key={n.id}
                  className={`p-3 rounded-xl border text-xs ${
                    n.isRead ? 'border-slate-200 bg-white' : 'border-[#CBE2E7] bg-[#F0F7F9]/60'
                  }`}
                >
                  <p className="font-semibold text-slate-900">{n.title}</p>
                  <p className="text-slate-600 mt-0.5">{n.message}</p>
                </div>
              ))}
            </div>
          )}
        </SectionCard>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="Prescriptions & Clinical Records"
          action={<Link to="/medical-records" className="text-xs font-medium text-[#0F5C6E] hover:underline">View All</Link>}
          className="lg:col-span-6"
        >
          {prescriptions.length === 0 && records.length === 0 ? (
            <p className="text-xs text-slate-500">No consultation records or prescriptions found.</p>
          ) : (
            <div className="space-y-2.5">
              {prescriptions.slice(0, 4).map((rx, idx) => (
                <div key={`${rx.medicationName}-${idx}`} className="p-3 rounded-xl border border-slate-200 bg-slate-50/70 text-xs flex items-center justify-between gap-3">
                  <div>
                    <p className="font-semibold text-slate-900">{rx.medicationName}</p>
                    <p className="text-slate-600">
                      {rx.dosage} • {rx.frequency} • {rx.durationDays} days
                    </p>
                  </div>
                  <span className="text-slate-500 shrink-0">{rx.doctorName}</span>
                </div>
              ))}
              {prescriptions.length === 0 &&
                records.slice(0, 3).map((r) => (
                  <div key={r.id} className="p-3 rounded-xl border border-slate-200 bg-slate-50/70 text-xs">
                    <p className="font-semibold text-slate-900">{r.diagnosis}</p>
                    <p className="text-slate-500 mt-0.5">Attended by {r.doctorName}</p>
                  </div>
                ))}
            </div>
          )}
        </SectionCard>

        <SectionCard
          title="Lab Reports & Recent Bills"
          action={<Link to="/billing" className="text-xs font-medium text-[#0F5C6E] hover:underline">Billing</Link>}
          className="lg:col-span-6"
        >
          <div className="space-y-4">
            <div>
              <div className="flex items-center justify-between mb-2">
                <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">Laboratory Reports</p>
                <Link to="/diagnostics" className="text-xs font-medium text-[#0F5C6E] hover:underline">All Reports</Link>
              </div>
              {tests.length === 0 ? (
                <p className="text-xs text-slate-500">No laboratory tests ordered.</p>
              ) : (
                <div className="space-y-1.5">
                  {tests.slice(0, 3).map((t) => (
                    <div key={t.id} className="flex items-center justify-between px-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-50/60 text-xs">
                      <span className="font-medium text-slate-900">{t.testName}</span>
                      <StatusBadge value={t.status} />
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="pt-3 border-t border-slate-100">
              <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-2">Recent Invoices</p>
              {bills.length === 0 ? (
                <p className="text-xs text-slate-500">No invoices available.</p>
              ) : (
                <div className="space-y-1.5">
                  {bills.slice(0, 3).map((b) => (
                    <div key={b.id} className="flex items-center justify-between px-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-50/60 text-xs">
                      <div>
                        <span className="font-mono font-semibold text-slate-900">{b.billNumber}</span>
                        <span className="text-slate-500 tabular-nums">
                          {' '}• Total ₹{Number(b.totalAmount).toLocaleString()} (Due ₹{Number(b.balanceDue).toLocaleString()})
                        </span>
                      </div>
                      <StatusBadge value={b.paymentStatus} />
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </SectionCard>
      </div>
    </div>
  )
}
