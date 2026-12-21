import { useCallback, useEffect, useState } from 'react'
import { CreditCard, Download, Plus } from 'lucide-react'
import { billingApi, patientsApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatusBadge } from '../../components/StatusBadge'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

export function BillingPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canManage = user?.role === 'ADMIN' || user?.role === 'BILLING'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [statusFilter, setStatusFilter] = useState('')
  const [page, setPage] = useState(0)

  const [createOpen, setCreateOpen] = useState(false)
  const [patients, setPatients] = useState([])
  const [billForm, setBillForm] = useState({
    patientId: '',
    taxAmount: 0,
    discountAmount: 0,
    notes: '',
    itemType: 'CONSULTATION',
    description: 'Doctor Consultation Fee',
    quantity: 1,
    unitPrice: 800,
  })

  const [payBill, setPayBill] = useState(null)
  const [payForm, setPayForm] = useState({ amount: '', paymentMethod: 'UPI', transactionNotes: '' })

  const loadBills = useCallback(async () => {
    setLoading(true)
    try {
      const res = await billingApi.list({ status: statusFilter || undefined, page, size: 10 })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [statusFilter, page, showToast])

  useEffect(() => {
    loadBills()
  }, [loadBills])

  const openCreateBill = async () => {
    setCreateOpen(true)
    try {
      const res = await patientsApi.list({ page: 0, size: 50 })
      setPatients(res.content || [])
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleCreateBill = async (e) => {
    e.preventDefault()
    try {
      await billingApi.create({
        patientId: Number(billForm.patientId),
        taxAmount: Number(billForm.taxAmount || 0),
        discountAmount: Number(billForm.discountAmount || 0),
        notes: billForm.notes,
        items: [{
          itemType: billForm.itemType,
          description: billForm.description,
          quantity: Number(billForm.quantity),
          unitPrice: Number(billForm.unitPrice),
        }],
      })
      showToast('Bill generated successfully')
      setCreateOpen(false)
      loadBills()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleRecordPayment = async (e) => {
    e.preventDefault()
    try {
      await billingApi.recordPayment({
        billId: payBill.id,
        amount: Number(payForm.amount),
        paymentMethod: payForm.paymentMethod,
        transactionNotes: payForm.transactionNotes,
      })
      showToast('Payment recorded successfully')
      setPayBill(null)
      loadBills()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleDownloadPdf = async (bill) => {
    try {
      const blob = await billingApi.downloadInvoicePdf(bill.id)
      const url = URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `invoice-${bill.billNumber}.pdf`
      a.click()
      URL.revokeObjectURL(url)
    } catch {
      showToast('Failed to download PDF invoice', 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Billing, Payments & PDF Invoices"
        description="Generate itemized bills, collect payments, and download official PDF invoices"
        actions={
          canManage && (
            <button type="button" onClick={openCreateBill} className="btn-primary">
              <Plus className="w-4 h-4" /> Generate Bill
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
            <option value="">All Payment Statuses</option>
            {['PENDING', 'PARTIAL', 'PAID', 'FAILED', 'CANCELLED'].map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No bills found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Bill #</th>
                    <th>Patient</th>
                    <th>Date</th>
                    <th>Total</th>
                    <th>Paid / Due</th>
                    <th>Status</th>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((bill) => (
                    <tr key={bill.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{bill.billNumber}</td>
                      <td className="font-medium text-slate-900">{bill.patientName}</td>
                      <td className="tabular-nums text-slate-600">{bill.billDate}</td>
                      <td className="font-semibold tabular-nums">₹{Number(bill.totalAmount).toLocaleString()}</td>
                      <td className="tabular-nums">
                        <span className="text-emerald-700">₹{Number(bill.paidAmount).toLocaleString()}</span> /{' '}
                        <span className="text-rose-700 font-semibold">₹{Number(bill.balanceDue).toLocaleString()}</span>
                      </td>
                      <td><StatusBadge value={bill.paymentStatus} /></td>
                      <td className="text-right space-x-3">
                        {canManage && Number(bill.balanceDue) > 0 && bill.paymentStatus !== 'CANCELLED' && (
                          <button
                            type="button"
                            onClick={() => {
                              setPayBill(bill)
                              setPayForm({ amount: String(bill.balanceDue), paymentMethod: 'UPI', transactionNotes: '' })
                            }}
                            className="inline-flex items-center gap-1 text-xs font-medium text-emerald-700 hover:underline"
                          >
                            <CreditCard className="w-3.5 h-3.5" /> Pay
                          </button>
                        )}
                        <button type="button" onClick={() => handleDownloadPdf(bill)} className="inline-flex items-center gap-1 text-xs font-medium text-[#0F5C6E] hover:underline">
                          <Download className="w-3.5 h-3.5" /> PDF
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

      <Modal open={createOpen} title="Generate Patient Bill" onClose={() => setCreateOpen(false)}>
        <form onSubmit={handleCreateBill} className="space-y-3.5">
          <div>
            <label className="field-label">Patient *</label>
            <select required value={billForm.patientId} onChange={(e) => setBillForm((p) => ({ ...p, patientId: e.target.value }))} className="field-select w-full">
              <option value="">Select patient...</option>
              {patients.map((pt) => <option key={pt.id} value={pt.id}>{pt.fullName} ({pt.patientCode})</option>)}
            </select>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="field-label">Charge Type *</label>
              <select value={billForm.itemType} onChange={(e) => setBillForm((p) => ({ ...p, itemType: e.target.value }))} className="field-select w-full">
                {['CONSULTATION', 'TREATMENT', 'DIAGNOSTIC', 'BED_CHARGE', 'MEDICATION', 'OTHER'].map((t) => <option key={t} value={t}>{t}</option>)}
              </select>
            </div>
            <div>
              <label className="field-label">Unit Price (₹) *</label>
              <input type="number" min={0} required value={billForm.unitPrice} onChange={(e) => setBillForm((p) => ({ ...p, unitPrice: e.target.value }))} className="field-input" />
            </div>
          </div>
          <div className="grid grid-cols-3 gap-3">
            <div className="col-span-2">
              <label className="field-label">Line Item Description *</label>
              <input required value={billForm.description} onChange={(e) => setBillForm((p) => ({ ...p, description: e.target.value }))} className="field-input" />
            </div>
            <div>
              <label className="field-label">Qty *</label>
              <input type="number" min={1} required value={billForm.quantity} onChange={(e) => setBillForm((p) => ({ ...p, quantity: e.target.value }))} className="field-input" />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="field-label">Tax (₹)</label>
              <input type="number" min={0} value={billForm.taxAmount} onChange={(e) => setBillForm((p) => ({ ...p, taxAmount: e.target.value }))} className="field-input" />
            </div>
            <div>
              <label className="field-label">Discount (₹)</label>
              <input type="number" min={0} value={billForm.discountAmount} onChange={(e) => setBillForm((p) => ({ ...p, discountAmount: e.target.value }))} className="field-input" />
            </div>
          </div>
          <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Generate Bill</button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(payBill)} title={payBill ? `Record Payment — ${payBill.billNumber}` : ''} onClose={() => setPayBill(null)} maxWidth="max-w-md">
        {payBill && (
          <form onSubmit={handleRecordPayment} className="space-y-3.5">
            <p className="text-[13px] text-slate-600">
              Balance Due: <strong className="text-slate-900 tabular-nums">₹{Number(payBill.balanceDue).toLocaleString()}</strong>
            </p>
            <div>
              <label className="field-label">Amount (₹) *</label>
              <input type="number" step="0.01" min="0.01" required value={payForm.amount} onChange={(e) => setPayForm((p) => ({ ...p, amount: e.target.value }))} className="field-input" />
            </div>
            <div>
              <label className="field-label">Payment Method *</label>
              <select value={payForm.paymentMethod} onChange={(e) => setPayForm((p) => ({ ...p, paymentMethod: e.target.value }))} className="field-select w-full">
                {['UPI', 'CARD', 'CASH', 'BANK_TRANSFER', 'INSURANCE'].map((m) => <option key={m} value={m}>{m}</option>)}
              </select>
            </div>
            <div>
              <label className="field-label">Notes</label>
              <input value={payForm.transactionNotes} onChange={(e) => setPayForm((p) => ({ ...p, transactionNotes: e.target.value }))} className="field-input" />
            </div>
            <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
              <button type="button" onClick={() => setPayBill(null)} className="btn-secondary">Cancel</button>
              <button type="submit" className="btn-primary">Submit Payment</button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  )
}
