import { useCallback, useEffect, useState } from 'react'
import { CalendarClock, Plus, Search, Trash2 } from 'lucide-react'
import { departmentsApi, doctorsApi, schedulesApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { StatusBadge } from '../../components/StatusBadge'
import { EmptyState, LoadingState } from '../../components/LoadingState'

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']

export function DoctorsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const isAdmin = user?.role === 'ADMIN'
  const isDoctor = user?.role === 'DOCTOR'

  const [departments, setDepartments] = useState([])
  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [filters, setFilters] = useState({ departmentId: '', available: '', search: '', page: 0 })
  const [myDoctor, setMyDoctor] = useState(null)

  const [createDocOpen, setCreateDocOpen] = useState(false)
  const [docForm, setDocForm] = useState({
    fullName: '',
    email: '',
    password: '',
    phone: '',
    departmentId: '',
    licenseNumber: '',
    specialization: '',
    qualifications: '',
    experienceYears: 5,
    consultationFee: 800,
    maxDailyAppointments: 20,
  })

  const [scheduleDoctor, setScheduleDoctor] = useState(null)
  const [schedules, setSchedules] = useState([])
  const [leaves, setLeaves] = useState([])
  const [shiftForm, setShiftForm] = useState({ dayOfWeek: 'MONDAY', startTime: '09:00:00', endTime: '13:00:00', slotDurationMinutes: 30 })
  const [leaveForm, setLeaveForm] = useState({ leaveDate: '', reason: '' })

  const loadDoctors = useCallback(async () => {
    setLoading(true)
    try {
      if (isDoctor) {
        const me = await doctorsApi.getMe()
        setMyDoctor(me)
        const [sch, lv] = await Promise.all([
          schedulesApi.listByDoctor(me.id),
          schedulesApi.listLeaves(me.id),
        ])
        setSchedules(sch)
        setLeaves(lv)
      } else {
        const [depts, docs] = await Promise.all([
          departmentsApi.list(false),
          doctorsApi.list({
            departmentId: filters.departmentId || undefined,
            available: filters.available === '' ? undefined : filters.available === 'true',
            search: filters.search || undefined,
            page: filters.page,
            size: 10,
          }),
        ])
        setDepartments(depts)
        setData(docs)
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [filters, isDoctor, showToast])

  useEffect(() => {
    loadDoctors()
  }, [loadDoctors])

  const openScheduleModal = async (doc) => {
    setScheduleDoctor(doc)
    try {
      const [sch, lv] = await Promise.all([schedulesApi.listByDoctor(doc.id), schedulesApi.listLeaves(doc.id)])
      setSchedules(sch)
      setLeaves(lv)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleCreateDoctor = async (e) => {
    e.preventDefault()
    try {
      await doctorsApi.create({
        ...docForm,
        departmentId: Number(docForm.departmentId),
        experienceYears: Number(docForm.experienceYears),
        consultationFee: Number(docForm.consultationFee),
        maxDailyAppointments: Number(docForm.maxDailyAppointments),
      })
      showToast('Doctor registered successfully')
      setCreateDocOpen(false)
      loadDoctors()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const refreshScheduleTarget = async (doc) => {
    if (isDoctor) {
      await loadDoctors()
    } else if (doc) {
      await openScheduleModal(doc)
    }
  }

  const handleAddShift = async (e) => {
    e.preventDefault()
    const targetDoc = isDoctor ? myDoctor : scheduleDoctor
    if (!targetDoc) return
    try {
      await schedulesApi.create({
        doctorId: targetDoc.id,
        dayOfWeek: shiftForm.dayOfWeek,
        startTime: shiftForm.startTime.length === 5 ? `${shiftForm.startTime}:00` : shiftForm.startTime,
        endTime: shiftForm.endTime.length === 5 ? `${shiftForm.endTime}:00` : shiftForm.endTime,
        slotDurationMinutes: Number(shiftForm.slotDurationMinutes),
      })
      showToast('Schedule shift added')
      await refreshScheduleTarget(targetDoc)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleDeleteShift = async (id) => {
    const targetDoc = isDoctor ? myDoctor : scheduleDoctor
    try {
      await schedulesApi.delete(id)
      showToast('Schedule removed')
      await refreshScheduleTarget(targetDoc)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleAddLeave = async (e) => {
    e.preventDefault()
    const targetDoc = isDoctor ? myDoctor : scheduleDoctor
    if (!targetDoc) return
    try {
      await schedulesApi.createLeave({ doctorId: targetDoc.id, ...leaveForm })
      showToast('Leave date registered')
      setLeaveForm({ leaveDate: '', reason: '' })
      await refreshScheduleTarget(targetDoc)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleCancelLeave = async (leaveId) => {
    const targetDoc = isDoctor ? myDoctor : scheduleDoctor
    try {
      await schedulesApi.cancelLeave(leaveId)
      showToast('Leave cancelled')
      await refreshScheduleTarget(targetDoc)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleToggleAvailability = async () => {
    if (!myDoctor) return
    try {
      const updated = await doctorsApi.updateAvailability(myDoctor.id, !myDoctor.isAvailable)
      setMyDoctor(updated)
      showToast(`Status updated to ${updated.isAvailable ? 'Available' : 'Unavailable'}`)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const canManageSchedule = (doc) => isAdmin || (isDoctor && doc.userId === user?.id)

  if (isDoctor) {
    return (
      <div className="space-y-5">
        <PageHeader
          title="My Schedule & Profile"
          description="Manage your availability, weekly working hours, and leave dates"
          meta={myDoctor && <StatusBadge value={myDoctor.isAvailable ? 'AVAILABLE' : 'INACTIVE'} />}
          actions={
            myDoctor && (
              <button
                type="button"
                onClick={handleToggleAvailability}
                className={myDoctor.isAvailable ? 'btn-secondary' : 'btn-primary'}
              >
                {myDoctor.isAvailable ? 'Set Unavailable' : 'Set Available'}
              </button>
            )
          }
        />

        {loading || !myDoctor ? (
          <LoadingState />
        ) : (
          <div className="space-y-5">
            <SectionCard>
              <div className="flex flex-wrap items-center justify-between gap-4">
                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs font-semibold text-[#0F5C6E] bg-[#F0F7F9] border border-[#CBE2E7] px-2 py-0.5 rounded">
                      {myDoctor.doctorCode}
                    </span>
                    <span className="text-xs text-slate-500">{myDoctor.departmentName}</span>
                  </div>
                  <h3 className="text-lg font-semibold text-slate-900">{myDoctor.fullName}</h3>
                  <p className="text-[13px] text-slate-600">
                    {myDoctor.specialization} • {myDoctor.qualifications}
                  </p>
                </div>
                <div className="flex gap-6 text-xs">
                  <div>
                    <span className="text-slate-500 block">Consultation Fee</span>
                    <span className="font-semibold text-slate-900 text-sm tabular-nums">₹{myDoctor.consultationFee}</span>
                  </div>
                  <div>
                    <span className="text-slate-500 block">Daily Capacity</span>
                    <span className="font-semibold text-slate-900 text-sm tabular-nums">{myDoctor.maxDailyAppointments} visits</span>
                  </div>
                </div>
              </div>
            </SectionCard>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
              <SectionCard title="Weekly Working Hours">
                <div className="space-y-4">
                  {schedules.length === 0 ? (
                    <EmptyState message="No weekly shifts configured yet." />
                  ) : (
                    <div className="space-y-2">
                      {schedules.map((s) => (
                        <div key={s.id} className="flex items-center justify-between px-3 py-2.5 rounded-md bg-slate-50/70 border border-slate-200 text-xs">
                          <span>
                            <strong className="text-slate-900">{s.dayOfWeek}</strong>:{' '}
                            <span className="tabular-nums text-slate-700">
                              {String(s.startTime).slice(0, 5)} – {String(s.endTime).slice(0, 5)}
                            </span>{' '}
                            <span className="text-slate-500">({s.slotDurationMinutes} min slots)</span>
                          </span>
                          <button type="button" onClick={() => handleDeleteShift(s.id)} className="text-rose-700 hover:text-rose-900 p-1" title="Remove shift">
                            <Trash2 className="w-4 h-4" />
                          </button>
                        </div>
                      ))}
                    </div>
                  )}

                  <form onSubmit={handleAddShift} className="pt-3 border-t border-slate-100 grid grid-cols-2 sm:grid-cols-5 gap-2">
                    <select value={shiftForm.dayOfWeek} onChange={(e) => setShiftForm((p) => ({ ...p, dayOfWeek: e.target.value }))} className="field-select text-xs">
                      {DAYS.map((d) => <option key={d} value={d}>{d}</option>)}
                    </select>
                    <input type="time" required value={String(shiftForm.startTime).slice(0, 5)} onChange={(e) => setShiftForm((p) => ({ ...p, startTime: e.target.value }))} className="field-input text-xs" />
                    <input type="time" required value={String(shiftForm.endTime).slice(0, 5)} onChange={(e) => setShiftForm((p) => ({ ...p, endTime: e.target.value }))} className="field-input text-xs" />
                    <input type="number" min={10} max={120} value={shiftForm.slotDurationMinutes} onChange={(e) => setShiftForm((p) => ({ ...p, slotDurationMinutes: e.target.value }))} className="field-input text-xs" />
                    <button type="submit" className="btn-primary text-xs">Add Shift</button>
                  </form>
                </div>
              </SectionCard>

              <SectionCard title="Leave & Unavailable Dates">
                <div className="space-y-4">
                  {leaves.length === 0 ? (
                    <EmptyState message="No leave dates recorded." />
                  ) : (
                    <div className="space-y-2">
                      {leaves.map((lv) => (
                        <div key={lv.id} className="flex items-center justify-between px-3 py-2.5 rounded-md bg-slate-50/70 border border-slate-200 text-xs">
                          <div>
                            <span className="font-semibold text-slate-900 tabular-nums">{lv.leaveDate}</span> — {lv.reason || 'Unavailable'}
                          </div>
                          <div className="flex items-center gap-2">
                            <StatusBadge value={lv.status} />
                            {lv.status !== 'CANCELLED' && (
                              <button type="button" onClick={() => handleCancelLeave(lv.id)} className="text-rose-700 hover:underline font-medium">
                                Cancel
                              </button>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}

                  <form onSubmit={handleAddLeave} className="pt-3 border-t border-slate-100 grid grid-cols-1 sm:grid-cols-3 gap-2">
                    <input type="date" required value={leaveForm.leaveDate} onChange={(e) => setLeaveForm((p) => ({ ...p, leaveDate: e.target.value }))} className="field-input text-xs" />
                    <input placeholder="Leave reason..." value={leaveForm.reason} onChange={(e) => setLeaveForm((p) => ({ ...p, reason: e.target.value }))} className="field-input text-xs" />
                    <button type="submit" className="btn-secondary text-xs">Mark Leave</button>
                  </form>
                </div>
              </SectionCard>
            </div>
          </div>
        )}
      </div>
    )
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Doctors & Schedules"
        description="Browse clinical specialists, consultation fees, availability, weekly shifts, and leave dates"
        actions={
          isAdmin && (
            <button type="button" onClick={() => setCreateDocOpen(true)} className="btn-primary">
              <Plus className="w-4 h-4" /> Register Doctor
            </button>
          )
        }
      />

      <SectionCard noPadding>
        <div className="p-4 border-b border-slate-200/80 grid grid-cols-1 sm:grid-cols-4 gap-3">
          <div className="relative sm:col-span-2">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search doctor name, code, or specialization..."
              value={filters.search}
              onChange={(e) => setFilters((p) => ({ ...p, search: e.target.value, page: 0 }))}
              className="field-input pl-9"
            />
          </div>
          <select
            value={filters.departmentId}
            onChange={(e) => setFilters((p) => ({ ...p, departmentId: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Departments</option>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
          <select
            value={filters.available}
            onChange={(e) => setFilters((p) => ({ ...p, available: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Availability</option>
            <option value="true">Available</option>
            <option value="false">Unavailable</option>
          </select>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No doctors found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Doctor</th>
                    <th>Department</th>
                    <th>Specialization</th>
                    <th>Fee</th>
                    <th>Status</th>
                    <th className="text-right">Schedules</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((doc) => (
                    <tr key={doc.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{doc.doctorCode}</td>
                      <td>
                        <p className="font-medium text-slate-900">{doc.fullName}</p>
                        <p className="text-[11px] text-slate-500">{doc.qualifications}</p>
                      </td>
                      <td className="text-slate-700">{doc.departmentName}</td>
                      <td className="text-slate-600">{doc.specialization}</td>
                      <td className="tabular-nums font-medium">₹{doc.consultationFee}</td>
                      <td><StatusBadge value={doc.isAvailable ? 'AVAILABLE' : 'INACTIVE'} /></td>
                      <td className="text-right">
                        <button
                          type="button"
                          onClick={() => openScheduleModal(doc)}
                          className="inline-flex items-center gap-1 text-xs font-medium text-[#0F5C6E] hover:underline"
                        >
                          <CalendarClock className="w-3.5 h-3.5" /> Schedules
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PaginationBar
              page={data.page}
              totalPages={data.totalPages}
              totalElements={data.totalElements}
              onPageChange={(page) => setFilters((p) => ({ ...p, page }))}
            />
          </>
        )}
      </SectionCard>

      <Modal open={createDocOpen} title="Register New Doctor" onClose={() => setCreateDocOpen(false)} maxWidth="max-w-2xl">
        <form onSubmit={handleCreateDoctor} className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
          <div>
            <label className="field-label">Full Name *</label>
            <input required value={docForm.fullName} onChange={(e) => setDocForm((p) => ({ ...p, fullName: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Email *</label>
            <input type="email" required value={docForm.email} onChange={(e) => setDocForm((p) => ({ ...p, email: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Password *</label>
            <input type="password" required minLength={8} value={docForm.password} onChange={(e) => setDocForm((p) => ({ ...p, password: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Department *</label>
            <select required value={docForm.departmentId} onChange={(e) => setDocForm((p) => ({ ...p, departmentId: e.target.value }))} className="field-select w-full">
              <option value="">Select department...</option>
              {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
            </select>
          </div>
          <div>
            <label className="field-label">License Number *</label>
            <input required value={docForm.licenseNumber} onChange={(e) => setDocForm((p) => ({ ...p, licenseNumber: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Specialization *</label>
            <input required value={docForm.specialization} onChange={(e) => setDocForm((p) => ({ ...p, specialization: e.target.value }))} className="field-input" />
          </div>
          <div className="sm:col-span-2">
            <label className="field-label">Qualifications *</label>
            <input required value={docForm.qualifications} onChange={(e) => setDocForm((p) => ({ ...p, qualifications: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Consultation Fee (₹) *</label>
            <input type="number" min={0} required value={docForm.consultationFee} onChange={(e) => setDocForm((p) => ({ ...p, consultationFee: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Max Daily Appointments *</label>
            <input type="number" min={1} max={100} required value={docForm.maxDailyAppointments} onChange={(e) => setDocForm((p) => ({ ...p, maxDailyAppointments: e.target.value }))} className="field-input" />
          </div>
          <div className="sm:col-span-2 pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setCreateDocOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Register Doctor</button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(scheduleDoctor)}
        title={scheduleDoctor ? `Schedules & Leaves — ${scheduleDoctor.fullName}` : ''}
        onClose={() => setScheduleDoctor(null)}
        maxWidth="max-w-2xl"
      >
        {scheduleDoctor && (
          <div className="space-y-5 text-xs">
            <div>
              <h4 className="font-semibold text-slate-900 mb-2">Weekly Working Hours</h4>
              {schedules.length === 0 ? (
                <p className="text-slate-500">No schedules defined yet.</p>
              ) : (
                <div className="space-y-1.5">
                  {schedules.map((s) => (
                    <div key={s.id} className="flex items-center justify-between p-2.5 rounded-md bg-slate-50 border border-slate-200">
                      <span>
                        <strong>{s.dayOfWeek}</strong>: {String(s.startTime).slice(0, 5)} – {String(s.endTime).slice(0, 5)} ({s.slotDurationMinutes} min slots)
                      </span>
                      {canManageSchedule(scheduleDoctor) && (
                        <button type="button" onClick={() => handleDeleteShift(s.id)} className="text-rose-700 hover:text-rose-900">
                          <Trash2 className="w-4 h-4" />
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              )}

              {canManageSchedule(scheduleDoctor) && (
                <form onSubmit={handleAddShift} className="mt-3 grid grid-cols-2 sm:grid-cols-5 gap-2">
                  <select value={shiftForm.dayOfWeek} onChange={(e) => setShiftForm((p) => ({ ...p, dayOfWeek: e.target.value }))} className="field-select text-xs">
                    {DAYS.map((d) => <option key={d} value={d}>{d}</option>)}
                  </select>
                  <input type="time" required value={String(shiftForm.startTime).slice(0, 5)} onChange={(e) => setShiftForm((p) => ({ ...p, startTime: e.target.value }))} className="field-input text-xs" />
                  <input type="time" required value={String(shiftForm.endTime).slice(0, 5)} onChange={(e) => setShiftForm((p) => ({ ...p, endTime: e.target.value }))} className="field-input text-xs" />
                  <input type="number" min={10} max={120} value={shiftForm.slotDurationMinutes} onChange={(e) => setShiftForm((p) => ({ ...p, slotDurationMinutes: e.target.value }))} className="field-input text-xs" />
                  <button type="submit" className="btn-primary text-xs">Add Shift</button>
                </form>
              )}
            </div>

            <div className="pt-4 border-t border-slate-200">
              <h4 className="font-semibold text-slate-900 mb-2">Leave &amp; Unavailable Dates</h4>
              {leaves.length === 0 ? (
                <p className="text-slate-500">No leave dates recorded.</p>
              ) : (
                <div className="space-y-1.5">
                  {leaves.map((lv) => (
                    <div key={lv.id} className="flex items-center justify-between p-2.5 rounded-md bg-slate-50 border border-slate-200">
                      <span><strong>{lv.leaveDate}</strong> — {lv.reason || 'Unavailable'}</span>
                      <StatusBadge value={lv.status} />
                    </div>
                  ))}
                </div>
              )}

              {canManageSchedule(scheduleDoctor) && (
                <form onSubmit={handleAddLeave} className="mt-3 grid grid-cols-1 sm:grid-cols-3 gap-2">
                  <input type="date" required value={leaveForm.leaveDate} onChange={(e) => setLeaveForm((p) => ({ ...p, leaveDate: e.target.value }))} className="field-input text-xs" />
                  <input placeholder="Leave reason..." value={leaveForm.reason} onChange={(e) => setLeaveForm((p) => ({ ...p, reason: e.target.value }))} className="field-input text-xs" />
                  <button type="submit" className="btn-secondary text-xs">Mark Leave</button>
                </form>
              )}
            </div>
          </div>
        )}
      </Modal>
    </div>
  )
}
