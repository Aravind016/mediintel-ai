import { useCallback, useEffect, useState } from 'react'
import { Plus, Search } from 'lucide-react'
import { patientsApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

const EMPTY_PATIENT = {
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
  allergies: '',
  chronicConditions: '',
  medicalHistorySummary: '',
}

export function PatientsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canEdit = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const isDoctor = user?.role === 'DOCTOR'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [filters, setFilters] = useState({ gender: '', bloodGroup: '', search: '', page: 0 })
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState(null)
  const [viewing, setViewing] = useState(null)
  const [form, setForm] = useState(EMPTY_PATIENT)

  const loadPatients = useCallback(async () => {
    setLoading(true)
    try {
      const res = await patientsApi.list({
        gender: filters.gender || undefined,
        bloodGroup: filters.bloodGroup || undefined,
        search: filters.search || undefined,
        assignedOnly: isDoctor || undefined,
        page: filters.page,
        size: 10,
      })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [filters, isDoctor, showToast])

  useEffect(() => {
    loadPatients()
  }, [loadPatients])

  const openCreate = () => {
    setEditing(null)
    setForm(EMPTY_PATIENT)
    setModalOpen(true)
  }

  const openEdit = (p) => {
    setEditing(p)
    setForm({
      fullName: p.fullName || '',
      email: p.email || '',
      password: '',
      phone: p.phone || '',
      gender: p.gender || 'MALE',
      age: p.age ?? '',
      bloodGroup: p.bloodGroup || '',
      address: p.address || '',
      emergencyContactName: p.emergencyContactName || '',
      emergencyContactPhone: p.emergencyContactPhone || '',
      allergies: p.allergies || '',
      chronicConditions: p.chronicConditions || '',
      medicalHistorySummary: p.medicalHistorySummary || '',
    })
    setModalOpen(true)
  }

  const handleSave = async (e) => {
    e.preventDefault()
    try {
      const payload = {
        ...form,
        age: form.age === '' ? null : Number(form.age),
        bloodGroup: form.bloodGroup || null,
      }
      if (editing) {
        await patientsApi.update(editing.id, payload)
        showToast('Patient updated')
      } else {
        await patientsApi.create({ ...payload, password: form.password || null })
        showToast('Patient registered')
      }
      setModalOpen(false)
      loadPatients()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title={isDoctor ? 'Assigned Patients' : 'Patient Directory'}
        description={
          isDoctor
            ? 'Patients assigned to you via appointments, inpatient admissions, or consultations'
            : 'Search registered patients, emergency contacts, allergies, and medical history'
        }
        actions={
          canEdit && (
            <button type="button" onClick={openCreate} className="btn-primary">
              <Plus className="w-4 h-4" /> Register Patient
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
              placeholder="Search by Patient ID, name, email, or phone..."
              value={filters.search}
              onChange={(e) => setFilters((p) => ({ ...p, search: e.target.value, page: 0 }))}
              className="field-input pl-9"
            />
          </div>
          <select
            value={filters.gender}
            onChange={(e) => setFilters((p) => ({ ...p, gender: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Genders</option>
            <option value="MALE">Male</option>
            <option value="FEMALE">Female</option>
            <option value="OTHER">Other</option>
          </select>
          <select
            value={filters.bloodGroup}
            onChange={(e) => setFilters((p) => ({ ...p, bloodGroup: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Blood Groups</option>
            {['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'].map((bg) => (
              <option key={bg} value={bg}>{bg}</option>
            ))}
          </select>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No patients found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Patient ID</th>
                    <th>Name</th>
                    <th>Age / Gender</th>
                    <th>Blood Group</th>
                    <th>Phone</th>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((p) => (
                    <tr key={p.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{p.patientCode}</td>
                      <td className="font-medium text-slate-900">{p.fullName}</td>
                      <td className="text-slate-600 tabular-nums">{p.age ?? '—'} yrs • {p.gender}</td>
                      <td>
                        {p.bloodGroup ? (
                          <span className="px-2 py-0.5 rounded bg-rose-50 border border-rose-200 text-rose-800 text-xs font-semibold">
                            {p.bloodGroup}
                          </span>
                        ) : (
                          '—'
                        )}
                      </td>
                      <td className="text-slate-600 tabular-nums">{p.phone || '—'}</td>
                      <td className="text-right space-x-3">
                        <button type="button" onClick={() => setViewing(p)} className="text-xs font-medium text-slate-700 hover:underline">
                          Profile
                        </button>
                        {canEdit && (
                          <button type="button" onClick={() => openEdit(p)} className="text-xs font-medium text-[#0F5C6E] hover:underline">
                            Edit
                          </button>
                        )}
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

      <Modal open={modalOpen} title={editing ? `Edit ${editing.patientCode}` : 'Register Patient'} onClose={() => setModalOpen(false)} maxWidth="max-w-2xl">
        <form onSubmit={handleSave} className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
          <div>
            <label className="field-label">Full Name *</label>
            <input required value={form.fullName} onChange={(e) => setForm((p) => ({ ...p, fullName: e.target.value }))} className="field-input" />
          </div>
          {!editing && (
            <>
              <div>
                <label className="field-label">Email *</label>
                <input type="email" required value={form.email} onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))} className="field-input" />
              </div>
              <div>
                <label className="field-label">Portal Password (optional, min 8 chars)</label>
                <input type="password" minLength={8} value={form.password} onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))} className="field-input" />
              </div>
            </>
          )}
          <div>
            <label className="field-label">Phone</label>
            <input value={form.phone} onChange={(e) => setForm((p) => ({ ...p, phone: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Gender *</label>
            <select value={form.gender} onChange={(e) => setForm((p) => ({ ...p, gender: e.target.value }))} className="field-select w-full">
              <option value="MALE">Male</option>
              <option value="FEMALE">Female</option>
              <option value="OTHER">Other</option>
            </select>
          </div>
          <div>
            <label className="field-label">Age</label>
            <input type="number" min={0} max={130} value={form.age} onChange={(e) => setForm((p) => ({ ...p, age: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Blood Group</label>
            <select value={form.bloodGroup} onChange={(e) => setForm((p) => ({ ...p, bloodGroup: e.target.value }))} className="field-select w-full">
              <option value="">Select</option>
              {['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'].map((bg) => (
                <option key={bg} value={bg}>{bg}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="field-label">Emergency Contact Name</label>
            <input value={form.emergencyContactName} onChange={(e) => setForm((p) => ({ ...p, emergencyContactName: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Emergency Contact Phone</label>
            <input value={form.emergencyContactPhone} onChange={(e) => setForm((p) => ({ ...p, emergencyContactPhone: e.target.value }))} className="field-input" />
          </div>
          <div className="sm:col-span-2">
            <label className="field-label">Allergies</label>
            <input value={form.allergies} onChange={(e) => setForm((p) => ({ ...p, allergies: e.target.value }))} className="field-input" />
          </div>
          <div className="sm:col-span-2">
            <label className="field-label">Chronic Conditions</label>
            <input value={form.chronicConditions} onChange={(e) => setForm((p) => ({ ...p, chronicConditions: e.target.value }))} className="field-input" />
          </div>
          <div className="sm:col-span-2">
            <label className="field-label">Medical History Summary</label>
            <textarea rows={3} value={form.medicalHistorySummary} onChange={(e) => setForm((p) => ({ ...p, medicalHistorySummary: e.target.value }))} className="field-textarea" />
          </div>
          <div className="sm:col-span-2 pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setModalOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">{editing ? 'Save Changes' : 'Register Patient'}</button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(viewing)} title={viewing ? `${viewing.fullName} (${viewing.patientCode})` : ''} onClose={() => setViewing(null)}>
        {viewing && (
          <div className="space-y-4 text-[13px] text-slate-700">
            <div className="grid grid-cols-2 gap-3 p-3.5 rounded-md bg-slate-50 border border-slate-200">
              <p><span className="text-slate-500 block text-[11px]">Email</span><strong>{viewing.email}</strong></p>
              <p><span className="text-slate-500 block text-[11px]">Phone</span><strong>{viewing.phone || '—'}</strong></p>
              <p><span className="text-slate-500 block text-[11px]">Age / Gender</span><strong>{viewing.age ?? '—'} / {viewing.gender}</strong></p>
              <p><span className="text-slate-500 block text-[11px]">Blood Group</span><strong>{viewing.bloodGroup || '—'}</strong></p>
              <p><span className="text-slate-500 block text-[11px]">Emergency Contact</span><strong>{viewing.emergencyContactName || '—'}</strong></p>
              <p><span className="text-slate-500 block text-[11px]">Emergency Phone</span><strong>{viewing.emergencyContactPhone || '—'}</strong></p>
            </div>
            <div className="space-y-2 text-xs">
              <p><strong>Address:</strong> {viewing.address || '—'}</p>
              <p><strong>Allergies:</strong> {viewing.allergies || 'None recorded'}</p>
              <p><strong>Chronic Conditions:</strong> {viewing.chronicConditions || 'None recorded'}</p>
            </div>
            <div className="p-3.5 rounded-md bg-slate-50 border border-slate-200 text-xs">
              <p className="font-semibold text-slate-900 mb-1">Medical History Summary</p>
              <p className="leading-relaxed">{viewing.medicalHistorySummary || 'No summary recorded.'}</p>
            </div>
          </div>
        )}
      </Modal>
    </div>
  )
}
