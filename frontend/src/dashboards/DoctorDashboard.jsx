import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Bell, CalendarClock, CalendarDays, CheckCircle2, FileHeart, FlaskConical, Users } from 'lucide-react'
import {
  appointmentsApi,
  diagnosticsApi,
  doctorsApi,
  medicalRecordsApi,
  notificationsApi,
  patientsApi,
  schedulesApi,
} from '../services/hospitalApi'
import { SectionCard } from '../components/SectionCard'
import { StatCard } from '../components/StatCard'
import { StatusBadge } from '../components/StatusBadge'
import { LoadingState } from '../components/LoadingState'
import { useToast } from '../context/ToastContext'
import { extractErrorMessage } from '../services/api'

function todayIsoLocal() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

export function DoctorDashboard() {
  const { showToast } = useToast()
  const [loading, setLoading] = useState(true)
  const [profile, setProfile] = useState(null)
  const [workload, setWorkload] = useState(null)
  const [appointments, setAppointments] = useState([])
  const [assignedPatients, setAssignedPatients] = useState([])
  const [records, setRecords] = useState([])
  const [tests, setTests] = useState([])
  const [schedules, setSchedules] = useState([])
  const [alerts, setAlerts] = useState([])

  const loadData = async () => {
    try {
      const me = await doctorsApi.getMe()
      setProfile(me)
      const [wl, appts, pats, recs, diags, sch, notifs] = await Promise.all([
        doctorsApi.getWorkload(me.id),
        appointmentsApi.list({ page: 0, size: 15 }),
        patientsApi.list({ assignedOnly: true, page: 0, size: 5 }),
        medicalRecordsApi.list({ page: 0, size: 5 }),
        diagnosticsApi.listTests({ page: 0, size: 6 }),
        schedulesApi.listByDoctor(me.id),
        notificationsApi.list({ unreadOnly: true, page: 0, size: 5 }),
      ])
      setWorkload(wl)
      setAppointments(appts.content || [])
      setAssignedPatients(pats.content || [])
      setRecords(recs.content || [])
      setTests(diags.content || [])
      setSchedules(sch || [])
      setAlerts(notifs.content || [])
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to load doctor dashboard'), 'error')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadData()
  }, [])

  const toggleAvailability = async () => {
    if (!profile) return
    try {
      const updated = await doctorsApi.updateAvailability(profile.id, !profile.isAvailable)
      setProfile(updated)
      showToast(`Availability updated to ${updated.isAvailable ? 'Available' : 'Unavailable'}`)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  if (loading) return <LoadingState message="Loading clinician workspace..." />

  const today = todayIsoLocal()
  const todaysAppts = appointments.filter((a) => a.appointmentDate === today)
  const queueAppts = todaysAppts.length > 0 ? todaysAppts : appointments.slice(0, 6)
  const pendingLabCount = tests.filter((t) => t.status !== 'COMPLETED' && t.status !== 'CANCELLED').length
  const recentPrescriptions = records.flatMap((r) =>
    (r.prescriptions || []).map((rx) => ({ ...rx, patientName: r.patientName, visitDate: r.createdAt })),
  )

  return (
    <div className="space-y-6 animate-fade-up">
      <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-[#092938] via-[#0D536B] to-[#0284C7] bg-clinical-mesh text-white p-6 sm:p-7 shadow-lift">
        <div className="pointer-events-none absolute -right-12 -top-12 w-64 h-64 rounded-full bg-sky-300/20 blur-3xl" />
        <div className="pointer-events-none absolute left-1/3 -bottom-16 w-56 h-56 rounded-full bg-teal-400/15 blur-2xl" />
        <div className="relative z-10 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white/12 border border-white/15 text-[11px] font-semibold uppercase tracking-wider text-teal-200">
                Clinician Workspace
              </span>
              <StatusBadge value={profile?.isAvailable ? 'AVAILABLE' : 'INACTIVE'} />
            </div>
            <h2 className="font-display text-2xl sm:text-3xl font-bold tracking-tight mt-2.5">
              {profile ? profile.fullName : 'Doctor Workspace'}
            </h2>
            <p className="text-xs sm:text-[13px] text-teal-100/85 mt-1">
              {profile
                ? `${profile.departmentName} • ${profile.specialization} — Personal schedule, assigned patients, and lab orders`
                : 'Personal schedule, appointments, assigned patients, and clinical alerts'}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 shrink-0">
            <Link to="/doctors" className="inline-flex items-center gap-1.5 h-10 px-4 rounded-full bg-white/12 hover:bg-white/20 border border-white/20 text-white text-xs font-semibold backdrop-blur-sm transition-all">
              My Schedule
            </Link>
            <button
              type="button"
              onClick={toggleAvailability}
              className="inline-flex items-center gap-1.5 h-10 px-5 rounded-full bg-white text-[#0F5C6E] hover:bg-teal-50 text-xs font-bold shadow-md transition-all"
            >
              {profile?.isAvailable ? 'Pause Availability' : 'Set Available'}
            </button>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          title="Today's Appointments"
          value={todaysAppts.length}
          subtitle={`${workload?.upcomingAppointments ?? 0} total upcoming`}
          icon={CalendarDays}
          accent="sky"
        />
        <StatCard
          title="Assigned Patients"
          value={assignedPatients.length}
          subtitle="Active under your care"
          icon={Users}
          accent="neutral"
        />
        <StatCard
          title="Completed Consults"
          value={workload?.completedAppointments ?? 0}
          subtitle={`Daily cap: ${workload?.maxDailyAppointments ?? 0}`}
          icon={CheckCircle2}
          accent="emerald"
        />
        <StatCard
          title="Pending Lab Orders"
          value={pendingLabCount}
          subtitle="Ordered by you"
          icon={FlaskConical}
          accent={pendingLabCount > 0 ? 'amber' : 'neutral'}
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title={todaysAppts.length > 0 ? "Today's Appointment Queue" : 'Upcoming & Recent Appointments'}
          action={<Link to="/appointments" className="text-xs font-medium text-[#0F5C6E] hover:underline">Manage All</Link>}
          noPadding
          className="lg:col-span-7"
        >
          {queueAppts.length === 0 ? (
            <div className="p-5 text-xs text-slate-500">No appointments scheduled.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Patient</th>
                    <th>Date &amp; Time</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {queueAppts.map((a) => (
                    <tr key={a.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{a.appointmentCode}</td>
                      <td className="font-medium text-slate-900">{a.patientName}</td>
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

        <div className="lg:col-span-5 space-y-5">
          <SectionCard
            title="My Weekly Schedule"
            action={<Link to="/doctors" className="text-xs font-medium text-[#0F5C6E] hover:underline">Edit Schedule</Link>}
          >
            {schedules.length === 0 ? (
              <p className="text-xs text-slate-500">No active working shifts configured.</p>
            ) : (
              <div className="space-y-2">
                {schedules.slice(0, 5).map((s) => (
                  <div key={s.id} className="flex items-center justify-between px-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-50/70 text-xs">
                    <span className="font-medium text-slate-900 flex items-center gap-2">
                      <CalendarClock className="w-3.5 h-3.5 text-[#0F5C6E]" />
                      {s.dayOfWeek}
                    </span>
                    <span className="tabular-nums text-slate-600">
                      {String(s.startTime).slice(0, 5)} – {String(s.endTime).slice(0, 5)}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </SectionCard>

          <SectionCard
            title="Unread Clinical Alerts"
            action={
              <Link to="/notifications" className="text-xs font-medium text-[#0F5C6E] hover:underline flex items-center gap-1">
                <Bell className="w-3.5 h-3.5" /> Inbox
              </Link>
            }
          >
            {alerts.length === 0 ? (
              <p className="text-xs text-slate-500">No unread clinical alerts.</p>
            ) : (
              <div className="space-y-2">
                {alerts.map((al) => (
                  <div key={al.id} className="p-3 rounded-xl bg-amber-50/70 border border-amber-200 text-xs">
                    <p className="font-semibold text-slate-900">{al.title}</p>
                    <p className="text-slate-600 mt-0.5">{al.message}</p>
                  </div>
                ))}
              </div>
            )}
          </SectionCard>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="Assigned Patients"
          action={<Link to="/patients" className="text-xs font-medium text-[#0F5C6E] hover:underline">Full Roster</Link>}
          noPadding
          className="lg:col-span-6"
        >
          {assignedPatients.length === 0 ? (
            <div className="p-5 text-xs text-slate-500">No patients currently assigned.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Patient ID</th>
                    <th>Name</th>
                    <th>Demographics</th>
                    <th>Blood</th>
                  </tr>
                </thead>
                <tbody>
                  {assignedPatients.map((p) => (
                    <tr key={p.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{p.patientCode}</td>
                      <td className="font-medium text-slate-900">{p.fullName}</td>
                      <td className="text-slate-600">{p.age ?? '—'} yrs • {p.gender}</td>
                      <td className="font-semibold text-slate-800">{p.bloodGroup || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </SectionCard>

        <SectionCard
          title="Recent Prescriptions & Lab Reports"
          action={<Link to="/medical-records" className="text-xs font-medium text-[#0F5C6E] hover:underline">Consultations</Link>}
          className="lg:col-span-6"
        >
          <div className="space-y-4">
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500 mb-2 flex items-center gap-1.5">
                <FileHeart className="w-3.5 h-3.5 text-[#0F5C6E]" /> Recent Prescriptions
              </p>
              {recentPrescriptions.length === 0 ? (
                <p className="text-xs text-slate-500">No prescriptions issued yet.</p>
              ) : (
                <div className="space-y-1.5">
                  {recentPrescriptions.slice(0, 3).map((rx, idx) => (
                    <div key={`${rx.medicationName}-${idx}`} className="flex items-center justify-between px-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-50/60 text-xs">
                      <div>
                        <span className="font-semibold text-slate-900">{rx.medicationName}</span>
                        <span className="text-slate-500"> • {rx.dosage} ({rx.frequency})</span>
                      </div>
                      <span className="text-slate-600">{rx.patientName}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="pt-3 border-t border-slate-100">
              <div className="flex items-center justify-between mb-2">
                <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">Diagnostic Orders</p>
                <Link to="/diagnostics" className="text-xs font-medium text-[#0F5C6E] hover:underline">Lab Orders</Link>
              </div>
              {tests.length === 0 ? (
                <p className="text-xs text-slate-500">No diagnostic tests ordered.</p>
              ) : (
                <div className="space-y-1.5">
                  {tests.slice(0, 3).map((t) => (
                    <div key={t.id} className="flex items-center justify-between px-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-50/60 text-xs">
                      <div>
                        <span className="font-semibold text-slate-900">{t.testName}</span>
                        <span className="text-slate-500"> — {t.patientName}</span>
                      </div>
                      <StatusBadge value={t.status} />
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
