import { useCallback, useEffect, useState } from 'react'
import { Check, RefreshCw, Send } from 'lucide-react'
import { notificationsApi, resourcesApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

export function NotificationsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canSend = user?.role !== 'PATIENT'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [runningAlerts, setRunningAlerts] = useState(false)
  const [sendOpen, setSendOpen] = useState(false)
  const [form, setForm] = useState({ recipientRole: 'STAFF', title: '', message: '', alertType: 'SYSTEM', channel: 'IN_APP' })

  const loadNotifications = useCallback(async () => {
    setLoading(true)
    try {
      const res = await notificationsApi.list({ unreadOnly, page, size: 15 })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [unreadOnly, page, showToast])

  useEffect(() => {
    loadNotifications()
  }, [loadNotifications])

  const handleMarkRead = async (id) => {
    try {
      await notificationsApi.markRead(id)
      loadNotifications()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleSend = async (e) => {
    e.preventDefault()
    try {
      await notificationsApi.send(form)
      showToast('Notification dispatched')
      setSendOpen(false)
      setForm({ recipientRole: 'STAFF', title: '', message: '', alertType: 'SYSTEM', channel: 'IN_APP' })
      loadNotifications()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleRunAlerts = async () => {
    setRunningAlerts(true)
    try {
      const res = await resourcesApi.runAlerts()
      const total =
        (res.appointmentRemindersCreated || 0) +
        (res.bedShortageAlertsCreated || 0) +
        (res.lowStockAlertsCreated || 0) +
        (res.equipmentMaintenanceAlertsCreated || 0) +
        (res.doctorWorkloadAlertsCreated || 0) +
        (res.operationalSummariesCreated || 0)
      showToast(total > 0 ? `Generated ${total} new alert(s)` : 'All scheduled alerts already up to date (0 duplicates)')
      loadNotifications()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setRunningAlerts(false)
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Notifications & Hospital Alerts"
        description="Appointment reminders, clinical alerts, shortages, and payment updates"
        actions={
          <div className="flex flex-wrap gap-2">
            {user?.role === 'ADMIN' && (
              <button type="button" disabled={runningAlerts} onClick={handleRunAlerts} className="btn-secondary">
                <RefreshCw className={`w-4 h-4 ${runningAlerts ? 'animate-spin' : ''}`} />
                {runningAlerts ? 'Checking...' : 'Run Alert Sweep'}
              </button>
            )}
            {canSend && (
              <button type="button" onClick={() => setSendOpen(true)} className="btn-primary">
                <Send className="w-4 h-4" /> Send Role Alert
              </button>
            )}
          </div>
        }
      />

      <SectionCard noPadding>
        <div className="p-4 border-b border-slate-200/80">
          <label className="inline-flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={unreadOnly}
              onChange={(e) => {
                setUnreadOnly(e.target.checked)
                setPage(0)
              }}
              className="rounded border-slate-300 text-[#0F5C6E]"
            />
            Show Unread Only
          </label>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No notifications found." />
          </div>
        ) : (
          <>
            <div className="divide-y divide-slate-100">
              {data.content.map((n) => (
                <div
                  key={n.id}
                  className={`p-4 flex items-start justify-between gap-4 text-xs transition-colors ${
                    n.isRead ? 'bg-white' : 'bg-[#F0F7F9]/50'
                  }`}
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-semibold text-slate-900 text-[13px]">{n.title}</span>
                      <StatusBadge value={n.alertType} />
                      <StatusBadge value={n.deliveryStatus} />
                    </div>
                    <p className="text-slate-600 mt-1 leading-relaxed">{n.message}</p>
                  </div>
                  {!n.isRead && (
                    <button
                      type="button"
                      onClick={() => handleMarkRead(n.id)}
                      className="btn-secondary h-8 text-xs shrink-0"
                    >
                      <Check className="w-3.5 h-3.5" /> Mark Read
                    </button>
                  )}
                </div>
              ))}
            </div>
            <PaginationBar page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />
          </>
        )}
      </SectionCard>

      <Modal open={sendOpen} title="Broadcast Role Alert" onClose={() => setSendOpen(false)} maxWidth="max-w-md">
        <form onSubmit={handleSend} className="space-y-3.5">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="field-label">Target Role</label>
              <select value={form.recipientRole} onChange={(e) => setForm((p) => ({ ...p, recipientRole: e.target.value }))} className="field-select w-full">
                {['ADMIN', 'DOCTOR', 'STAFF', 'BILLING', 'PATIENT'].map((r) => <option key={r} value={r}>{r}</option>)}
              </select>
            </div>
            <div>
              <label className="field-label">Alert Type</label>
              <select value={form.alertType} onChange={(e) => setForm((p) => ({ ...p, alertType: e.target.value }))} className="field-select w-full">
                {['SYSTEM', 'CRITICAL_PATIENT', 'BED_SHORTAGE', 'LOW_INVENTORY', 'EQUIPMENT_MAINTENANCE', 'DOCTOR_WORKLOAD'].map((t) => (
                  <option key={t} value={t}>{t}</option>
                ))}
              </select>
            </div>
          </div>
          <div>
            <label className="field-label">Title *</label>
            <input required value={form.title} onChange={(e) => setForm((p) => ({ ...p, title: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Message *</label>
            <textarea required rows={3} value={form.message} onChange={(e) => setForm((p) => ({ ...p, message: e.target.value }))} className="field-textarea" />
          </div>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setSendOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Send Alert</button>
          </div>
        </form>
      </Modal>
    </div>
  )
}
