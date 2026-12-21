import { useCallback, useEffect, useState } from 'react'
import { FileText, Plus, Upload } from 'lucide-react'
import { diagnosticsApi, doctorsApi, patientsApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

export function DiagnosticsPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canOrder = user?.role === 'ADMIN' || user?.role === 'DOCTOR'
  const canLabOperate = user?.role === 'ADMIN' || user?.role === 'STAFF'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [statusFilter, setStatusFilter] = useState('')
  const [page, setPage] = useState(0)

  const [orderOpen, setOrderOpen] = useState(false)
  const [patients, setPatients] = useState([])
  const [doctors, setDoctors] = useState([])
  const [orderForm, setOrderForm] = useState({ patientId: '', orderedByDoctorId: '', testName: '', testCategory: 'Pathology', priority: 'ROUTINE', cost: 500, notes: '' })

  const [uploadTest, setUploadTest] = useState(null)
  const [reportForm, setReportForm] = useState({ reportTitle: '', resultSummary: '', findings: '', referenceRange: '', isAbnormal: false })
  const [viewReport, setViewReport] = useState(null)

  const loadTests = useCallback(async () => {
    setLoading(true)
    try {
      const res = await diagnosticsApi.listTests({ status: statusFilter || undefined, page, size: 10 })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [statusFilter, page, showToast])

  useEffect(() => {
    loadTests()
  }, [loadTests])

  const openOrderModal = async () => {
    setOrderOpen(true)
    try {
      const pRes = await patientsApi.list({ page: 0, size: 50 })
      setPatients(pRes.content || [])
      if (user?.role === 'ADMIN') {
        const dRes = await doctorsApi.list({ page: 0, size: 50 })
        setDoctors(dRes.content || [])
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleOrder = async (e) => {
    e.preventDefault()
    try {
      await diagnosticsApi.orderTest({
        patientId: Number(orderForm.patientId),
        orderedByDoctorId: orderForm.orderedByDoctorId ? Number(orderForm.orderedByDoctorId) : null,
        testName: orderForm.testName,
        testCategory: orderForm.testCategory,
        priority: orderForm.priority,
        cost: Number(orderForm.cost),
        notes: orderForm.notes,
      })
      showToast('Diagnostic test ordered')
      setOrderOpen(false)
      loadTests()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleUploadReport = async (e) => {
    e.preventDefault()
    try {
      await diagnosticsApi.uploadReport(uploadTest.id, reportForm)
      showToast('Lab report uploaded and test marked completed')
      setUploadTest(null)
      setReportForm({ reportTitle: '', resultSummary: '', findings: '', referenceRange: '', isAbnormal: false })
      loadTests()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleViewReport = async (testId) => {
    try {
      const rep = await diagnosticsApi.getReport(testId)
      setViewReport(rep)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Diagnostics & Laboratory"
        description="Manage diagnostic test orders, laboratory processing, and clinical report access"
        actions={
          canOrder && (
            <button type="button" onClick={openOrderModal} className="btn-primary">
              <Plus className="w-4 h-4" /> Order Lab Test
            </button>
          )
        }
      />

      <SectionCard noPadding>
        <div className="p-4 border-b border-slate-200/80">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value)
              setPage(0)
            }}
            className="field-select"
          >
            <option value="">All Statuses</option>
            {['ORDERED', 'SAMPLE_COLLECTED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'].map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No diagnostic tests found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Code</th>
                    <th>Test</th>
                    <th>Patient</th>
                    {user?.role !== 'DOCTOR' && <th>Ordered By</th>}
                    <th>Priority</th>
                    <th>Status</th>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((t) => (
                    <tr key={t.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{t.testCode}</td>
                      <td>
                        <p className="font-medium text-slate-900">{t.testName}</p>
                        <p className="text-[11px] text-slate-500 tabular-nums">{t.testCategory} • ₹{t.cost}</p>
                      </td>
                      <td>{t.patientName}</td>
                      {user?.role !== 'DOCTOR' && <td>{t.orderedByDoctorName}</td>}
                      <td><StatusBadge value={t.priority} /></td>
                      <td><StatusBadge value={t.status} /></td>
                      <td className="text-right space-x-3">
                        {t.status === 'COMPLETED' && user?.role !== 'BILLING' && (
                          <button type="button" onClick={() => handleViewReport(t.id)} className="inline-flex items-center gap-1 text-xs font-medium text-emerald-700 hover:underline">
                            <FileText className="w-3.5 h-3.5" /> Report
                          </button>
                        )}
                        {canLabOperate && t.status !== 'COMPLETED' && t.status !== 'CANCELLED' && (
                          <button
                            type="button"
                            onClick={() => {
                              setUploadTest(t)
                              setReportForm((p) => ({ ...p, reportTitle: `${t.testName} Report` }))
                            }}
                            className="inline-flex items-center gap-1 text-xs font-medium text-[#0F5C6E] hover:underline"
                          >
                            <Upload className="w-3.5 h-3.5" /> Upload Report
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

      <Modal open={orderOpen} title="Order Diagnostic Test" onClose={() => setOrderOpen(false)}>
        <form onSubmit={handleOrder} className="space-y-3.5">
          <div>
            <label className="field-label">Patient *</label>
            <select required value={orderForm.patientId} onChange={(e) => setOrderForm((p) => ({ ...p, patientId: e.target.value }))} className="field-select w-full">
              <option value="">Select patient...</option>
              {patients.map((pt) => <option key={pt.id} value={pt.id}>{pt.fullName} ({pt.patientCode})</option>)}
            </select>
          </div>
          {user?.role === 'ADMIN' && (
            <div>
              <label className="field-label">Ordering Doctor *</label>
              <select required value={orderForm.orderedByDoctorId} onChange={(e) => setOrderForm((p) => ({ ...p, orderedByDoctorId: e.target.value }))} className="field-select w-full">
                <option value="">Select doctor...</option>
                {doctors.map((d) => <option key={d.id} value={d.id}>{d.fullName}</option>)}
              </select>
            </div>
          )}
          <div>
            <label className="field-label">Test Name *</label>
            <input required value={orderForm.testName} onChange={(e) => setOrderForm((p) => ({ ...p, testName: e.target.value }))} className="field-input" />
          </div>
          <div className="grid grid-cols-3 gap-2.5">
            <div>
              <label className="field-label">Category *</label>
              <input required value={orderForm.testCategory} onChange={(e) => setOrderForm((p) => ({ ...p, testCategory: e.target.value }))} className="field-input" />
            </div>
            <div>
              <label className="field-label">Priority</label>
              <select value={orderForm.priority} onChange={(e) => setOrderForm((p) => ({ ...p, priority: e.target.value }))} className="field-select w-full">
                <option value="ROUTINE">ROUTINE</option>
                <option value="URGENT">URGENT</option>
                <option value="STAT">STAT</option>
              </select>
            </div>
            <div>
              <label className="field-label">Cost (₹)</label>
              <input type="number" min={0} value={orderForm.cost} onChange={(e) => setOrderForm((p) => ({ ...p, cost: e.target.value }))} className="field-input" />
            </div>
          </div>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setOrderOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Submit Order</button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(uploadTest)} title={uploadTest ? `Upload Lab Report — ${uploadTest.testCode}` : ''} onClose={() => setUploadTest(null)}>
        <form onSubmit={handleUploadReport} className="space-y-3.5">
          <div>
            <label className="field-label">Report Title *</label>
            <input required value={reportForm.reportTitle} onChange={(e) => setReportForm((p) => ({ ...p, reportTitle: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Result Summary *</label>
            <textarea required rows={3} value={reportForm.resultSummary} onChange={(e) => setReportForm((p) => ({ ...p, resultSummary: e.target.value }))} className="field-textarea" />
          </div>
          <div>
            <label className="field-label">Detailed Findings</label>
            <textarea rows={2} value={reportForm.findings} onChange={(e) => setReportForm((p) => ({ ...p, findings: e.target.value }))} className="field-textarea" />
          </div>
          <div>
            <label className="field-label">Reference Range</label>
            <input value={reportForm.referenceRange} onChange={(e) => setReportForm((p) => ({ ...p, referenceRange: e.target.value }))} className="field-input" />
          </div>
          <label className="inline-flex items-center gap-2 text-xs text-slate-700">
            <input type="checkbox" checked={reportForm.isAbnormal} onChange={(e) => setReportForm((p) => ({ ...p, isAbnormal: e.target.checked }))} />
            <span>Flag result as abnormal</span>
          </label>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setUploadTest(null)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Save Report</button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(viewReport)} title={viewReport ? `${viewReport.reportTitle} (${viewReport.testCode})` : ''} onClose={() => setViewReport(null)}>
        {viewReport && (
          <div className="space-y-3 text-[13px] text-slate-700">
            <div className="flex justify-between items-center">
              <span><strong>Patient:</strong> {viewReport.patientName}</span>
              <StatusBadge value={viewReport.isAbnormal ? 'CRITICAL' : 'COMPLETED'} />
            </div>
            <div className="p-3.5 rounded-md bg-slate-50 border border-slate-200 text-xs">
              <p className="font-semibold text-slate-900 mb-1">Result Summary</p>
              <p className="leading-relaxed">{viewReport.resultSummary}</p>
            </div>
            {viewReport.findings && <p className="text-xs"><strong>Findings:</strong> {viewReport.findings}</p>}
            {viewReport.referenceRange && <p className="text-xs"><strong>Reference Range:</strong> {viewReport.referenceRange}</p>}
          </div>
        )}
      </Modal>
    </div>
  )
}
