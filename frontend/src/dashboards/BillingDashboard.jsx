import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { BarChart, Bar, CartesianGrid, Cell, XAxis, YAxis, Tooltip, ResponsiveContainer } from 'recharts'
import { CheckCircle2, Clock, CreditCard, Download, FileSpreadsheet } from 'lucide-react'
import { billingApi } from '../services/hospitalApi'
import { SectionCard } from '../components/SectionCard'
import { StatCard } from '../components/StatCard'
import { StatusBadge } from '../components/StatusBadge'
import { LoadingState } from '../components/LoadingState'
import { useToast } from '../context/ToastContext'

export function BillingDashboard() {
  const { showToast } = useToast()
  const [loading, setLoading] = useState(true)
  const [bills, setBills] = useState([])
  const [payments, setPayments] = useState([])

  useEffect(() => {
    billingApi
      .list({ page: 0, size: 50 })
      .then(async (res) => {
        const list = res.content || []
        setBills(list)
        const settledOrPartial = list.filter((b) => Number(b.paidAmount || 0) > 0).slice(0, 6)
        if (settledOrPartial.length > 0) {
          const payLists = await Promise.all(
            settledOrPartial.map((b) => billingApi.paymentsForBill(b.id).catch(() => [])),
          )
          const merged = payLists
            .flat()
            .sort((a, b) => new Date(b.paidAt || 0) - new Date(a.paidAt || 0))
            .slice(0, 8)
          setPayments(merged)
        }
      })
      .finally(() => setLoading(false))
  }, [])

  const downloadPdf = async (bill) => {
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

  if (loading) return <LoadingState message="Loading revenue and invoice ledger..." />

  const totalBilled = bills.reduce((s, b) => s + Number(b.totalAmount || 0), 0)
  const totalRevenue = bills.reduce((s, b) => s + Number(b.paidAmount || 0), 0)
  const totalPending = bills.reduce((s, b) => s + Number(b.balanceDue || 0), 0)
  const paidCount = bills.filter((b) => b.paymentStatus === 'PAID').length
  const pendingBills = bills.filter((b) => b.paymentStatus === 'PENDING' || b.paymentStatus === 'PARTIAL')
  const collectionRate = totalBilled > 0 ? Math.round((totalRevenue / totalBilled) * 100) : 0

  const chartData = [
    { category: 'Collected', amount: totalRevenue },
    { category: 'Outstanding', amount: totalPending },
  ]

  return (
    <div className="space-y-6 animate-fade-up">
      <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-[#0F2442] via-[#0F5C6E] to-[#1D4ED8] bg-clinical-mesh text-white p-6 sm:p-7 shadow-lift">
        <div className="pointer-events-none absolute -right-12 -top-12 w-64 h-64 rounded-full bg-indigo-300/20 blur-3xl" />
        <div className="pointer-events-none absolute left-1/3 -bottom-16 w-56 h-56 rounded-full bg-cyan-400/15 blur-2xl" />
        <div className="relative z-10 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white/12 border border-white/15 text-[11px] font-semibold uppercase tracking-wider text-teal-200">
              Financial Ledger &amp; Collections
            </span>
            <h2 className="font-display text-2xl sm:text-3xl font-bold tracking-tight mt-2.5">
              Billing &amp; Revenue Operations
            </h2>
            <p className="text-xs sm:text-[13px] text-teal-100/85 mt-1 max-w-2xl">
              Monitor hospital collections, pending receivables, invoice settlements, and downloadable PDF statements.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 shrink-0">
            <Link to="/ai-intelligence" className="inline-flex items-center gap-1.5 h-10 px-4 rounded-full bg-white/12 hover:bg-white/20 border border-white/20 text-white text-xs font-semibold backdrop-blur-sm transition-all">
              AI Revenue Insights
            </Link>
            <Link to="/billing" className="inline-flex items-center gap-1.5 h-10 px-5 rounded-full bg-white text-[#0F5C6E] hover:bg-teal-50 text-xs font-bold shadow-md transition-all">
              <FileSpreadsheet className="w-3.5 h-3.5" /> Create Bill / Record Payment
            </Link>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard
          title="Collected Revenue"
          value={`₹${totalRevenue.toLocaleString()}`}
          subtitle={`${collectionRate}% of ₹${totalBilled.toLocaleString()} billed`}
          icon={CreditCard}
          accent="emerald"
          progress={collectionRate}
        />
        <StatCard
          title="Pending Balance"
          value={`₹${totalPending.toLocaleString()}`}
          subtitle={`${pendingBills.length} unpaid/partial invoices`}
          icon={Clock}
          accent={totalPending > 0 ? 'rose' : 'neutral'}
        />
        <StatCard title="Settled Invoices" value={paidCount} subtitle="Paid in full" icon={CheckCircle2} accent="sky" />
        <StatCard title="Total Invoices" value={bills.length} subtitle="Current ledger entries" icon={FileSpreadsheet} accent="indigo" />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <SectionCard
          title="Collection vs. Outstanding"
          subtitle={`Collection ratio: ${collectionRate}%`}
          className="lg:col-span-4"
        >
          <div className="h-56">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={chartData} barSize={44}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                <XAxis dataKey="category" tick={{ fontSize: 12, fill: '#475569' }} axisLine={{ stroke: '#E2E8F0' }} tickLine={false} />
                <YAxis tick={{ fontSize: 12, fill: '#475569' }} axisLine={false} tickLine={false} />
                <Tooltip contentStyle={{ borderRadius: 12, borderColor: '#E2E8F0', boxShadow: '0 8px 20px -4px rgba(15,23,42,0.1)', fontSize: 12 }} />
                <Bar dataKey="amount" radius={[8, 8, 0, 0]}>
                  {chartData.map((entry, index) => (
                    <Cell key={entry.category} fill={index === 0 ? '#0F5C6E' : '#F43F5E'} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </SectionCard>

        <SectionCard
          title="Pending & Partial Invoices"
          action={<Link to="/billing" className="text-xs font-medium text-[#0F5C6E] hover:underline">Settle Payments</Link>}
          noPadding
          className="lg:col-span-8"
        >
          {pendingBills.length === 0 ? (
            <div className="p-5 text-xs text-slate-500">All bills have been settled.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Bill #</th>
                    <th>Patient</th>
                    <th>Total</th>
                    <th>Balance Due</th>
                    <th>Status</th>
                    <th className="text-right">Invoice</th>
                  </tr>
                </thead>
                <tbody>
                  {pendingBills.slice(0, 7).map((bill) => (
                    <tr key={bill.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{bill.billNumber}</td>
                      <td className="font-medium text-slate-900">{bill.patientName}</td>
                      <td className="tabular-nums">₹{Number(bill.totalAmount).toLocaleString()}</td>
                      <td className="tabular-nums text-rose-700 font-semibold">₹{Number(bill.balanceDue).toLocaleString()}</td>
                      <td><StatusBadge value={bill.paymentStatus} /></td>
                      <td className="text-right">
                        <button
                          type="button"
                          onClick={() => downloadPdf(bill)}
                          className="inline-flex items-center gap-1 text-xs font-medium text-[#0F5C6E] hover:underline"
                        >
                          <Download className="w-3.5 h-3.5" /> PDF
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </SectionCard>
      </div>

      <SectionCard
        title="Recent Payment Transactions"
        action={<Link to="/billing" className="text-xs font-medium text-[#0F5C6E] hover:underline">Full Ledger</Link>}
        noPadding
      >
        {payments.length === 0 ? (
          <div className="p-5 text-xs text-slate-500">No completed payment transactions recorded yet.</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Reference</th>
                  <th>Method</th>
                  <th>Amount</th>
                  <th>Paid At</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {payments.map((p) => (
                  <tr key={p.id}>
                    <td className="font-mono text-xs font-semibold text-slate-800">{p.paymentReference}</td>
                    <td>{p.paymentMethod}</td>
                    <td className="font-semibold text-emerald-700 tabular-nums">₹{Number(p.amount).toLocaleString()}</td>
                    <td className="tabular-nums text-slate-600">
                      {p.paidAt ? String(p.paidAt).slice(0, 16).replace('T', ' ') : '—'}
                    </td>
                    <td><StatusBadge value={p.status || 'PAID'} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </SectionCard>
    </div>
  )
}
