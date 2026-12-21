import { useCallback, useEffect, useState } from 'react'
import { Save } from 'lucide-react'
import { adminApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { PaginationBar } from '../../components/PaginationBar'
import { LoadingState } from '../../components/LoadingState'

export function AdminAuditSettingsPage() {
  const { showToast } = useToast()
  const [settings, setSettings] = useState([])
  const [audits, setAudits] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [filters, setFilters] = useState({ userRole: '', action: '', page: 0 })

  const loadData = useCallback(async () => {
    setLoading(true)
    try {
      const [s, a] = await Promise.all([
        adminApi.settings(),
        adminApi.auditLogs({
          userRole: filters.userRole || undefined,
          action: filters.action || undefined,
          page: filters.page,
          size: 12,
        }),
      ])
      setSettings(s || [])
      setAudits(a)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [filters, showToast])

  useEffect(() => {
    loadData()
  }, [loadData])

  const handleSaveSetting = async (setting) => {
    try {
      await adminApi.upsertSetting({
        settingKey: setting.settingKey,
        settingValue: setting.settingValue,
        description: setting.description,
      })
      showToast(`Saved ${setting.settingKey}`)
      loadData()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="System Settings & Audit Logs"
        description="Configure operational hospital thresholds and inspect immutable security audit trails"
      />

      {loading ? (
        <LoadingState />
      ) : (
        <>
          <SectionCard title="Hospital Configuration Settings">
            <div className="space-y-2.5">
              {settings.map((s) => (
                <div key={s.id} className="grid grid-cols-1 md:grid-cols-12 gap-3 items-center p-3 rounded-md bg-slate-50/70 border border-slate-200 text-xs">
                  <div className="md:col-span-4">
                    <p className="font-mono font-semibold text-slate-900">{s.settingKey}</p>
                    <p className="text-[11px] text-slate-500 mt-0.5">{s.description}</p>
                  </div>
                  <div className="md:col-span-6">
                    <input
                      value={s.settingValue}
                      onChange={(e) => {
                        const val = e.target.value
                        setSettings((prev) => prev.map((item) => (item.id === s.id ? { ...item, settingValue: val } : item)))
                      }}
                      className="field-input"
                    />
                  </div>
                  <div className="md:col-span-2 md:text-right">
                    <button
                      type="button"
                      onClick={() => handleSaveSetting(s)}
                      className="btn-primary w-full md:w-auto"
                    >
                      <Save className="w-3.5 h-3.5" /> Save
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </SectionCard>

          <SectionCard
            title="Audit Trail"
            action={
              <div className="flex flex-wrap gap-2">
                <input
                  placeholder="Filter action (e.g. LOGIN, BOOK)..."
                  value={filters.action}
                  onChange={(e) => setFilters((p) => ({ ...p, action: e.target.value, page: 0 }))}
                  className="field-input w-48"
                />
                <select
                  value={filters.userRole}
                  onChange={(e) => setFilters((p) => ({ ...p, userRole: e.target.value, page: 0 }))}
                  className="field-select"
                >
                  <option value="">All Roles</option>
                  {['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT'].map((r) => <option key={r} value={r}>{r}</option>)}
                </select>
              </div>
            }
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
                  {audits.content.map((log) => (
                    <tr key={log.id}>
                      <td className="font-medium text-slate-900">{log.userEmail || 'SYSTEM'}</td>
                      <td><StatusBadge value={log.userRole} /></td>
                      <td className="font-mono text-xs text-slate-800">{log.action}</td>
                      <td>{log.entityType}</td>
                      <td className="text-slate-600">{log.details}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PaginationBar
              page={audits.page}
              totalPages={audits.totalPages}
              totalElements={audits.totalElements}
              onPageChange={(page) => setFilters((p) => ({ ...p, page }))}
            />
          </SectionCard>
        </>
      )}
    </div>
  )
}
