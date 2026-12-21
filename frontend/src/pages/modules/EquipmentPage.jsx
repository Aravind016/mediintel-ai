import { useCallback, useEffect, useState } from 'react'
import { Plus, Search } from 'lucide-react'
import { departmentsApi, equipmentApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

export function EquipmentPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [departments, setDepartments] = useState([])
  const [loading, setLoading] = useState(true)
  const [filters, setFilters] = useState({ status: '', search: '', page: 0 })
  const [createOpen, setCreateOpen] = useState(false)
  const [form, setForm] = useState({ assetCode: '', name: '', category: 'Diagnostics', departmentId: '', serialNumber: '', notes: '' })

  const loadEquipment = useCallback(async () => {
    setLoading(true)
    try {
      const [eq, depts] = await Promise.all([
        equipmentApi.list({ status: filters.status || undefined, search: filters.search || undefined, page: filters.page, size: 10 }),
        departmentsApi.list(false),
      ])
      setData(eq)
      setDepartments(depts)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [filters, showToast])

  useEffect(() => {
    loadEquipment()
  }, [loadEquipment])

  const handleRegister = async (e) => {
    e.preventDefault()
    try {
      await equipmentApi.register({ ...form, departmentId: form.departmentId ? Number(form.departmentId) : null })
      showToast('Equipment registered')
      setCreateOpen(false)
      setForm({ assetCode: '', name: '', category: 'Diagnostics', departmentId: '', serialNumber: '', notes: '' })
      loadEquipment()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleAllocate = async (eq) => {
    try {
      await equipmentApi.allocate(eq.id, { departmentId: eq.departmentId, purpose: 'Operational deployment' })
      showToast(`Allocated ${eq.assetCode}`)
      loadEquipment()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleReturn = async (eq) => {
    try {
      await equipmentApi.returnEquipment(eq.id)
      showToast(`Returned ${eq.assetCode}`)
      loadEquipment()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleToggleMaintenance = async (eq) => {
    try {
      const next = eq.status === 'MAINTENANCE' ? 'AVAILABLE' : 'MAINTENANCE'
      await equipmentApi.updateStatus(eq.id, { status: next })
      showToast(`${eq.assetCode} marked ${next}`)
      loadEquipment()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Equipment & Assets"
        description="Conflict-free biomedical allocation, return tracking, and maintenance schedules"
        actions={
          canManage && (
            <button type="button" onClick={() => setCreateOpen(true)} className="btn-primary">
              <Plus className="w-4 h-4" /> Register Equipment
            </button>
          )
        }
      />

      <SectionCard noPadding>
        <div className="p-4 border-b border-slate-200/80 grid grid-cols-1 sm:grid-cols-3 gap-3">
          <div className="relative sm:col-span-2">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search asset code, name, or category..."
              value={filters.search}
              onChange={(e) => setFilters((p) => ({ ...p, search: e.target.value, page: 0 }))}
              className="field-input pl-9"
            />
          </div>
          <select
            value={filters.status}
            onChange={(e) => setFilters((p) => ({ ...p, status: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Statuses</option>
            {['AVAILABLE', 'IN_USE', 'MAINTENANCE', 'RETIRED'].map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No equipment found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Asset Code</th>
                    <th>Name &amp; Category</th>
                    <th>Department</th>
                    <th>Next Maintenance</th>
                    <th>Status</th>
                    {canManage && <th className="text-right">Actions</th>}
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((eq) => (
                    <tr key={eq.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{eq.assetCode}</td>
                      <td>
                        <p className="font-medium text-slate-900">{eq.name}</p>
                        <p className="text-[11px] text-slate-500">{eq.category}</p>
                      </td>
                      <td>{eq.departmentName || 'General'}</td>
                      <td className="tabular-nums text-slate-600">{eq.nextMaintenanceDate || '—'}</td>
                      <td><StatusBadge value={eq.status} /></td>
                      {canManage && (
                        <td className="text-right space-x-3">
                          {eq.status === 'AVAILABLE' && (
                            <button type="button" onClick={() => handleAllocate(eq)} className="text-xs font-medium text-[#0F5C6E] hover:underline">Allocate</button>
                          )}
                          {eq.status === 'IN_USE' && (
                            <button type="button" onClick={() => handleReturn(eq)} className="text-xs font-medium text-emerald-700 hover:underline">Return</button>
                          )}
                          {eq.status !== 'IN_USE' && (
                            <button type="button" onClick={() => handleToggleMaintenance(eq)} className="text-xs font-medium text-amber-700 hover:underline">
                              {eq.status === 'MAINTENANCE' ? 'Mark Ready' : 'Maintenance'}
                            </button>
                          )}
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PaginationBar page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={(page) => setFilters((p) => ({ ...p, page }))} />
          </>
        )}
      </SectionCard>

      <Modal open={createOpen} title="Register Hospital Equipment" onClose={() => setCreateOpen(false)}>
        <form onSubmit={handleRegister} className="space-y-3.5">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="field-label">Asset Code *</label>
              <input required value={form.assetCode} onChange={(e) => setForm((p) => ({ ...p, assetCode: e.target.value }))} className="field-input" />
            </div>
            <div>
              <label className="field-label">Category *</label>
              <input required value={form.category} onChange={(e) => setForm((p) => ({ ...p, category: e.target.value }))} className="field-input" />
            </div>
          </div>
          <div>
            <label className="field-label">Equipment Name *</label>
            <input required value={form.name} onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Department</label>
            <select value={form.departmentId} onChange={(e) => setForm((p) => ({ ...p, departmentId: e.target.value }))} className="field-select w-full">
              <option value="">General</option>
              {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
            </select>
          </div>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Register</button>
          </div>
        </form>
      </Modal>
    </div>
  )
}
