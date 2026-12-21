import { useState } from 'react'
import {
  AlertCircle,
  Bot,
  CalendarDays,
  CheckCircle2,
  PieChart as PieChartIcon,
  Send,
  Sparkles,
  Stethoscope,
  Table2,
  X,
} from 'lucide-react'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'
import { schedulesApi } from '../services/hospitalApi'
import { extractErrorMessage } from '../services/api'

export const AI_BASE_URL = import.meta.env.VITE_AI_SERVICE_URL || 'http://localhost:8000'
const CHART_COLORS = ['#0F5C6E', '#0284C7', '#059669', '#D97706', '#DC2626', '#475569', '#0D9488']

export const ROLE_CHAT_PROMPTS = {
  ADMIN: [
    'Show a pie chart of available beds by ward',
    'Show a pie chart of appointments by department',
    'Check availability of all medicines',
    'Check availability of all hospital equipment',
    'Which doctors have the highest appointment workload?',
    'What is the total revenue for the previous month?',
  ],
  DOCTOR: [
    'Check availability of all medicines',
    'Check availability of all hospital equipment',
    'How many beds are currently available?',
    'Show a bar chart of my appointments',
    'How many diagnostic tests are pending?',
  ],
  STAFF: [
    'Show a pie chart of available beds by ward',
    'Check availability of all medicines',
    'Check availability of all hospital equipment',
    'Which inventory items are below minimum stock?',
    'How many diagnostic tests are pending?',
  ],
  BILLING: [
    'Show a bar chart of monthly revenue vs pending balance',
    'List unpaid or partial invoices requiring follow-up',
    'Show appointments by department',
  ],
  PATIENT: [
    'Book an appointment',
    'Show available doctors',
    'Check my upcoming appointments',
    'Check my laboratory tests',
    'View my bills and balance',
  ],
}

const ROLE_SUBTITLES = {
  ADMIN: 'Ask for hospital metrics, Pie/Bar charts, workload, inventory, or billing summaries',
  DOCTOR: 'Check medicine & equipment availability, ward beds, lab orders, and your appointments',
  STAFF: 'Check ward bed availability, medicines, supplies, equipment, and lab queues',
  BILLING: 'Inspect monthly revenue charts, pending invoices, and billing breakdowns',
  PATIENT: 'Book appointments, find available specialists, and check your visits, lab status & bills',
}

function AssistantChart({ chart }) {
  if (!chart || !Array.isArray(chart.data) || chart.data.length === 0) return null

  return (
    <div className="p-3.5 rounded-xl border border-slate-200 bg-slate-50/70">
      <p className="text-xs font-semibold text-slate-800 mb-3 flex items-center gap-1.5">
        <PieChartIcon className="w-3.5 h-3.5 text-[#0F5C6E]" />
        {chart.title}
      </p>
      <div className="h-56">
        <ResponsiveContainer width="100%" height="100%">
          {chart.type === 'pie' ? (
            <PieChart>
              <Pie
                data={chart.data}
                dataKey={chart.value_keys[0] || 'value'}
                nameKey={chart.label_key || 'label'}
                cx="50%"
                cy="50%"
                outerRadius={76}
                innerRadius={34}
                paddingAngle={2}
                label={({ name, value }) => `${name}: ${value}`}
              >
                {chart.data.map((_, idx) => (
                  <Cell key={idx} fill={CHART_COLORS[idx % CHART_COLORS.length]} />
                ))}
              </Pie>
              <Tooltip contentStyle={{ borderRadius: 10, borderColor: '#E2E8F0', fontSize: 12 }} />
              <Legend wrapperStyle={{ fontSize: 11 }} />
            </PieChart>
          ) : chart.type === 'line' ? (
            <LineChart data={chart.data}>
              <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
              <XAxis dataKey={chart.label_key} tick={{ fontSize: 11, fill: '#475569' }} />
              <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#475569' }} />
              <Tooltip contentStyle={{ borderRadius: 10, borderColor: '#E2E8F0', fontSize: 12 }} />
              <Legend wrapperStyle={{ fontSize: 11 }} />
              {chart.value_keys.map((key, idx) => (
                <Line
                  key={key}
                  type="monotone"
                  dataKey={key}
                  name={key.replaceAll('_', ' ')}
                  stroke={CHART_COLORS[idx % CHART_COLORS.length]}
                  strokeWidth={2}
                  dot={{ r: 3 }}
                />
              ))}
            </LineChart>
          ) : (
            <BarChart data={chart.data} barSize={24}>
              <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
              <XAxis dataKey={chart.label_key} tick={{ fontSize: 11, fill: '#475569' }} />
              <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#475569' }} />
              <Tooltip contentStyle={{ borderRadius: 10, borderColor: '#E2E8F0', fontSize: 12 }} />
              <Legend wrapperStyle={{ fontSize: 11 }} />
              {chart.value_keys.map((key, idx) => (
                <Bar
                  key={key}
                  dataKey={key}
                  name={key.replaceAll('_', ' ')}
                  fill={CHART_COLORS[idx % CHART_COLORS.length]}
                  radius={[4, 4, 0, 0]}
                />
              ))}
            </BarChart>
          )}
        </ResponsiveContainer>
      </div>
    </div>
  )
}

function ChatBookingWidget({ options, onBooked }) {
  const { showToast } = useToast()
  const [doctorId, setDoctorId] = useState(String(options.selectedDoctorId || ''))
  const [date, setDate] = useState(options.date || '')
  const [slots, setSlots] = useState(options.slots || [])
  const [workingDays, setWorkingDays] = useState(options.workingDays || [])
  const [selectedSlot, setSelectedSlot] = useState(null)
  const [reason, setReason] = useState(options.reason || '')
  const [loadingSlots, setLoadingSlots] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [bookedApt, setBookedApt] = useState(null)

  const refreshDoctorSlots = async (nextDocId, nextDate) => {
    if (!nextDocId || !nextDate) return
    setLoadingSlots(true)
    setSelectedSlot(null)
    try {
      const [sch, sl] = await Promise.all([
        schedulesApi.listByDoctor(nextDocId),
        schedulesApi.getSlots(nextDocId, nextDate),
      ])
      setWorkingDays([...new Set((sch || []).filter((s) => s.isActive !== false).map((s) => s.dayOfWeek))])
      setSlots((sl?.slots || []).filter((s) => s.available))
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoadingSlots(false)
    }
  }

  const handleConfirm = async () => {
    if (!selectedSlot) {
      showToast('Please select a time slot first', 'error')
      return
    }
    setSubmitting(true)
    try {
      const token = localStorage.getItem('mediintel_token')
      const res = await fetch(`${AI_BASE_URL}/api/ai/patient/book`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({
          doctor_id: Number(doctorId),
          appointment_date: date,
          start_time: selectedSlot.startTime,
          end_time: selectedSlot.endTime,
          reason: reason || 'Booked via MediIntel AI Assistant',
        }),
      })
      const payload = await res.json().catch(() => ({}))
      if (!res.ok) {
        throw new Error(payload.detail || 'Could not confirm booking')
      }
      setBookedApt(payload)
      showToast(`Appointment ${payload.appointmentCode} booked!`)
      onBooked?.(payload)
    } catch (err) {
      showToast(err.message || 'Booking failed', 'error')
    } finally {
      setSubmitting(false)
    }
  }

  if (bookedApt) {
    return (
      <div className="p-3.5 rounded-xl border border-emerald-200 bg-emerald-50 text-xs text-emerald-900 flex items-start gap-2.5">
        <CheckCircle2 className="w-4 h-4 text-emerald-700 shrink-0 mt-0.5" />
        <div>
          <p className="font-semibold">
            Confirmed: {bookedApt.appointmentCode} — {bookedApt.doctorName}
          </p>
          <p className="mt-0.5 tabular-nums">
            {bookedApt.appointmentDate} at {String(bookedApt.startTime).slice(0, 5)} ({bookedApt.departmentName})
          </p>
        </div>
      </div>
    )
  }

  return (
    <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/70 space-y-3 text-xs">
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
        <div>
          <label className="field-label">Doctor</label>
          <select
            value={doctorId}
            onChange={(e) => {
              const id = e.target.value
              setDoctorId(id)
              refreshDoctorSlots(id, date)
            }}
            className="field-select w-full text-xs"
          >
            {(options.doctors || []).map((d) => (
              <option key={d.id} value={d.id}>
                {d.fullName} ({d.departmentName})
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="field-label">Date</label>
          <input
            type="date"
            value={date}
            onChange={(e) => {
              const nextDate = e.target.value
              setDate(nextDate)
              refreshDoctorSlots(doctorId, nextDate)
            }}
            className="field-input text-xs"
          />
        </div>
      </div>

      {workingDays.length > 0 && (
        <p className="text-[11px] text-[#0F5C6E]">Working days: {workingDays.join(', ')}</p>
      )}

      {loadingSlots ? (
        <p className="text-slate-500">Checking open time slots...</p>
      ) : slots.length === 0 ? (
        <p className="text-amber-800 bg-amber-50 border border-amber-200 rounded-lg p-2.5">
          No open slots on {date}. Choose one of the working days above.
        </p>
      ) : (
        <div className="grid grid-cols-3 sm:grid-cols-4 gap-1.5">
          {slots.map((sl) => {
            const active = selectedSlot?.startTime === sl.startTime
            return (
              <button
                key={sl.startTime}
                type="button"
                onClick={() => setSelectedSlot(sl)}
                className={`h-8 rounded-lg border font-mono text-xs tabular-nums transition-colors ${
                  active
                    ? 'bg-[#0F5C6E] text-white border-[#0B4A59] font-semibold'
                    : 'bg-white border-slate-300 text-slate-800 hover:bg-[#F0F7F9]'
                }`}
              >
                {String(sl.startTime).slice(0, 5)}
              </button>
            )
          })}
        </div>
      )}

      <div className="flex flex-col sm:flex-row gap-2 pt-1">
        <input
          type="text"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          placeholder="Optional symptoms or reason for visit..."
          className="field-input flex-1 text-xs"
        />
        <button
          type="button"
          disabled={submitting || !selectedSlot}
          onClick={handleConfirm}
          className="btn-primary shrink-0"
        >
          <CalendarDays className="w-3.5 h-3.5" />
          {submitting ? 'Booking...' : 'Confirm Booking'}
        </button>
      </div>
    </div>
  )
}

export function ChatAssistantPanel({ aiStatus = 'online', onStatusChange, compact = false, onClose }) {
  const { user } = useAuth()
  const role = user?.role || 'STAFF'
  const prompts = ROLE_CHAT_PROMPTS[role] || ROLE_CHAT_PROMPTS.ADMIN
  const [question, setQuestion] = useState('')
  const [sending, setSending] = useState(false)
  const [messages, setMessages] = useState([])
  const [viewModeByMsg, setViewModeByMsg] = useState({})

  const submitQuery = async (promptText) => {
    const text = (promptText ?? question).trim()
    if (!text || sending) return

    const userMsg = {
      id: `u-${Date.now()}`,
      sender: 'user',
      content: text,
      timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
    }
    setMessages((prev) => [...prev, userMsg])
    setQuestion('')
    setSending(true)

    try {
      const token = localStorage.getItem('mediintel_token')
      const res = await fetch(`${AI_BASE_URL}/api/ai/query`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({ question: text }),
      })

      if (!res.ok) {
        const errPayload = await res.json().catch(() => ({}))
        throw new Error(errPayload.detail || `AI service returned status ${res.status}`)
      }

      const payload = await res.json()
      const msgId = `a-${Date.now()}`
      onStatusChange?.('online')
      if (payload.chart) {
        setViewModeByMsg((prev) => ({ ...prev, [msgId]: 'chart' }))
      }
      setMessages((prev) => [
        ...prev,
        {
          id: msgId,
          sender: 'assistant',
          content: payload.answer || 'No response returned.',
          dataSource: payload.data_source,
          reportingPeriod: payload.reporting_period,
          modelUsed: payload.model_used,
          chart: payload.chart || null,
          bookingOptions: payload.booking_options || null,
          rows: Array.isArray(payload.rows) ? payload.rows : null,
          timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        },
      ])
    } catch (err) {
      const unreachable = err.name === 'TypeError' || String(err.message).includes('Failed to fetch')
      if (unreachable) onStatusChange?.('offline')
      setMessages((prev) => [
        ...prev,
        {
          id: `e-${Date.now()}`,
          sender: 'error',
          content: unreachable
            ? `AI Assistant service (${AI_BASE_URL}) is currently offline.`
            : err.message,
          timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        },
      ])
    } finally {
      setSending(false)
    }
  }

  return (
    <div className={`bg-white/95 border border-slate-200/80 rounded-2xl shadow-lift overflow-hidden flex flex-col ${compact ? 'h-full' : ''}`}>
      <div className="px-5 py-4 bg-gradient-to-r from-[#092C36] via-[#0F5C6E] to-[#0E7490] bg-clinical-mesh text-white flex items-center justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-9 h-9 rounded-full bg-white/15 border border-white/25 flex items-center justify-center shrink-0">
            {role === 'PATIENT' ? <Stethoscope className="w-4 h-4" /> : <Sparkles className="w-4 h-4" />}
          </div>
          <div className="min-w-0">
            <h3 className="text-sm font-semibold tracking-tight truncate">
              {role === 'PATIENT' ? 'MediIntel Care Assistant' : `MediIntel ${role} Assistant`}
            </h3>
            <p className="text-[11px] text-teal-100/90 truncate">
              {ROLE_SUBTITLES[role] || 'Role-governed hospital intelligence assistant'}
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2 shrink-0">
          {messages.length > 0 && (
            <button
              type="button"
              onClick={() => setMessages([])}
              className="px-2.5 py-1 rounded-full text-[11px] bg-white/10 hover:bg-white/20 text-white transition-colors"
            >
              New Chat
            </button>
          )}
          <span
            className={`px-2.5 py-0.5 rounded-full text-[11px] font-medium ${
              aiStatus === 'online' ? 'bg-emerald-400/20 text-emerald-100' : 'bg-amber-400/20 text-amber-100'
            }`}
          >
            {aiStatus === 'online' ? 'Online' : 'Offline'}
          </span>
          {onClose && (
            <button
              type="button"
              onClick={onClose}
              aria-label="Close AI Assistant"
              className="p-1.5 rounded-full bg-white/10 hover:bg-white/20 text-white transition-colors"
            >
              <X className="w-4 h-4" />
            </button>
          )}
        </div>
      </div>

      <div className={`p-5 space-y-4 overflow-y-auto bg-chat-canvas flex-1 ${compact ? 'min-h-[340px]' : 'min-h-[420px] max-h-[560px]'}`}>
        {messages.length === 0 ? (
          <div className="space-y-4 pt-2">
            <div className="flex items-start gap-3">
              <div className="w-8 h-8 rounded-full bg-[#0F5C6E] text-white flex items-center justify-center shrink-0 mt-0.5">
                <Bot className="w-4 h-4" />
              </div>
              <div className="bg-white border border-slate-200 rounded-2xl rounded-tl-sm px-4 py-3 text-[13px] text-slate-700 shadow-card max-w-xl leading-relaxed">
                <p className="font-semibold text-slate-900 mb-1">Hello, {user?.fullName}</p>
                <p>
                  {role === 'PATIENT'
                    ? 'I can help you check available doctors, book a new appointment right inside this chat, or check your appointments, lab test updates, and billing balance.'
                    : `Ask me about your ${role.toLowerCase()} operations, availability checks, or request an instant pie/bar/line chart from live hospital data.`}
                </p>
              </div>
            </div>

            <div className="pl-11 flex flex-wrap gap-2">
              {prompts.map((p) => (
                <button
                  key={p}
                  type="button"
                  onClick={() => submitQuery(p)}
                  disabled={sending}
                  className="px-3.5 py-2 rounded-full border border-[#CBE2E7] bg-white hover:bg-[#F0F7F9] text-xs font-medium text-[#0F5C6E] shadow-card transition-colors disabled:opacity-50 text-left"
                >
                  {p}
                </button>
              ))}
            </div>
          </div>
        ) : (
          messages.map((msg) => {
            if (msg.sender === 'user') {
              return (
                <div key={msg.id} className="flex justify-end">
                  <div className="max-w-[82%] rounded-2xl rounded-tr-sm bg-[#0F5C6E] text-white px-4 py-2.5 text-[13px] shadow-card">
                    <p>{msg.content}</p>
                    <p className="text-[10px] text-teal-100/80 mt-1 text-right tabular-nums">{msg.timestamp}</p>
                  </div>
                </div>
              )
            }

            if (msg.sender === 'error') {
              return (
                <div key={msg.id} className="flex items-start gap-2.5">
                  <div className="w-8 h-8 rounded-full bg-rose-100 text-rose-700 flex items-center justify-center shrink-0">
                    <AlertCircle className="w-4 h-4" />
                  </div>
                  <div className="max-w-[88%] rounded-2xl rounded-tl-sm bg-rose-50 border border-rose-200 text-rose-800 px-4 py-3 text-xs">
                    {msg.content}
                  </div>
                </div>
              )
            }

            const mode = viewModeByMsg[msg.id] || (msg.chart ? 'chart' : 'table')
            const hasChart = Boolean(msg.chart)
            const hasRows = Boolean(msg.rows && msg.rows.length > 0)

            return (
              <div key={msg.id} className="flex items-start gap-2.5">
                <div className="w-8 h-8 rounded-full bg-[#0F5C6E] text-white flex items-center justify-center shrink-0 mt-0.5">
                  <Bot className="w-4 h-4" />
                </div>
                <div className="flex-1 max-w-[92%] rounded-2xl rounded-tl-sm bg-white border border-slate-200 px-4 py-3.5 text-[13px] text-slate-800 shadow-card space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="leading-relaxed whitespace-pre-line flex-1">{msg.content}</p>
                    {hasChart && hasRows && (
                      <div className="inline-flex rounded-full border border-slate-200 bg-slate-50 p-0.5 text-[11px] shrink-0">
                        <button
                          type="button"
                          onClick={() => setViewModeByMsg((p) => ({ ...p, [msg.id]: 'chart' }))}
                          className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full ${
                            mode === 'chart' ? 'bg-white text-[#0F5C6E] font-semibold shadow-sm' : 'text-slate-600'
                          }`}
                        >
                          <PieChartIcon className="w-3 h-3" /> Chart
                        </button>
                        <button
                          type="button"
                          onClick={() => setViewModeByMsg((p) => ({ ...p, [msg.id]: 'table' }))}
                          className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full ${
                            mode === 'table' ? 'bg-white text-[#0F5C6E] font-semibold shadow-sm' : 'text-slate-600'
                          }`}
                        >
                          <Table2 className="w-3 h-3" /> Table
                        </button>
                      </div>
                    )}
                  </div>

                  {msg.bookingOptions && (
                    <ChatBookingWidget
                      options={msg.bookingOptions}
                      onBooked={(apt) => {
                        setMessages((prev) => [
                          ...prev,
                          {
                            id: `c-${Date.now()}`,
                            sender: 'assistant',
                            content: `Appointment ${apt.appointmentCode} is confirmed for ${apt.appointmentDate} at ${String(apt.startTime).slice(0, 5)} with ${apt.doctorName}.`,
                            timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
                          },
                        ])
                      }}
                    />
                  )}

                  {hasChart && mode === 'chart' && <AssistantChart chart={msg.chart} />}

                  {!msg.bookingOptions && hasRows && (!hasChart || mode === 'table') && (
                    <div className="overflow-x-auto border border-slate-200 rounded-xl">
                      <table className="data-table text-xs">
                        <thead>
                          <tr>
                            {Object.keys(msg.rows[0]).map((col) => (
                              <th key={col}>{col.replaceAll('_', ' ')}</th>
                            ))}
                          </tr>
                        </thead>
                        <tbody>
                          {msg.rows.slice(0, 12).map((row, idx) => (
                            <tr key={idx}>
                              {Object.values(row).map((val, cIdx) => (
                                <td key={cIdx} className="tabular-nums">{String(val ?? '—')}</td>
                              ))}
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}

                  <div className="pt-1.5 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2 text-[10px] text-slate-400">
                    <span>
                      {msg.dataSource ? `${msg.dataSource} • ${msg.reportingPeriod || ''}` : 'Live clinical workspace'}
                    </span>
                    <span className="tabular-nums">{msg.timestamp}</span>
                  </div>
                </div>
              </div>
            )
          })
        )}

        {sending && (
          <div className="flex items-center gap-2.5 pl-1">
            <div className="w-8 h-8 rounded-full bg-[#0F5C6E]/10 text-[#0F5C6E] flex items-center justify-center">
              <Bot className="w-4 h-4" />
            </div>
            <div className="px-4 py-2.5 rounded-2xl bg-white border border-slate-200 text-xs text-slate-500 flex items-center gap-2">
              <span className="w-3 h-3 rounded-full border-2 border-[#0F5C6E] border-t-transparent animate-spin" />
              <span>Preparing response from live hospital data...</span>
            </div>
          </div>
        )}
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault()
          submitQuery()
        }}
        className="p-3.5 border-t border-slate-200 bg-white flex items-center gap-2"
      >
        <input
          type="text"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder={
            role === 'PATIENT'
              ? "Ask or book (e.g. 'Book appointment with Dr. Aarav Sharma')..."
              : "Ask anything or request a chart (e.g. 'Show a pie chart of available beds')..."
          }
          className="field-input flex-1 rounded-full px-4"
          disabled={sending}
        />
        <button type="submit" disabled={sending || !question.trim()} className="btn-primary rounded-full px-5 shrink-0">
          <Send className="w-3.5 h-3.5" /> Send
        </button>
      </form>
    </div>
  )
}
