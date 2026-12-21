import { useCallback, useEffect, useState } from 'react'
import { Plus } from 'lucide-react'
import { appointmentsApi, doctorsApi, patientsApi, schedulesApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { ConfirmModal } from '../../components/ConfirmModal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

const WEEKDAY_NAMES = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY']

function localTodayStr() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

function addDaysStr(baseDateStr, days) {
  const [y, m, d] = baseDateStr.split('-').map(Number)
  const dt = new Date(y, m - 1, d + days)
  return `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(dt.getDate()).padStart(2, '0')}`
}

function weekdayOf(dateStr) {
  const [y, m, d] = dateStr.split('-').map(Number)
  return WEEKDAY_NAMES[new Date(y, m - 1, d).getDay()]
}

export function AppointmentsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canBook = user?.role === 'ADMIN' || user?.role === 'STAFF' || user?.role === 'PATIENT'
  const canUpdateStatus = user?.role === 'ADMIN' || user?.role === 'DOCTOR' || user?.role === 'STAFF'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [statusFilter, setStatusFilter] = useState('')
  const [page, setPage] = useState(0)

  const [bookOpen, setBookOpen] = useState(false)
  const [doctors, setDoctors] = useState([])
  const [patients, setPatients] = useState([])
  const [doctorSchedules, setDoctorSchedules] = useState([])
  const [slotsInfo, setSlotsInfo] = useState(null)
  const [slotsLoading, setSlotsLoading] = useState(false)
  const [bookingError, setBookingError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [bookForm, setBookForm] = useState({
    patientId: '',
    doctorId: '',
    appointmentDate: localTodayStr(),
    startTime: '',
    endTime: '',
    reason: '',
  })
  const [cancelTarget, setCancelTarget] = useState(null)

  const loadAppointments = useCallback(async () => {
    setLoading(true)
    try {
      const res = await appointmentsApi.list({ status: statusFilter || undefined, page, size: 10 })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [statusFilter, page, showToast])

  useEffect(() => {
    loadAppointments()
  }, [loadAppointments])

  const fetchSlots = async (doctorId, date) => {
    if (!doctorId || !date) return
    setSlotsLoading(true)
    setBookingError('')
    try {
      const res = await schedulesApi.getSlots(doctorId, date)
      setSlotsInfo(res)
      setBookForm((p) => ({ ...p, startTime: '', endTime: '' }))
    } catch (err) {
      const msg = extractErrorMessage(err)
      setBookingError(msg)
      showToast(msg, 'error')
    } finally {
      setSlotsLoading(false)
    }
  }

  const handleDoctorSelection = async (docId, currentDate) => {
    setBookingError('')
    setSlotsInfo(null)
    setDoctorSchedules([])
    if (!docId) {
      setBookForm((p) => ({ ...p, doctorId: '', startTime: '', endTime: '' }))
      return
    }
    try {
      const sch = await schedulesApi.listByDoctor(docId)
      const activeDays = [...new Set((sch || []).filter((s) => s.isActive !== false).map((s) => s.dayOfWeek))]
      setDoctorSchedules(activeDays)

      let targetDate = currentDate || localTodayStr()
      if (activeDays.length > 0 && !activeDays.includes(weekdayOf(targetDate))) {
        const base = localTodayStr()
        for (let offset = 0; offset < 14; offset++) {
          const candidate = addDaysStr(base, offset)
          if (activeDays.includes(weekdayOf(candidate))) {
            targetDate = candidate
            break
          }
        }
      }

      setBookForm((p) => ({
        ...p,
        doctorId: String(docId),
        appointmentDate: targetDate,
        startTime: '',
        endTime: '',
      }))
      await fetchSlots(docId, targetDate)
    } catch (err) {
      const msg = extractErrorMessage(err)
      setBookingError(msg)
      showToast(msg, 'error')
    }
  }

  const openBookingModal = async () => {
    const today = localTodayStr()
    setBookOpen(true)
    setBookingError('')
    setSlotsInfo(null)
    setDoctorSchedules([])
    setBookForm({
      patientId: '',
      doctorId: '',
      appointmentDate: today,
      startTime: '',
      endTime: '',
      reason: '',
    })
    try {
      const docRes = await doctorsApi.list({ available: true, page: 0, size: 50 })
      const availableDocs = docRes.content || []
      setDoctors(availableDocs)
      if (user?.role !== 'PATIENT') {
        const patRes = await patientsApi.list({ page: 0, size: 50 })
        setPatients(patRes.content || [])
      }
      if (availableDocs.length > 0) {
        await handleDoctorSelection(String(availableDocs[0].id), today)
      }
    } catch (err) {
      const msg = extractErrorMessage(err)
      setBookingError(msg)
      showToast(msg, 'error')
    }
  }

  const handleBook = async (e) => {
    e.preventDefault()
    setBookingError('')
    if (user?.role !== 'PATIENT' && !bookForm.patientId) {
      const msg = 'Please select a patient'
      setBookingError(msg)
      showToast(msg, 'error')
      return
    }
    if (!bookForm.startTime) {
      const msg = 'Please select an available time slot'
      setBookingError(msg)
      showToast(msg, 'error')
      return
    }
    setSubmitting(true)
    try {
      await appointmentsApi.book({
        patientId: user?.role === 'PATIENT' ? null : Number(bookForm.patientId),
        doctorId: Number(bookForm.doctorId),
        appointmentDate: bookForm.appointmentDate,
        startTime: bookForm.startTime,
        endTime: bookForm.endTime,
        reason: bookForm.reason,
      })
      showToast('Appointment booked successfully')
      setBookOpen(false)
      loadAppointments()
    } catch (err) {
      const msg = extractErrorMessage(err)
      setBookingError(msg)
      showToast(msg, 'error')
    } finally {
      setSubmitting(false)
    }
  }

  const handleConfirmCancel = async () => {
    if (!cancelTarget) return
    try {
      await appointmentsApi.cancel(cancelTarget.id, 'Cancelled via portal')
      showToast('Appointment cancelled and slot freed')
      setCancelTarget(null)
      loadAppointments()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleStatusChange = async (id, nextStatus) => {
    try {
      await appointmentsApi.updateStatus(id, nextStatus)
      showToast(`Appointment marked ${nextStatus}`)
      loadAppointments()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Appointments"
        description="Conflict-free slot scheduling with active booking limits (max 4 per patient)"
        actions={
          canBook && (
            <button type="button" onClick={openBookingModal} className="btn-primary">
              <Plus className="w-4 h-4" /> Book Appointment
            </button>
          )
        }
      />

      <SectionCard noPadding>
        <div className="p-4 border-b border-slate-200/80 flex items-center justify-between gap-3">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value)
              setPage(0)
            }}
            className="field-select"
          >
            <option value="">All Statuses</option>
            {['SCHEDULED', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'NO_SHOW'].map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No appointments found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Patient</th>
                    <th>Doctor</th>
                    <th>Date &amp; Slot</th>
                    <th>Status</th>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((a) => (
                    <tr key={a.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{a.appointmentCode}</td>
                      <td className="font-medium text-slate-900">{a.patientName}</td>
                      <td>
                        <p className="text-slate-900 font-medium">{a.doctorName}</p>
                        <p className="text-[11px] text-slate-500">{a.departmentName}</p>
                      </td>
                      <td className="tabular-nums text-slate-600">
                        {a.appointmentDate} • {String(a.startTime).slice(0, 5)}–{String(a.endTime).slice(0, 5)}
                      </td>
                      <td><StatusBadge value={a.status} /></td>
                      <td className="text-right space-x-3">
                        {canUpdateStatus && a.status === 'SCHEDULED' && (
                          <button type="button" onClick={() => handleStatusChange(a.id, 'CONFIRMED')} className="text-xs font-medium text-[#0F5C6E] hover:underline">
                            Confirm
                          </button>
                        )}
                        {canUpdateStatus && (a.status === 'SCHEDULED' || a.status === 'CONFIRMED') && (
                          <button type="button" onClick={() => handleStatusChange(a.id, 'COMPLETED')} className="text-xs font-medium text-emerald-700 hover:underline">
                            Complete
                          </button>
                        )}
                        {(a.status === 'SCHEDULED' || a.status === 'CONFIRMED') && user?.role !== 'BILLING' && (
                          <button type="button" onClick={() => setCancelTarget(a)} className="text-xs font-medium text-rose-700 hover:underline">
                            Cancel
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PaginationBar page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />
          </>
        )}
      </SectionCard>

      <Modal open={bookOpen} title="Book Appointment" onClose={() => setBookOpen(false)} maxWidth="max-w-xl">
        <form onSubmit={handleBook} className="space-y-4">
          {bookingError && (
            <div className="p-3 rounded-md bg-rose-50 border border-rose-200 text-xs text-rose-800 font-medium">
              {bookingError}
            </div>
          )}

          {user?.role !== 'PATIENT' && (
            <div>
              <label className="field-label">Patient *</label>
              <select
                required
                value={bookForm.patientId}
                onChange={(e) => setBookForm((p) => ({ ...p, patientId: e.target.value }))}
                className="field-select w-full"
              >
                <option value="">Select patient...</option>
                {patients.map((pt) => (
                  <option key={pt.id} value={pt.id}>
                    {pt.fullName} ({pt.patientCode})
                  </option>
                ))}
              </select>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="field-label">Doctor *</label>
              <select
                required
                value={bookForm.doctorId}
                onChange={(e) => handleDoctorSelection(e.target.value, bookForm.appointmentDate)}
                className="field-select w-full"
              >
                <option value="">Select doctor...</option>
                {doctors.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.fullName} ({d.departmentName})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="field-label">Appointment Date *</label>
              <input
                type="date"
                required
                min={localTodayStr()}
                value={bookForm.appointmentDate}
                onChange={(e) => {
                  const d = e.target.value
                  setBookForm((p) => ({ ...p, appointmentDate: d }))
                  fetchSlots(bookForm.doctorId, d)
                }}
                className="field-input"
              />
            </div>
          </div>

          {bookForm.doctorId && (
            <p className="text-xs text-[#0F5C6E] bg-[#F0F7F9] border border-[#CBE2E7] rounded-md px-3 py-2">
              {doctorSchedules.length > 0
                ? `Doctor working days: ${doctorSchedules.join(', ')}`
                : 'No weekly schedule shifts found for this doctor yet.'}
            </p>
          )}

          {slotsLoading ? (
            <p className="text-xs text-slate-500 py-2">Loading available time slots...</p>
          ) : slotsInfo && (
            <div>
              <label className="field-label">Available Slots ({slotsInfo.date})</label>
              {slotsInfo.onLeave ? (
                <p className="text-xs text-amber-800 bg-amber-50 p-3 rounded-md border border-amber-200">
                  Doctor is on approved leave on this date. Pick another working day.
                </p>
              ) : slotsInfo.slots.length === 0 ? (
                <p className="text-xs text-slate-600 bg-slate-50 p-3 rounded-md border border-slate-200">
                  No working shift configured for {weekdayOf(slotsInfo.date)}. Choose one of the working days listed above.
                </p>
              ) : (
                <div className="grid grid-cols-3 sm:grid-cols-4 gap-2">
                  {slotsInfo.slots.map((slot) => {
                    const selected = bookForm.startTime === slot.startTime
                    return (
                      <button
                        key={slot.startTime}
                        type="button"
                        disabled={!slot.available}
                        onClick={() => setBookForm((p) => ({ ...p, startTime: slot.startTime, endTime: slot.endTime }))}
                        className={`h-9 px-2 rounded-md border text-center font-mono text-xs tabular-nums transition-colors ${
                          !slot.available
                            ? 'bg-slate-100 text-slate-400 border-slate-200 cursor-not-allowed line-through'
                            : selected
                              ? 'bg-[#0F5C6E] text-white border-[#0B4A59] font-semibold'
                              : 'bg-white hover:bg-[#F0F7F9] border-slate-300 text-slate-800'
                        }`}
                      >
                        {String(slot.startTime).slice(0, 5)}
                      </button>
                    )
                  })}
                </div>
              )}
            </div>
          )}

          <div>
            <label className="field-label">Reason for Visit</label>
            <input
              value={bookForm.reason}
              onChange={(e) => setBookForm((p) => ({ ...p, reason: e.target.value }))}
              placeholder="Symptoms or consultation purpose..."
              className="field-input"
            />
          </div>

          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setBookOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" disabled={submitting} className="btn-primary">
              {submitting ? 'Booking...' : 'Confirm Booking'}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={Boolean(cancelTarget)}
        title="Cancel Appointment"
        message={cancelTarget ? `Cancel appointment ${cancelTarget.appointmentCode} on ${cancelTarget.appointmentDate}?` : ''}
        danger
        confirmLabel="Cancel Appointment"
        onConfirm={handleConfirmCancel}
        onCancel={() => setCancelTarget(null)}
      />
    </div>
  )
}
