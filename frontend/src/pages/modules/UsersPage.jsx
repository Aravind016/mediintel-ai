import { useCallback, useEffect, useState } from 'react'
import { Plus, Search } from 'lucide-react'
import { usersApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { ConfirmModal } from '../../components/ConfirmModal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

const INITIAL_CREATE = { fullName: '', email: '', password: '', phone: '', role: 'STAFF' }

export function UsersPage() {
  const { showToast } = useToast()
  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [filters, setFilters] = useState({ role: '', status: '', search: '', page: 0 })
  const [createOpen, setCreateOpen] = useState(false)
  const [form, setForm] = useState(INITIAL_CREATE)
  const [confirmTarget, setConfirmTarget] = useState(null)

  const loadUsers = useCallback(async () => {
    setLoading(true)
    try {
      const res = await usersApi.list({
        role: filters.role || undefined,
        status: filters.status || undefined,
        search: filters.search || undefined,
        page: filters.page,
        size: 10,
      })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [filters, showToast])

  useEffect(() => {
    loadUsers()
  }, [loadUsers])

  const handleCreate = async (e) => {
    e.preventDefault()
    try {
      await usersApi.create(form)
      showToast('User created successfully')
      setCreateOpen(false)
      setForm(INITIAL_CREATE)
      loadUsers()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleStatusChange = async () => {
    if (!confirmTarget) return
    try {
      await usersApi.updateStatus(confirmTarget.user.id, confirmTarget.nextStatus)
      showToast(`User status updated to ${confirmTarget.nextStatus}`)
      setConfirmTarget(null)
      loadUsers()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="User & Role Management"
        description="Manage hospital accounts across Admin, Doctor, Staff, Billing, and Patient roles"
        actions={
          <button type="button" onClick={() => setCreateOpen(true)} className="btn-primary">
            <Plus className="w-4 h-4" /> Create User
          </button>
        }
      />

      <SectionCard noPadding>
        <div className="p-4 border-b border-slate-200/80 grid grid-cols-1 sm:grid-cols-4 gap-3">
          <div className="relative sm:col-span-2">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search by name or email..."
              value={filters.search}
              onChange={(e) => setFilters((p) => ({ ...p, search: e.target.value, page: 0 }))}
              className="field-input pl-9"
            />
          </div>
          <select
            value={filters.role}
            onChange={(e) => setFilters((p) => ({ ...p, role: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Roles</option>
            {['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT'].map((r) => (
              <option key={r} value={r}>{r}</option>
            ))}
          </select>
          <select
            value={filters.status}
            onChange={(e) => setFilters((p) => ({ ...p, status: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Statuses</option>
            {['ACTIVE', 'INACTIVE', 'LOCKED'].map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No users match the selected filters." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Email</th>
                    <th>Phone</th>
                    <th>Role</th>
                    <th>Status</th>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((u) => (
                    <tr key={u.id}>
                      <td className="font-medium text-slate-900">{u.fullName}</td>
                      <td className="text-slate-600">{u.email}</td>
                      <td className="text-slate-500 tabular-nums">{u.phone || '—'}</td>
                      <td><StatusBadge value={u.role} /></td>
                      <td><StatusBadge value={u.status} /></td>
                      <td className="text-right">
                        {u.status === 'ACTIVE' ? (
                          <button
                            type="button"
                            onClick={() => setConfirmTarget({ user: u, nextStatus: 'INACTIVE' })}
                            className="text-xs font-medium text-rose-700 hover:underline"
                          >
                            Deactivate
                          </button>
                        ) : (
                          <button
                            type="button"
                            onClick={() => setConfirmTarget({ user: u, nextStatus: 'ACTIVE' })}
                            className="text-xs font-medium text-emerald-700 hover:underline"
                          >
                            Activate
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

      <Modal open={createOpen} title="Create New User" onClose={() => setCreateOpen(false)}>
        <form onSubmit={handleCreate} className="space-y-4">
          <div>
            <label className="field-label">Full Name *</label>
            <input
              required
              minLength={2}
              value={form.fullName}
              onChange={(e) => setForm((p) => ({ ...p, fullName: e.target.value }))}
              className="field-input"
            />
          </div>
          <div>
            <label className="field-label">Email *</label>
            <input
              type="email"
              required
              value={form.email}
              onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))}
              className="field-input"
            />
          </div>
          <div>
            <label className="field-label">Password (min 8 chars) *</label>
            <input
              type="password"
              required
              minLength={8}
              value={form.password}
              onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))}
              className="field-input"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="field-label">Phone</label>
              <input
                value={form.phone}
                onChange={(e) => setForm((p) => ({ ...p, phone: e.target.value }))}
                className="field-input"
              />
            </div>
            <div>
              <label className="field-label">Role *</label>
              <select
                value={form.role}
                onChange={(e) => setForm((p) => ({ ...p, role: e.target.value }))}
                className="field-select w-full"
              >
                {['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT'].map((r) => (
                  <option key={r} value={r}>{r}</option>
                ))}
              </select>
            </div>
          </div>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Create User</button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={Boolean(confirmTarget)}
        title="Confirm Account Status Change"
        message={
          confirmTarget
            ? `Change status of ${confirmTarget.user.fullName} (${confirmTarget.user.email}) to ${confirmTarget.nextStatus}?`
            : ''
        }
        danger={confirmTarget?.nextStatus !== 'ACTIVE'}
        confirmLabel={confirmTarget?.nextStatus === 'ACTIVE' ? 'Activate' : 'Deactivate'}
        onConfirm={handleStatusChange}
        onCancel={() => setConfirmTarget(null)}
      />
    </div>
  )
}
