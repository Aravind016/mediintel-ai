import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { BarChart, Bar, CartesianGrid, XAxis, YAxis, Tooltip, ResponsiveContainer, Legend } from 'recharts'
import { BedDouble, Boxes, ClipboardList, FlaskConical, UserPlus, Wrench } from 'lucide-react'
import { admissionsApi, bedsApi, diagnosticsApi, equipmentApi, inventoryApi } from '../services/hospitalApi'
import { SectionCard } from '../components/SectionCard'
import { StatCard } from '../components/StatCard'
import { StatusBadge } from '../components/StatusBadge'
import { LoadingState } from '../components/LoadingState'

export function StaffDashboard() {
  const [loading, setLoading] = useState(true)
  const [wards, setWards] = useState([])
  const [admissions, setAdmissions] = useState([])
  const [labQueue, setLabQueue] = useState([])
  const [equipmentList, setEquipmentList] = useState([])
  const [lowStockItems, setLowStockItems] = useState([])

  useEffect(() => {
    Promise.all([
      bedsApi.wards(),
      admissionsApi.list({ status: 'ADMITTED', page: 0, size: 8 }),
      diagnosticsApi.listTests({ page: 0, size: 10 }),
      equipmentApi.list({ page: 0, size: 20 }),
      inventoryApi.lowStock(),
    ])
      .then(([w, adm, lab, eq, low]) => {
        setWards(w || [])
        setAdmissions(adm.content || [])
        setLabQueue((lab.content || []).filter((t) => t.status !== 'COMPLETED' && t.status !== 'CANCELLED'))
        setEquipmentList(eq.content || [])
        setLowStockItems(low || [])
      })
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <LoadingState message="Loading ward and laboratory operations..." />

  const availableBeds = wards.reduce((sum, w) => sum + Number(w.availableBeds || 0), 0)
  const maintEquipment = equipmentList.filter((e) => e.status === 'MAINTENANCE')
  const availEquipment = equipmentList.filter((e) => e.status === 'AVAILABLE').length

  return (
    <div className="space-y-6 animate-fade-up">
      <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-[#082C2E] via-[#0F5C6E] to-[#0D9488] bg-clinical-mesh text-white p-6 sm:p-7 shadow-lift">
        <div className="pointer-events-none absolute -right-12 -top-12 w-64 h-64 rounded-full bg-emerald-300/20 blur-3xl" />
        <div className="pointer-events-none absolute left-1/3 -bottom-16 w-56 h-56 rounded-full bg-teal-400/15 blur-2xl" />
        <div className="relative z-10 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white/12 border border-white/15 text-[11px] font-semibold uppercase tracking-wider text-teal-200">
              Nursing &amp; Laboratory Operations
            </span>
            <h2 className="font-display text-2xl sm:text-3xl font-bold tracking-tight mt-2.5">
              Ward &amp; Resource Control
            </h2>
            <p className="text-xs sm:text-[13px] text-teal-100/85 mt-1 max-w-2xl">
              Coordinate patient intake, real-time ward bed assignments, lab workflows, equipment readiness, and supply stock.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 shrink-0">
            <Link to="/patients" className="inline-flex items-center gap-1.5 h-10 px-4 rounded-full bg-white/12 hover:bg-white/20 border border-white/20 text-white text-xs font-semibold backdrop-blur-sm transition-all">
              <UserPlus className="w-3.5 h-3.5" /> Register Patient
            </Link>
            <Link to="/beds-admissions" className="inline-flex items-center gap-1.5 h-10 px-5 rounded-full bg-white text-[#0F5C6E] hover:bg-teal-50 text-xs font-bold shadow-md transition-all">
              <BedDouble className="w-3.5 h-3.5" /> Allocate Bed / Admit
            </Link>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-5 gap-4">
        <StatCard title="Available Beds" value={availableBeds} subtitle="Ready for allocation" icon={BedDouble} accent="emerald" />
        <StatCard title="Active Inpatients" value={admissions.length} subtitle="Currently admitted" icon={ClipboardList} accent="sky" />
        <StatCard title="Pending Lab Tests" value={labQueue.length} subtitle="Sample / report queue" icon={FlaskConical} accent={labQueue.length > 0 ? 'amber' : 'neutral'} />
        <StatCard title="Equipment Ready" value={`${availEquipment} / ${equipmentList.length}`} subtitle={`${maintEquipment.length} in maintenance`} icon={Wrench} accent="indigo" />
        <StatCard title="Low Stock Alerts" value={lowStockItems.length} subtitle="Supplies below min" icon={Boxes} accent={lowStockItems.length > 0 ? 'rose' : 'emerald'} />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="Ward Bed Capacity"
          action={<Link to="/beds-admissions" className="text-xs font-semibold text-[#0F5C6E] hover:underline">Manage Beds</Link>}
          className="lg:col-span-6"
        >
          <div className="h-56 mb-4">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={wards} barSize={24}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                <XAxis dataKey="wardName" tick={{ fontSize: 12, fill: '#475569' }} axisLine={{ stroke: '#E2E8F0' }} tickLine={false} />
                <YAxis allowDecimals={false} tick={{ fontSize: 12, fill: '#475569' }} axisLine={false} tickLine={false} />
                <Tooltip contentStyle={{ borderRadius: 12, borderColor: '#E2E8F0', boxShadow: '0 8px 20px -4px rgba(15,23,42,0.1)', fontSize: 12 }} />
                <Legend wrapperStyle={{ fontSize: 12 }} />
                <Bar dataKey="availableBeds" name="Available" fill="#0F5C6E" radius={[6, 6, 0, 0]} />
                <Bar dataKey="occupiedBeds" name="Occupied" fill="#F43F5E" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
          <div className="grid grid-cols-3 gap-2 text-xs">
            {wards.map((w) => (
              <div key={w.wardId} className="p-3 rounded-xl border border-slate-200 bg-slate-50/70">
                <p className="font-semibold text-slate-900 truncate">{w.wardName}</p>
                <p className="text-slate-600 tabular-nums mt-0.5">
                  {w.availableBeds} free / {w.totalBeds}
                </p>
              </div>
            ))}
          </div>
        </SectionCard>

        <SectionCard
          title="Active Inpatients"
          action={<Link to="/beds-admissions" className="text-xs font-medium text-[#0F5C6E] hover:underline">View Admissions</Link>}
          noPadding
          className="lg:col-span-6"
        >
          {admissions.length === 0 ? (
            <div className="p-5 text-xs text-slate-500">No active inpatient admissions.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Patient</th>
                    <th>Ward &amp; Bed</th>
                    <th>Severity</th>
                  </tr>
                </thead>
                <tbody>
                  {admissions.map((adm) => (
                    <tr key={adm.id}>
                      <td>
                        <p className="font-medium text-slate-900">{adm.patientName}</p>
                        <p className="text-[11px] font-mono text-slate-500">{adm.patientCode}</p>
                      </td>
                      <td className="text-slate-700">
                        {adm.wardName} • Bed {adm.bedNumber || 'Pending'}
                      </td>
                      <td><StatusBadge value={adm.severity} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </SectionCard>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="Laboratory Queue"
          action={<Link to="/diagnostics" className="text-xs font-medium text-[#0F5C6E] hover:underline">Process Tests</Link>}
          noPadding
          className="lg:col-span-7"
        >
          {labQueue.length === 0 ? (
            <div className="p-5 text-xs text-slate-500">No pending laboratory test requests.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Test &amp; Patient</th>
                    <th>Priority</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {labQueue.slice(0, 6).map((t) => (
                    <tr key={t.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{t.testCode}</td>
                      <td>
                        <p className="font-medium text-slate-900">{t.testName}</p>
                        <p className="text-[11px] text-slate-500">{t.patientName}</p>
                      </td>
                      <td><StatusBadge value={t.priority} /></td>
                      <td><StatusBadge value={t.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </SectionCard>

        <SectionCard
          title="Operational Watchlist (Equipment & Stock)"
          action={<Link to="/inventory" className="text-xs font-medium text-[#0F5C6E] hover:underline">Inventory</Link>}
          className="lg:col-span-5"
        >
          <div className="space-y-2.5">
            {maintEquipment.map((eq) => (
              <div key={eq.id} className="p-3 rounded-xl border border-amber-200 bg-amber-50/70 text-xs flex items-center justify-between">
                <div>
                  <p className="font-semibold text-slate-900">{eq.name}</p>
                  <p className="text-slate-600 font-mono">{eq.assetCode} • Equipment Maintenance</p>
                </div>
                <StatusBadge value={eq.status} />
              </div>
            ))}
            {lowStockItems.map((item) => (
              <div key={item.id} className="p-3 rounded-xl border border-rose-200 bg-rose-50/70 text-xs flex items-center justify-between">
                <div>
                  <p className="font-semibold text-slate-900">{item.name}</p>
                  <p className="text-slate-600 font-mono">SKU: {item.sku}</p>
                </div>
                <span className="font-semibold text-rose-700 tabular-nums">
                  {item.quantityAvailable} / {item.minStockLevel} {item.unit}
                </span>
              </div>
            ))}
            {maintEquipment.length === 0 && lowStockItems.length === 0 && (
              <p className="text-xs text-slate-500">All equipment is operational and inventory stocks are adequate.</p>
            )}
          </div>
        </SectionCard>
      </div>
    </div>
  )
}
