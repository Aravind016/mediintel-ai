import { useCallback, useEffect, useState } from 'react'
import {
  AlertCircle,
  BarChart3,
  Database,
  FileSpreadsheet,
  FileText,
  MessageSquare,
  RefreshCw,
  TrendingUp,
} from 'lucide-react'
import {
  BarChart,
  Bar,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import {
  appointmentsApi,
  bedsApi,
  billingApi,
  diagnosticsApi,
  inventoryApi,
} from '../../services/hospitalApi'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { StatCard } from '../../components/StatCard'
import { StatusBadge } from '../../components/StatusBadge'
import { AI_BASE_URL, ChatAssistantPanel } from '../../components/ChatAssistantPanel'

const REPORT_OPTIONS_BY_ROLE = {
  ADMIN: [
    { value: 'OPERATIONAL_SUMMARY', label: 'Operational Summary' },
    { value: 'BED_UTILIZATION', label: 'Bed Utilization' },
    { value: 'APPOINTMENTS', label: 'Appointment Statistics' },
    { value: 'DOCTOR_WORKLOAD', label: 'Doctor Workload' },
    { value: 'INVENTORY', label: 'Inventory Status' },
    { value: 'FINANCIAL', label: 'Financial Summary' },
    { value: 'PATIENT_STATS', label: 'Patient Statistics' },
  ],
  STAFF: [
    { value: 'OPERATIONAL_SUMMARY', label: 'Operational Summary' },
    { value: 'BED_UTILIZATION', label: 'Bed Utilization' },
    { value: 'APPOINTMENTS', label: 'Appointment Statistics' },
    { value: 'INVENTORY', label: 'Inventory Status' },
  ],
  DOCTOR: [
    { value: 'APPOINTMENTS', label: 'My Appointments' },
    { value: 'DOCTOR_WORKLOAD', label: 'My Workload' },
  ],
  BILLING: [{ value: 'FINANCIAL', label: 'Financial Summary' }],
}

export function AiHubPlaceholderPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const role = user?.role || 'STAFF'
  const isPatient = role === 'PATIENT'
  const reportOptions = REPORT_OPTIONS_BY_ROLE[role] || REPORT_OPTIONS_BY_ROLE.STAFF

  const [activeTab, setActiveTab] = useState('assistant')
  const [aiStatus, setAiStatus] = useState('checking')
  const [liveMetrics, setLiveMetrics] = useState({
    wards: [],
    appointments: [],
    bills: [],
    lowStock: [],
    tests: [],
  })
  const [metricsLoading, setMetricsLoading] = useState(true)

  const [aiAnalytics, setAiAnalytics] = useState(null)
  const [predictionsData, setPredictionsData] = useState(null)

  const [reportType, setReportType] = useState(reportOptions[0].value)
  const [reportPeriod, setReportPeriod] = useState('MONTHLY')
  const [exporting, setExporting] = useState('')

  useEffect(() => {
    setReportType((REPORT_OPTIONS_BY_ROLE[role] || REPORT_OPTIONS_BY_ROLE.STAFF)[0].value)
  }, [role])

  const loadAiTelemetry = useCallback(async () => {
    setAiStatus('checking')
    try {
      const healthRes = await fetch(`${AI_BASE_URL}/health`, { method: 'GET' })
      if (!healthRes.ok) {
        setAiStatus('offline')
        return
      }
      setAiStatus('online')
      if (isPatient) return
      const token = localStorage.getItem('mediintel_token')
      const headers = token ? { Authorization: `Bearer ${token}` } : {}
      const [anRes, predRes] = await Promise.all([
        fetch(`${AI_BASE_URL}/api/ai/analytics/overview`, { headers }),
        fetch(`${AI_BASE_URL}/api/ai/predictions?horizon_days=7`, { headers }),
      ])
      if (anRes.ok) setAiAnalytics(await anRes.json())
      if (predRes.ok) setPredictionsData(await predRes.json())
    } catch {
      setAiStatus('offline')
    }
  }, [isPatient])

  useEffect(() => {
    loadAiTelemetry()
  }, [loadAiTelemetry])

  useEffect(() => {
    if (isPatient) {
      setMetricsLoading(false)
      return
    }
    const loaders = []
    if (role === 'ADMIN' || role === 'STAFF') {
      loaders.push(bedsApi.wards().then((w) => ['wards', w || []]).catch(() => ['wards', []]))
      loaders.push(inventoryApi.lowStock().then((l) => ['lowStock', l || []]).catch(() => ['lowStock', []]))
    }
    if (role === 'ADMIN' || role === 'DOCTOR' || role === 'STAFF') {
      loaders.push(
        appointmentsApi.list({ page: 0, size: 50 }).then((r) => ['appointments', r.content || []]).catch(() => ['appointments', []]),
      )
      loaders.push(
        diagnosticsApi.listTests({ page: 0, size: 50 }).then((r) => ['tests', r.content || []]).catch(() => ['tests', []]),
      )
    }
    if (role === 'ADMIN' || role === 'BILLING') {
      loaders.push(
        billingApi.list({ page: 0, size: 50 }).then((r) => ['bills', r.content || []]).catch(() => ['bills', []]),
      )
    }

    Promise.all(loaders)
      .then((entries) => {
        const next = { wards: [], appointments: [], bills: [], lowStock: [], tests: [] }
        for (const [k, v] of entries) next[k] = v
        setLiveMetrics(next)
      })
      .finally(() => setMetricsLoading(false))
  }, [role, isPatient])

  const handleExport = async (format) => {
    setExporting(format)
    try {
      const token = localStorage.getItem('mediintel_token')
      const res = await fetch(
        `${AI_BASE_URL}/api/ai/reports/export?report_type=${encodeURIComponent(reportType)}&period=${encodeURIComponent(reportPeriod)}&format=${encodeURIComponent(format)}`,
        {
          method: 'GET',
          headers: token ? { Authorization: `Bearer ${token}` } : {},
        },
      )
      if (!res.ok) {
        const err = await res.json().catch(() => ({}))
        throw new Error(err.detail || `Export failed (HTTP ${res.status})`)
      }
      const blob = await res.blob()
      const url = URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `mediintel-${reportType.toLowerCase()}-${reportPeriod.toLowerCase()}.${format === 'excel' ? 'xlsx' : 'pdf'}`
      a.click()
      URL.revokeObjectURL(url)
      showToast(`${format.toUpperCase()} report downloaded`)
    } catch (err) {
      showToast(err.message || `AI Report Service (${AI_BASE_URL}) unavailable`, 'error')
    } finally {
      setExporting('')
    }
  }

  // Dedicated conversational Chatbot UI for signed-in PATIENTS
  if (isPatient) {
    return (
      <div className="max-w-3xl mx-auto">
        <ChatAssistantPanel aiStatus={aiStatus} onStatusChange={setAiStatus} />
      </div>
    )
  }

  const totalBeds = liveMetrics.wards.reduce((s, w) => s + Number(w.totalBeds || 0), 0)
  const availBeds = liveMetrics.wards.reduce((s, w) => s + Number(w.availableBeds || 0), 0)
  const collected = liveMetrics.bills.reduce((s, b) => s + Number(b.paidAmount || 0), 0)
  const pendingDue = liveMetrics.bills.reduce((s, b) => s + Number(b.balanceDue || 0), 0)
  const pendingTests = liveMetrics.tests.filter((t) => t.status !== 'COMPLETED' && t.status !== 'CANCELLED').length

  const apptChartData = ['SCHEDULED', 'CONFIRMED', 'COMPLETED', 'CANCELLED'].map((status) => ({
    status,
    count: liveMetrics.appointments.filter((a) => a.status === status).length,
  }))

  const billingChartData = [
    { category: 'Collected', amount: collected },
    { category: 'Outstanding', amount: pendingDue },
  ]

  const forecastEntries = Object.entries(predictionsData?.predictions || {})

  return (
    <div className="space-y-6">
      <PageHeader
        title="Hospital Intelligence & Analytics"
        description="Ask operational questions with inline charts, review workload and ML forecasts, and export PDF/Excel briefings"
        meta={
          <StatusBadge
            value={aiStatus === 'online' ? 'ACTIVE' : aiStatus === 'checking' ? 'IN_PROGRESS' : 'PENDING'}
          />
        }
        actions={
          <button type="button" onClick={loadAiTelemetry} className="btn-secondary">
            <RefreshCw className="w-3.5 h-3.5" />
            {aiStatus === 'online' ? 'Refresh Intelligence' : 'Connect AI Service'}
          </button>
        }
      />

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {(role === 'ADMIN' || role === 'STAFF') && (
          <StatCard
            title="Live Bed Availability"
            value={metricsLoading ? '—' : `${availBeds} / ${totalBeds}`}
            subtitle="Across configured wards"
            icon={Database}
            accent="sky"
          />
        )}
        {(role === 'ADMIN' || role === 'DOCTOR' || role === 'STAFF') && (
          <StatCard
            title="Tracked Appointments"
            value={metricsLoading ? '—' : liveMetrics.appointments.length}
            subtitle={`${pendingTests} pending diagnostic orders`}
            icon={BarChart3}
            accent="neutral"
          />
        )}
        {(role === 'ADMIN' || role === 'STAFF') && (
          <StatCard
            title="Low-Stock Supplies"
            value={metricsLoading ? '—' : liveMetrics.lowStock.length}
            subtitle="Items below min level"
            icon={AlertCircle}
            accent={liveMetrics.lowStock.length > 0 ? 'rose' : 'emerald'}
          />
        )}
        {(role === 'ADMIN' || role === 'BILLING') && (
          <StatCard
            title="Collected / Pending"
            value={metricsLoading ? '—' : `₹${collected.toLocaleString()}`}
            subtitle={`₹${pendingDue.toLocaleString()} balance outstanding`}
            icon={TrendingUp}
            accent="emerald"
          />
        )}
      </div>

      <div className="bg-white p-1.5 rounded-full border border-slate-200 inline-flex flex-wrap gap-1 shadow-xs">
        {[
          { id: 'assistant', label: 'AI Chatbot', icon: MessageSquare },
          { id: 'analytics', label: 'Analytics & ML Forecasts', icon: BarChart3 },
          { id: 'reports', label: 'Automated Reports (PDF / Excel)', icon: FileSpreadsheet },
        ].map((tab) => {
          const Icon = tab.icon
          const active = activeTab === tab.id
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveTab(tab.id)}
              className={`inline-flex items-center gap-2 px-4 py-2 rounded-full text-[13px] font-medium transition-colors ${
                active
                  ? 'bg-[#0F5C6E] text-white shadow-xs'
                  : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100'
              }`}
            >
              <Icon className="w-4 h-4" />
              {tab.label}
            </button>
          )
        })}
      </div>

      {activeTab === 'assistant' && (
        <ChatAssistantPanel aiStatus={aiStatus} onStatusChange={setAiStatus} />
      )}

      {activeTab === 'analytics' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <SectionCard
              title="Live Operational Snapshot"
              subtitle="Directly sourced from Spring Boot hospital records"
            >
              {role === 'ADMIN' || role === 'STAFF' ? (
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={liveMetrics.wards} barSize={28}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                      <XAxis dataKey="wardName" tick={{ fontSize: 11, fill: '#475569' }} />
                      <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#475569' }} />
                      <Tooltip contentStyle={{ borderRadius: 8, borderColor: '#E2E8F0', fontSize: 12 }} />
                      <Legend wrapperStyle={{ fontSize: 11 }} />
                      <Bar dataKey="availableBeds" name="Available" fill="#0F5C6E" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="occupiedBeds" name="Occupied" fill="#DC2626" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              ) : role === 'BILLING' ? (
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={billingChartData} barSize={40}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                      <XAxis dataKey="category" tick={{ fontSize: 11, fill: '#475569' }} />
                      <YAxis tick={{ fontSize: 11, fill: '#475569' }} />
                      <Tooltip contentStyle={{ borderRadius: 8, borderColor: '#E2E8F0', fontSize: 12 }} />
                      <Bar dataKey="amount" name="Amount (₹)" fill="#0F5C6E" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              ) : (
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={apptChartData} barSize={30}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                      <XAxis dataKey="status" tick={{ fontSize: 11, fill: '#475569' }} />
                      <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#475569' }} />
                      <Tooltip contentStyle={{ borderRadius: 8, borderColor: '#E2E8F0', fontSize: 12 }} />
                      <Bar dataKey="count" name="Appointments" fill="#0F5C6E" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </SectionCard>

            {aiAnalytics?.workload_insights && (
              <SectionCard
                title="Doctor Workload Analysis"
                subtitle="Operational scheduling distribution (not a clinical quality metric)"
              >
                <ul className="space-y-2.5 text-xs text-slate-700">
                  {aiAnalytics.workload_insights.map((line, i) => (
                    <li key={i} className="p-3.5 rounded-xl bg-slate-50 border border-slate-200 leading-relaxed">{line}</li>
                  ))}
                </ul>
              </SectionCard>
            )}

            {aiAnalytics?.financial_analytics && (
              <SectionCard
                title="AI Financial Insights"
                subtitle="Read-only billing & collections analysis"
              >
                <ul className="space-y-2.5 text-xs text-slate-700">
                  {aiAnalytics.financial_analytics.insights.map((line, i) => (
                    <li key={i} className="p-3.5 rounded-xl bg-slate-50 border border-slate-200 leading-relaxed">{line}</li>
                  ))}
                </ul>
              </SectionCard>
            )}
          </div>

          {predictionsData && forecastEntries.length > 0 && (
            <SectionCard
              title="Predictive Resource Forecasts (Scikit-learn)"
              subtitle={`${predictionsData.prediction_period} • ${predictionsData.disclaimer}`}
            >
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {forecastEntries.map(([key, item]) => (
                  <div key={key} className="p-4 rounded-xl border border-slate-200 bg-slate-50/70 space-y-2.5 text-xs">
                    <div className="flex items-center justify-between gap-2">
                      <h4 className="font-semibold text-slate-900 capitalize">{key.replaceAll('_', ' ')}</h4>
                      <span className="font-mono text-[10px] px-2.5 py-0.5 rounded-full bg-white border border-slate-200 text-slate-600">
                        {item.model_name}
                      </span>
                    </div>
                    <p className="text-slate-600"><strong>Coverage:</strong> {item.data_coverage}</p>
                    {item.evaluation_metrics && (
                      <p className="text-slate-600 tabular-nums">
                        <strong>Evaluation:</strong>{' '}
                        {item.evaluation_metrics.mae !== undefined && item.evaluation_metrics.mae !== null
                          ? `MAE ${item.evaluation_metrics.mae} | RMSE ${item.evaluation_metrics.rmse} (${item.evaluation_metrics.validation_days}d holdout)`
                          : item.evaluation_metrics.note}
                      </p>
                    )}
                    <p className="text-[11px] text-slate-500"><strong>Limitations:</strong> {item.model_limitations}</p>

                    {Array.isArray(item.forecast) && item.forecast.length > 0 && (
                      <div className="grid grid-cols-4 sm:grid-cols-7 gap-1.5 pt-1">
                        {item.forecast.map((pt) => (
                          <div key={pt.date} className="p-2 rounded bg-white border border-slate-200 text-center tabular-nums">
                            <p className="text-[10px] text-slate-500">{pt.weekday}</p>
                            <p className="font-semibold text-[#0F5C6E]">{pt.predicted_count}</p>
                          </div>
                        ))}
                      </div>
                    )}

                    {Array.isArray(item.items_needing_restock) && (
                      <p className="font-medium text-slate-800">
                        Items flagged for reorder: <strong className="tabular-nums">{item.items_needing_restock.length}</strong>
                      </p>
                    )}
                    {Array.isArray(item.due_within_30_days) && (
                      <p className="font-medium text-slate-800">
                        Equipment due / in maintenance: <strong className="tabular-nums">{item.due_within_30_days.length}</strong>
                      </p>
                    )}
                  </div>
                ))}
              </div>
            </SectionCard>
          )}
        </div>
      )}

      {activeTab === 'reports' && (
        <div className="max-w-2xl">
          <SectionCard
            title="Automated Report Export"
            subtitle="Generate standardized PDF (ReportLab) and Excel (OpenPyXL) briefings with reporting period and generation timestamp"
          >
            <div className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="field-label">Report Type</label>
                  <select value={reportType} onChange={(e) => setReportType(e.target.value)} className="field-select w-full">
                    {reportOptions.map((opt) => (
                      <option key={opt.value} value={opt.value}>{opt.label}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="field-label">Reporting Period</label>
                  <select value={reportPeriod} onChange={(e) => setReportPeriod(e.target.value)} className="field-select w-full">
                    <option value="DAILY">Daily (Today)</option>
                    <option value="WEEKLY">Weekly (Last 7 Days)</option>
                    <option value="MONTHLY">Monthly (Last 30 Days)</option>
                  </select>
                </div>
              </div>
              <div className="pt-2 flex flex-wrap gap-3">
                <button
                  type="button"
                  disabled={Boolean(exporting)}
                  onClick={() => handleExport('pdf')}
                  className="btn-primary px-5"
                >
                  <FileText className="w-4 h-4" />
                  {exporting === 'pdf' ? 'Generating PDF...' : 'Download PDF Report'}
                </button>
                <button
                  type="button"
                  disabled={Boolean(exporting)}
                  onClick={() => handleExport('excel')}
                  className="btn-secondary px-5"
                >
                  <FileSpreadsheet className="w-4 h-4" />
                  {exporting === 'excel' ? 'Generating Excel...' : 'Download Excel (.xlsx)'}
                </button>
              </div>
            </div>
          </SectionCard>
        </div>
      )}
    </div>
  )
}
