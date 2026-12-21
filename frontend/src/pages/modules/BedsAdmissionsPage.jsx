import { useCallback, useEffect, useState } from 'react'
import { AlertTriangle, BedDouble, Plus } from 'lucide-react'
import { admissionsApi, bedsApi, doctorsApi, patientsApi, resourcesApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { Modal } from '../../components/Modal'
import { ConfirmModal } from '../../components/ConfirmModal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

export function BedsAdmissionsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canOperate = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const canAdmitDischarge = canOperate || user?.role === 'DOCTOR'

  const [wards, setWards] = useState([])
  const [beds, setBeds] = useState([])
  const [admissions, setAdmissions] = useState([])
  const [selectedWardId, setSelectedWardId] = useState('')
  const [loading, setLoading] = useState(true)

  const [admitOpen, setAdmitOpen] = useState(false)
  const [patients, setPatients] = useState([])
  const [doctors, setDoctors] = useState([])
  const [admitForm, setAdmitForm] = useState({
    patientId: '',
    admittingDoctorId: '',
    wardId: '',
    bedId: '',
    severity: 'MEDIUM',
    reason: '',
  })
  const [dischargeTarget, setDischargeTarget] = useState(null)
  const [dischargeSummary, setDischargeSummary] = useState('')
  const [bedAdvice, setBedAdvice] = useState(null)

  const loadAll = useCallback(async () => {
    setLoading(true)
    try {
      const [admRes] = await Promise.all([admissionsApi.list({ page: 0, size: 25 })])
      setAdmissions(admRes.content || [])

      if (user?.role !== 'PATIENT') {
        const [wRes, bRes] = await Promise.all([
          bedsApi.wards(),
          bedsApi.list({ wardId: selectedWardId || undefined, page: 0, size: 100 }),
        ])
        setWards(wRes || [])
        setBeds(bRes.content || [])
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [selectedWardId, user?.role, showToast])

  useEffect(() => {
    loadAll()
  }, [loadAll])

  const fetchBedRecommendation = async (severityVal) => {
    try {
      const rec = await resourcesApi.recommendBed(severityVal || 'MEDIUM')
      setBedAdvice(rec)
    } catch {
      setBedAdvice(null)
    }
  }

  const openAdmitModal = async () => {
    setAdmitOpen(true)
    fetchBedRecommendation(admitForm.severity)
    try {
      const [pRes, dRes] = await Promise.all([
        patientsApi.list({ page: 0, size: 50 }),
        doctorsApi.list({ page: 0, size: 50 }),
      ])
      setPatients(pRes.content || [])
      setDoctors(dRes.content || [])
      if (wards.length > 0 && !admitForm.wardId) {
        setAdmitForm((p) => ({ ...p, wardId: String(wards[0].wardId) }))
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleAdmit = async (e) => {
    e.preventDefault()
    try {
      await admissionsApi.admit({
        patientId: Number(admitForm.patientId),
        admittingDoctorId: Number(admitForm.admittingDoctorId),
        wardId: Number(admitForm.wardId),
        bedId: admitForm.bedId ? Number(admitForm.bedId) : null,
        severity: admitForm.severity,
        reason: admitForm.reason,
      })
      showToast('Patient admitted and bed allocated')
      setAdmitOpen(false)
      setAdmitForm({ patientId: '', admittingDoctorId: '', wardId: '', bedId: '', severity: 'MEDIUM', reason: '' })
      loadAll()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleDischarge = async () => {
    if (!dischargeTarget) return
    try {
      await admissionsApi.discharge(dischargeTarget.id, dischargeSummary || 'Discharged in stable condition')
      showToast('Patient discharged and bed released')
      setDischargeTarget(null)
      setDischargeSummary('')
      loadAll()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const toggleBedMaintenance = async (bed) => {
    try {
      const next = bed.status === 'MAINTENANCE' ? 'AVAILABLE' : 'MAINTENANCE'
      await bedsApi.updateStatus(bed.id, { status: next })
      showToast(`Bed ${bed.bedNumber} marked ${next}`)
      loadAll()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const availableBedsForWard = beds.filter(
    (b) => b.status === 'AVAILABLE' && (!admitForm.wardId || String(b.wardId) === String(admitForm.wardId)),
  )

  return (
    <div className="space-y-6">
      <PageHeader
        title="Beds, Wards & Admissions"
        description="Monitor live ward capacity, atomic bed allocation, and inpatient discharge workflows"
        actions={
          canAdmitDischarge && (
            <button type="button" onClick={openAdmitModal} className="btn-primary">
              <Plus className="w-4 h-4" /> Admit Patient
            </button>
          )
        }
      />

      {loading ? (
        <LoadingState />
      ) : (
        <>
          {user?.role !== 'PATIENT' && (
            <>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                {wards.map((w) => {
                  const selected = String(selectedWardId) === String(w.wardId)
                  return (
                    <div
                      key={w.wardId}
                      onClick={() => setSelectedWardId(selected ? '' : String(w.wardId))}
                      className={`cursor-pointer bg-white rounded-xl border p-4 shadow-card transition ${
                        selected ? 'border-[#0F5C6E] ring-2 ring-[#0F5C6E]/15' : 'border-slate-200 hover:border-slate-300'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <h3 className="font-semibold text-slate-900 text-sm">{w.wardName}</h3>
                        {w.shortageAlert && (
                          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full border border-rose-200 bg-rose-50 text-rose-700 text-[11px] font-medium">
                            <AlertTriangle className="w-3 h-3" /> Low Beds
                          </span>
                        )}
                      </div>
                      <p className="text-xs text-slate-500 mt-1 tabular-nums">
                        Floor {w.floorNumber} • ₹{w.dailyRate}/day
                      </p>
                      <div className="mt-3 pt-2.5 border-t border-slate-100 flex items-center justify-between text-xs tabular-nums">
                        <span className="text-emerald-700 font-semibold">{w.availableBeds} Available</span>
                        <span className="text-rose-700 font-semibold">{w.occupiedBeds} Occupied</span>
                        <span className="text-amber-700">{w.maintenanceBeds} Maint.</span>
                      </div>
                    </div>
                  )
                })}
              </div>

              <SectionCard
                title={`Bed Matrix (${beds.length} beds)`}
                action={
                  selectedWardId && (
                    <button type="button" onClick={() => setSelectedWardId('')} className="text-xs font-medium text-[#0F5C6E] hover:underline">
                      Show All Wards
                    </button>
                  )
                }
              >
                <div className="grid grid-cols-2 sm:grid-cols-5 lg:grid-cols-10 gap-2">
                  {beds.map((b) => (
                    <div
                      key={b.id}
                      className={`p-2.5 rounded-xl border text-center text-xs ${
                        b.status === 'AVAILABLE'
                          ? 'bg-emerald-50/70 border-emerald-200 text-emerald-900'
                          : b.status === 'OCCUPIED'
                            ? 'bg-rose-50/70 border-rose-200 text-rose-900'
                            : 'bg-amber-50/70 border-amber-200 text-amber-900'
                      }`}
                    >
                      <BedDouble className="w-4 h-4 mx-auto mb-1 opacity-80" />
                      <p className="font-mono font-semibold">{b.bedNumber}</p>
                      <p className="text-[10px] uppercase tracking-wide">{b.status}</p>
                      {canOperate && b.status !== 'OCCUPIED' && (
                        <button
                          type="button"
                          onClick={() => toggleBedMaintenance(b)}
                          className="mt-1 text-[10px] underline opacity-80 hover:opacity-100"
                        >
                          {b.status === 'MAINTENANCE' ? 'Set Ready' : 'Maint.'}
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              </SectionCard>
            </>
          )}

          <SectionCard title="Admissions History" noPadding>
            {admissions.length === 0 ? (
              <div className="p-5">
                <EmptyState message="No admission records found." />
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Code</th>
                      <th>Patient</th>
                      <th>Ward / Bed</th>
                      <th>Doctor</th>
                      <th>Severity</th>
                      <th>Status</th>
                      <th className="text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {admissions.map((adm) => (
                      <tr key={adm.id}>
                        <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{adm.admissionCode}</td>
                        <td className="font-medium text-slate-900">{adm.patientName}</td>
                        <td>
                          {adm.wardName} • <strong>{adm.bedNumber || '—'}</strong>
                        </td>
                        <td>{adm.admittingDoctorName}</td>
                        <td><StatusBadge value={adm.severity} /></td>
                        <td><StatusBadge value={adm.status} /></td>
                        <td className="text-right">
                          {canAdmitDischarge && adm.status === 'ADMITTED' && (
                            <button
                              type="button"
                              onClick={() => setDischargeTarget(adm)}
                              className="text-xs font-medium text-rose-700 hover:underline"
                            >
                              Discharge
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </SectionCard>
        </>
      )}

      <Modal open={admitOpen} title="Admit Patient & Allocate Bed" onClose={() => setAdmitOpen(false)}>
        <form onSubmit={handleAdmit} className="space-y-3.5">
          <div>
            <label className="field-label">Patient *</label>
            <select required value={admitForm.patientId} onChange={(e) => setAdmitForm((p) => ({ ...p, patientId: e.target.value }))} className="field-select w-full">
              <option value="">Select patient...</option>
              {patients.map((pt) => <option key={pt.id} value={pt.id}>{pt.fullName} ({pt.patientCode})</option>)}
            </select>
          </div>
          <div>
            <label className="field-label">Admitting Doctor *</label>
            <select required value={admitForm.admittingDoctorId} onChange={(e) => setAdmitForm((p) => ({ ...p, admittingDoctorId: e.target.value }))} className="field-select w-full">
              <option value="">Select doctor...</option>
              {doctors.map((d) => <option key={d.id} value={d.id}>{d.fullName} ({d.departmentName})</option>)}
            </select>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="field-label">Ward *</label>
              <select required value={admitForm.wardId} onChange={(e) => setAdmitForm((p) => ({ ...p, wardId: e.target.value, bedId: '' }))} className="field-select w-full">
                {wards.map((w) => <option key={w.wardId} value={w.wardId}>{w.wardName} ({w.availableBeds} free)</option>)}
              </select>
            </div>
            <div>
              <label className="field-label">Specific Bed (optional)</label>
              <select value={admitForm.bedId} onChange={(e) => setAdmitForm((p) => ({ ...p, bedId: e.target.value }))} className="field-select w-full">
                <option value="">Auto-assign available bed</option>
                {availableBedsForWard.map((b) => <option key={b.id} value={b.id}>{b.bedNumber}</option>)}
              </select>
            </div>
          </div>
          <div>
            <label className="field-label">Admission Severity *</label>
            <select
              value={admitForm.severity}
              onChange={(e) => {
                const sev = e.target.value
                setAdmitForm((p) => ({ ...p, severity: sev }))
                fetchBedRecommendation(sev)
              }}
              className="field-select w-full"
            >
              {['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map((s) => <option key={s} value={s}>{s}</option>)}
            </select>
            {bedAdvice && (
              <p className="mt-1.5 text-[11px] text-[#0F5C6E] bg-[#F0F7F9] border border-[#CBE2E7] rounded px-2.5 py-1.5">
                <strong>Recommended Ward:</strong> {bedAdvice.wardName} — {bedAdvice.optimizationReason}
              </p>
            )}
          </div>
          <div>
            <label className="field-label">Reason for Admission *</label>
            <textarea required rows={2} value={admitForm.reason} onChange={(e) => setAdmitForm((p) => ({ ...p, reason: e.target.value }))} className="field-textarea" />
          </div>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setAdmitOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Admit &amp; Lock Bed</button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(dischargeTarget)} title="Confirm Discharge & Bed Release" onClose={() => setDischargeTarget(null)} maxWidth="max-w-md">
        {dischargeTarget && (
          <div className="space-y-4">
            <p className="text-[13px] text-slate-600">
              Discharging <strong className="text-slate-900">{dischargeTarget.patientName}</strong> ({dischargeTarget.admissionCode}) will automatically release bed{' '}
              <strong className="text-slate-900">{dischargeTarget.bedNumber}</strong>.
            </p>
            <div>
              <label className="field-label">Discharge Summary</label>
              <textarea
                rows={3}
                value={dischargeSummary}
                onChange={(e) => setDischargeSummary(e.target.value)}
                placeholder="Clinical recovery summary & follow-up instructions..."
                className="field-textarea"
              />
            </div>
            <div className="pt-2 border-t border-slate-100 flex justify-end gap-2">
              <button type="button" onClick={() => setDischargeTarget(null)} className="btn-secondary">Cancel</button>
              <button type="button" onClick={handleDischarge} className="btn-danger">Confirm Discharge</button>
            </div>
          </div>
        )}
      </Modal>

      <ConfirmModal open={false} onCancel={() => {}} onConfirm={() => {}} />
    </div>
  )
}
