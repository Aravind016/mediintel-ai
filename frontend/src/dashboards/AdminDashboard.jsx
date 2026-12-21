import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { BarChart, Bar, CartesianGrid, XAxis, YAxis, Tooltip, ResponsiveContainer, Legend } from 'recharts'
import {
  BedDouble,
  Boxes,
  CalendarDays,
  CreditCard,
  Stethoscope,
  Users,
  Wrench,
} from 'lucide-react'
import {
  adminApi,
  appointmentsApi,
  bedsApi,
  billingApi,
  doctorsApi,
  equipmentApi,
  inventoryApi,
  patientsApi,
  usersApi,
} from '../services/hospitalApi'
import { SectionCard } from '../components/SectionCard'
import { StatCard } from '../components/StatCard'
import { StatusBadge } from '../components/StatusBadge'
import { LoadingState } from '../components/LoadingState'

export function AdminDashboard() {
  const [loading, setLoading] = useState(true)
  const [stats, setStats] = useState({ users: 0, patients: 0, doctors: 0, lowStock: 0, totalBilled: 0, pendingDue: 0 })
  const [wards, setWards] = useState([])
  const [appointments, setAppointments] = useState([])
  const [workloads, setWorkloads] = useState([])
  const [equipment, setEquipment] = useState([])
  const [lowStockItems, setLowStockItems] = useState([])
  const [audits, setAudits] = useState([])

  useEffect(() => {
    Promise.all([
      usersApi.list({ page: 0, size: 1 }),
      patientsApi.list({ page: 0, size: 1 }),
      doctorsApi.list({ page: 0, size: 10 }),
      appointmentsApi.list({ page: 0, size: 50 }),
      bedsApi.wards(),
      equipmentApi.list({ page: 0, size: 50 }),
      inventoryApi.lowStock(),
      billingApi.list({ page: 0, size: 50 }),
      adminApi.auditLogs({ page: 0, size: 8 }),
    ])
      .then(async ([u, p, d, appts, w, eq, low, b, aud]) => {
        const bills = b.content || []
        const totalBilled = bills.reduce((sum, item) => sum + Number(item.totalAmount || 0), 0)
        const pendingDue = bills.reduce((sum, item) => sum + Number(item.balanceDue || 0), 0)

        setStats({
          users: u.totalElements || 0,
          patients: p.totalElements || 0,
          doctors: d.totalElements || 0,
          lowStock: (low || []).length,
          totalBilled,
          pendingDue,
        })
        setWards(w || [])
        setAppointments(appts.content || [])
        setEquipment(eq.content || [])
        setLowStockItems(low || [])
        setAudits(aud.content || [])

        const docList = (d.content || []).slice(0, 6)
        if (docList.length > 0) {
          const wlResults = await Promise.all(
            docList.map((doc) => doctorsApi.getWorkload(doc.id).catch(() => null)),
          )
          setWorkloads(wlResults.filter(Boolean))
        }
      })
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <LoadingState message="Loading hospital executive overview..." />

  const totalAvailBeds = wards.reduce((s, w) => s + Number(w.availableBeds || 0), 0)
  const totalBeds = wards.reduce((s, w) => s + Number(w.totalBeds || 0), 0)
  const occupiedBeds = wards.reduce((s, w) => s + Number(w.occupiedBeds || 0), 0)
  const occupancyPct = totalBeds > 0 ? Math.round((occupiedBeds / totalBeds) * 100) : 0

  const apptCounts = {
    SCHEDULED: appointments.filter((a) => a.status === 'SCHEDULED').length,
    CONFIRMED: appointments.filter((a) => a.status === 'CONFIRMED').length,
    COMPLETED: appointments.filter((a) => a.status === 'COMPLETED').length,
    CANCELLED: appointments.filter((a) => a.status === 'CANCELLED').length,
  }

  const equipCounts = {
    AVAILABLE: equipment.filter((e) => e.status === 'AVAILABLE').length,
    IN_USE: equipment.filter((e) => e.status === 'IN_USE').length,
    MAINTENANCE: equipment.filter((e) => e.status === 'MAINTENANCE').length,
  }

  return (
    <div className="space-y-6 animate-fade-up">
      <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-[#072630] via-[#0F5C6E] to-[#0E7490] bg-clinical-mesh text-white p-6 sm:p-7 shadow-lift">
        <div className="pointer-events-none absolute -right-12 -top-12 w-64 h-64 rounded-full bg-teal-300/20 blur-3xl" />
        <div className="pointer-events-none absolute left-1/3 -bottom-16 w-56 h-56 rounded-full bg-cyan-400/15 blur-2xl" />
        <div className="relative z-10 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white/12 border border-white/15 text-[11px] font-semibold uppercase tracking-wider text-teal-200">
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse" /> Hospital Command Center
            </span>
            <h2 className="font-display text-2xl sm:text-3xl font-bold tracking-tight mt-2.5">
              Hospital Executive Overview
            </h2>
            <p className="text-xs sm:text-[13px] text-teal-100/85 mt-1 max-w-2xl">
              Live operational telemetry across patient intake, ward bed occupancy, clinician workload, resources, and revenue.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 shrink-0">
            <Link to="/users" className="inline-flex items-center gap-1.5 h-10 px-4 rounded-full bg-white/12 hover:bg-white/20 border border-white/20 text-white text-xs font-semibold backdrop-blur-sm transition-all">
              Manage Users
            </Link>
            <Link to="/ai-intelligence" className="inline-flex items-center gap-1.5 h-10 px-5 rounded-full bg-white text-[#0F5C6E] hover:bg-teal-50 text-xs font-bold shadow-md transition-all">
              Open Intelligence
            </Link>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-5 gap-4">
        <StatCard title="Registered Patients" value={stats.patients} subtitle={`${stats.users} total system users`} icon={Users} accent="sky" />
        <StatCard title="Active Doctors" value={stats.doctors} subtitle="Across clinical departments" icon={Stethoscope} accent="indigo" />
        <StatCard
          title="Bed Availability"
          value={`${totalAvailBeds} / ${totalBeds}`}
          subtitle={`${occupancyPct}% overall occupancy`}
          icon={BedDouble}
          accent={occupancyPct >= 85 ? 'amber' : 'emerald'}
          progress={occupancyPct}
        />
        <StatCard
          title="Billed Revenue"
          value={`₹${stats.totalBilled.toLocaleString()}`}
          subtitle={`₹${stats.pendingDue.toLocaleString()} balance pending`}
          icon={CreditCard}
          accent="sky"
        />
        <StatCard
          title="Low-Stock Alerts"
          value={stats.lowStock}
          subtitle={stats.lowStock > 0 ? 'Items below min threshold' : 'Inventory levels healthy'}
          icon={Boxes}
          accent={stats.lowStock > 0 ? 'rose' : 'emerald'}
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="Ward Bed Occupancy"
          subtitle="Real-time bed allocation across ICU, General, and Emergency wards"
          action={<Link to="/beds-admissions" className="text-xs font-semibold text-[#0F5C6E] hover:underline">Manage Wards</Link>}
          className="lg:col-span-7"
        >
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={wards} barSize={24}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                <XAxis dataKey="wardName" tick={{ fontSize: 12, fill: '#475569' }} axisLine={{ stroke: '#E2E8F0' }} tickLine={false} />
                <YAxis allowDecimals={false} tick={{ fontSize: 12, fill: '#475569' }} axisLine={false} tickLine={false} />
                <Tooltip contentStyle={{ borderRadius: 12, borderColor: '#E2E8F0', boxShadow: '0 8px 20px -4px rgba(15,23,42,0.1)', fontSize: 12 }} />
                <Legend wrapperStyle={{ fontSize: 12 }} />
                <Bar dataKey="availableBeds" name="Available" fill="#0F5C6E" radius={[6, 6, 0, 0]} />
                <Bar dataKey="occupiedBeds" name="Occupied" fill="#F43F5E" radius={[6, 6, 0, 0]} />
                <Bar dataKey="maintenanceBeds" name="Maintenance" fill="#F59E0B" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </SectionCard>

        <div className="lg:col-span-5 space-y-5">
          <SectionCard
            title="Appointment Summary"
            action={<Link to="/appointments" className="text-xs font-medium text-[#0F5C6E] hover:underline">View Schedule</Link>}
          >
            <div className="grid grid-cols-2 gap-3">
              {[
                { label: 'Scheduled', val: apptCounts.SCHEDULED, status: 'SCHEDULED' },
                { label: 'Confirmed', val: apptCounts.CONFIRMED, status: 'CONFIRMED' },
                { label: 'Completed', val: apptCounts.COMPLETED, status: 'COMPLETED' },
                { label: 'Cancelled', val: apptCounts.CANCELLED, status: 'CANCELLED' },
              ].map((item) => (
                <div key={item.label} className="p-3 rounded-xl border border-slate-200 bg-slate-50/60 flex items-center justify-between">
                  <div>
                    <p className="text-[11px] font-medium text-slate-500">{item.label}</p>
                    <p className="text-lg font-semibold text-slate-900 tabular-nums mt-0.5">{item.val}</p>
                  </div>
                  <CalendarDays className="w-4 h-4 text-slate-400" />
                </div>
              ))}
            </div>
          </SectionCard>

          <SectionCard
            title="Equipment Utilization"
            action={<Link to="/equipment" className="text-xs font-medium text-[#0F5C6E] hover:underline">Assets</Link>}
          >
            <div className="grid grid-cols-3 gap-2.5 text-center">
              <div className="p-3 rounded-xl border border-slate-200 bg-slate-50/60">
                <p className="text-[11px] text-slate-500">Available</p>
                <p className="text-base font-semibold text-emerald-700 tabular-nums mt-0.5">{equipCounts.AVAILABLE}</p>
              </div>
              <div className="p-3 rounded-xl border border-slate-200 bg-slate-50/60">
                <p className="text-[11px] text-slate-500">In Use</p>
                <p className="text-base font-semibold text-[#0F5C6E] tabular-nums mt-0.5">{equipCounts.IN_USE}</p>
              </div>
              <div className="p-3 rounded-xl border border-slate-200 bg-slate-50/60">
                <p className="text-[11px] text-slate-500">Maintenance</p>
                <p className="text-base font-semibold text-amber-700 tabular-nums mt-0.5">{equipCounts.MAINTENANCE}</p>
              </div>
            </div>
          </SectionCard>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="Doctor Workload Overview"
          subtitle="Operational appointment distribution vs. daily capacity"
          action={<Link to="/doctors" className="text-xs font-medium text-[#0F5C6E] hover:underline">Directory</Link>}
          noPadding
          className="lg:col-span-7"
        >
          {workloads.length === 0 ? (
            <div className="p-5 text-xs text-slate-500">No clinician workload data recorded yet.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Doctor</th>
                    <th>Department</th>
                    <th>Upcoming</th>
                    <th>Completed</th>
                    <th>Daily Cap</th>
                  </tr>
                </thead>
                <tbody>
                  {workloads.map((wl) => (
                    <tr key={wl.doctorId}>
                      <td className="font-medium text-slate-900">{wl.doctorName}</td>
                      <td className="text-slate-600">{wl.departmentName}</td>
                      <td className="font-semibold text-[#0F5C6E] tabular-nums">{wl.upcomingAppointments}</td>
                      <td className="tabular-nums">{wl.completedAppointments}</td>
                      <td className="tabular-nums text-slate-500">{wl.maxDailyAppointments}/day</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </SectionCard>

        <SectionCard
          title="Hospital Supply & Maintenance Alerts"
          action={<Link to="/inventory" className="text-xs font-medium text-[#0F5C6E] hover:underline">Inventory</Link>}
          className="lg:col-span-5"
        >
          <div className="space-y-2.5">
            {lowStockItems.length === 0 && equipCounts.MAINTENANCE === 0 ? (
              <p className="text-xs text-slate-500">No critical supply or equipment alerts at this time.</p>
            ) : (
              <>
                {lowStockItems.map((item) => (
                  <div key={item.id} className="p-3 rounded-xl bg-rose-50/70 border border-rose-200 text-xs flex items-center justify-between gap-3">
                    <div>
                      <p className="font-semibold text-slate-900">{item.name}</p>
                      <p className="text-slate-500 mt-0.5 font-mono">SKU: {item.sku}</p>
                    </div>
                    <span className="font-semibold text-rose-700 tabular-nums whitespace-nowrap">
                      {item.quantityAvailable} / {item.minStockLevel} {item.unit}
                    </span>
                  </div>
                ))}
                {equipCounts.MAINTENANCE > 0 && (
                  <div className="p-3 rounded-xl bg-amber-50/70 border border-amber-200 text-xs flex items-center justify-between">
                    <span className="flex items-center gap-2 font-medium text-amber-900">
                      <Wrench className="w-4 h-4 text-amber-700" />
                      {equipCounts.MAINTENANCE} equipment asset(s) under maintenance
                    </span>
                    <Link to="/equipment" className="font-semibold text-amber-800 hover:underline">Inspect</Link>
                  </div>
                )}
              </>
            )}
          </div>
        </SectionCard>
      </div>

      <SectionCard
        title="Recent Audit Trail"
        action={<Link to="/admin-audit" className="text-xs font-medium text-[#0F5C6E] hover:underline">View All Logs</Link>}
        noPadding
      >
        <div className="overflow-x-auto">
          <table className="data-table">
            <thead>
              <tr>
                <th>Actor</th>
                <th>Role</th>
                <th>Action</th>
                <th>Entity</th>
                <th>Details</th>
              </tr>
            </thead>
            <tbody>
              {audits.map((log) => (
                <tr key={log.id}>
                  <td className="font-medium text-slate-900">{log.userEmail || 'SYSTEM'}</td>
                  <td><StatusBadge value={log.userRole} /></td>
                  <td className="font-mono text-xs text-slate-800">{log.action}</td>
                  <td className="text-slate-600">{log.entityType}</td>
                  <td className="text-slate-600">{log.details}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </SectionCard>
    </div>
  )
}
