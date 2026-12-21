import { useCallback, useEffect, useState } from 'react'
import { FileText, Plus } from 'lucide-react'
import { medicalRecordsApi, patientsApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

export function MedicalRecordsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const isDoctor = user?.role === 'DOCTOR'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [page, setPage] = useState(0)
  const [viewing, setViewing] = useState(null)

  const [createOpen, setCreateOpen] = useState(false)
  const [patients, setPatients] = useState([])
  const [form, setForm] = useState({
    patientId: '',
    symptoms: '',
    diagnosis: '',
    treatmentPlan: '',
    vitalsSummary: '',
    clinicalNotes: '',
    medicationName: '',
    dosage: '',
    frequency: '',
    durationDays: 5,
  })

  const loadRecords = useCallback(async () => {
    setLoading(true)
    try {
      const res = await medicalRecordsApi.list({ page, size: 10 })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [page, showToast])

  useEffect(() => {
    loadRecords()
  }, [loadRecords])

  const openCreateModal = async () => {
    setCreateOpen(true)
    try {
      const res = await patientsApi.list({ page: 0, size: 50 })
      setPatients(res.content || [])
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleCreate = async (e) => {
    e.preventDefault()
    try {
      const prescriptions = form.medicationName.trim()
        ? [{
            medicationName: form.medicationName,
            dosage: form.dosage || '500 mg',
            frequency: form.frequency || 'Once daily',
            durationDays: Number(form.durationDays || 5),
          }]
        : []
      await medicalRecordsApi.create({
        patientId: Number(form.patientId),
        symptoms: form.symptoms,
        diagnosis: form.diagnosis,
        treatmentPlan: form.treatmentPlan,
        vitalsSummary: form.vitalsSummary,
        clinicalNotes: form.clinicalNotes,
        prescriptions,
      })
      showToast('Medical record saved')
      setCreateOpen(false)
      setForm({ patientId: '', symptoms: '', diagnosis: '', treatmentPlan: '', vitalsSummary: '', clinicalNotes: '', medicationName: '', dosage: '', frequency: '', durationDays: 5 })
      loadRecords()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Medical Records & Prescriptions"
        description="Clinician-authored consultation records with strict patient privacy controls"
        actions={
          isDoctor && (
            <button type="button" onClick={openCreateModal} className="btn-primary">
              <Plus className="w-4 h-4" /> New Consultation Record
            </button>
          )
        }
      />

      <SectionCard noPadding>
        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No medical records found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Record #</th>
                    <th>Patient</th>
                    <th>Doctor</th>
                    <th>Diagnosis</th>
                    <th>Prescriptions</th>
                    <th className="text-right">Details</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((rec) => (
                    <tr key={rec.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{rec.recordCode}</td>
                      <td className="font-medium text-slate-900">{rec.patientName}</td>
                      <td>{rec.doctorName}</td>
                      <td className="text-slate-800">{rec.diagnosis}</td>
                      <td className="tabular-nums">{rec.prescriptions?.length || 0} item(s)</td>
                      <td className="text-right">
                        <button type="button" onClick={() => setViewing(rec)} className="inline-flex items-center gap-1 text-xs font-medium text-[#0F5C6E] hover:underline">
                          <FileText className="w-3.5 h-3.5" /> View
                        </button>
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

      <Modal open={createOpen} title="Create Consultation Record & Prescription" onClose={() => setCreateOpen(false)} maxWidth="max-w-2xl">
        <form onSubmit={handleCreate} className="space-y-3.5">
          <div>
            <label className="field-label">Patient *</label>
            <select required value={form.patientId} onChange={(e) => setForm((p) => ({ ...p, patientId: e.target.value }))} className="field-select w-full">
              <option value="">Select patient...</option>
              {patients.map((pt) => <option key={pt.id} value={pt.id}>{pt.fullName} ({pt.patientCode})</option>)}
            </select>
          </div>
          <div>
            <label className="field-label">Diagnosis *</label>
            <input required value={form.diagnosis} onChange={(e) => setForm((p) => ({ ...p, diagnosis: e.target.value }))} className="field-input" />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="field-label">Symptoms</label>
              <textarea rows={2} value={form.symptoms} onChange={(e) => setForm((p) => ({ ...p, symptoms: e.target.value }))} className="field-textarea" />
            </div>
            <div>
              <label className="field-label">Vitals Summary</label>
              <textarea rows={2} value={form.vitalsSummary} onChange={(e) => setForm((p) => ({ ...p, vitalsSummary: e.target.value }))} className="field-textarea" />
            </div>
          </div>
          <div>
            <label className="field-label">Treatment Plan</label>
            <textarea rows={2} value={form.treatmentPlan} onChange={(e) => setForm((p) => ({ ...p, treatmentPlan: e.target.value }))} className="field-textarea" />
          </div>
          <div className="pt-3 border-t border-slate-200">
            <p className="text-xs font-semibold text-slate-900 mb-2">Initial Prescription (Optional)</p>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <input placeholder="Medication" value={form.medicationName} onChange={(e) => setForm((p) => ({ ...p, medicationName: e.target.value }))} className="field-input text-xs" />
              <input placeholder="Dosage (500 mg)" value={form.dosage} onChange={(e) => setForm((p) => ({ ...p, dosage: e.target.value }))} className="field-input text-xs" />
              <input placeholder="Frequency" value={form.frequency} onChange={(e) => setForm((p) => ({ ...p, frequency: e.target.value }))} className="field-input text-xs" />
              <input type="number" min={1} placeholder="Days" value={form.durationDays} onChange={(e) => setForm((p) => ({ ...p, durationDays: e.target.value }))} className="field-input text-xs" />
            </div>
          </div>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Save Record</button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(viewing)} title={viewing ? `${viewing.recordCode} — ${viewing.patientName}` : ''} onClose={() => setViewing(null)} maxWidth="max-w-xl">
        {viewing && (
          <div className="space-y-3 text-xs text-slate-700">
            <div className="p-3.5 rounded-md bg-slate-50 border border-slate-200 space-y-1.5">
              <p><strong>Doctor:</strong> {viewing.doctorName} ({viewing.doctorCode})</p>
              <p><strong>Diagnosis:</strong> {viewing.diagnosis}</p>
              {viewing.symptoms && <p><strong>Symptoms:</strong> {viewing.symptoms}</p>}
              {viewing.vitalsSummary && <p><strong>Vitals:</strong> {viewing.vitalsSummary}</p>}
              {viewing.treatmentPlan && <p><strong>Treatment Plan:</strong> {viewing.treatmentPlan}</p>}
              {viewing.clinicalNotes && <p><strong>Notes:</strong> {viewing.clinicalNotes}</p>}
            </div>
            <div className="pt-1">
              <p className="font-semibold text-slate-900 mb-2">Prescriptions</p>
              {(!viewing.prescriptions || viewing.prescriptions.length === 0) ? (
                <p className="text-slate-500">No medications prescribed.</p>
              ) : (
                <ul className="space-y-1.5">
                  {viewing.prescriptions.map((rx) => (
                    <li key={rx.id} className="p-2.5 rounded-md bg-slate-50 border border-slate-200">
                      <strong className="text-slate-900">{rx.medicationName}</strong> — {rx.dosage}, {rx.frequency} for {rx.durationDays} days
                      {rx.instructions ? ` (${rx.instructions})` : ''}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        )}
      </Modal>
    </div>
  )
}
