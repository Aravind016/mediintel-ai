const STATUS_STYLES = {
  ACTIVE: { badge: 'bg-emerald-50 text-emerald-800 border-emerald-200', dot: 'bg-emerald-600' },
  AVAILABLE: { badge: 'bg-emerald-50 text-emerald-800 border-emerald-200', dot: 'bg-emerald-600' },
  PAID: { badge: 'bg-emerald-50 text-emerald-800 border-emerald-200', dot: 'bg-emerald-600' },
  COMPLETED: { badge: 'bg-emerald-50 text-emerald-800 border-emerald-200', dot: 'bg-emerald-600' },
  SENT: { badge: 'bg-emerald-50 text-emerald-800 border-emerald-200', dot: 'bg-emerald-600' },
  APPROVED: { badge: 'bg-emerald-50 text-emerald-800 border-emerald-200', dot: 'bg-emerald-600' },

  DISCHARGED: { badge: 'bg-slate-100 text-slate-700 border-slate-200', dot: 'bg-slate-400' },
  RELEASED: { badge: 'bg-slate-100 text-slate-700 border-slate-200', dot: 'bg-slate-400' },
  RETURNED: { badge: 'bg-slate-100 text-slate-700 border-slate-200', dot: 'bg-slate-400' },
  ROUTINE: { badge: 'bg-slate-100 text-slate-700 border-slate-200', dot: 'bg-slate-400' },
  LOW: { badge: 'bg-slate-100 text-slate-700 border-slate-200', dot: 'bg-slate-400' },
  INACTIVE: { badge: 'bg-slate-100 text-slate-600 border-slate-200', dot: 'bg-slate-400' },
  NO_SHOW: { badge: 'bg-slate-100 text-slate-600 border-slate-200', dot: 'bg-slate-400' },

  SCHEDULED: { badge: 'bg-sky-50 text-sky-800 border-sky-200', dot: 'bg-sky-600' },
  ORDERED: { badge: 'bg-sky-50 text-sky-800 border-sky-200', dot: 'bg-sky-600' },
  ADMITTED: { badge: 'bg-sky-50 text-sky-800 border-sky-200', dot: 'bg-sky-600' },
  CONFIRMED: { badge: 'bg-[#F0F7F9] text-[#0F5C6E] border-[#CBE2E7]', dot: 'bg-[#0F5C6E]' },
  SAMPLE_COLLECTED: { badge: 'bg-[#F0F7F9] text-[#0F5C6E] border-[#CBE2E7]', dot: 'bg-[#0F5C6E]' },
  IN_USE: { badge: 'bg-[#F0F7F9] text-[#0F5C6E] border-[#CBE2E7]', dot: 'bg-[#0F5C6E]' },

  IN_PROGRESS: { badge: 'bg-amber-50 text-amber-800 border-amber-200', dot: 'bg-amber-600' },
  PARTIAL: { badge: 'bg-amber-50 text-amber-800 border-amber-200', dot: 'bg-amber-600' },
  PENDING: { badge: 'bg-amber-50 text-amber-800 border-amber-200', dot: 'bg-amber-600' },
  MAINTENANCE: { badge: 'bg-amber-50 text-amber-800 border-amber-200', dot: 'bg-amber-600' },
  MEDIUM: { badge: 'bg-amber-50 text-amber-800 border-amber-200', dot: 'bg-amber-600' },
  HIGH: { badge: 'bg-orange-50 text-orange-800 border-orange-200', dot: 'bg-orange-600' },
  URGENT: { badge: 'bg-orange-50 text-orange-800 border-orange-200', dot: 'bg-orange-600' },

  OCCUPIED: { badge: 'bg-rose-50 text-rose-800 border-rose-200', dot: 'bg-rose-600' },
  CRITICAL: { badge: 'bg-rose-50 text-rose-800 border-rose-200', dot: 'bg-rose-600' },
  STAT: { badge: 'bg-rose-50 text-rose-800 border-rose-200', dot: 'bg-rose-600' },
  CANCELLED: { badge: 'bg-rose-50 text-rose-700 border-rose-200', dot: 'bg-rose-600' },
  FAILED: { badge: 'bg-rose-50 text-rose-800 border-rose-200', dot: 'bg-rose-600' },
  LOCKED: { badge: 'bg-rose-50 text-rose-800 border-rose-200', dot: 'bg-rose-600' },
}

export function StatusBadge({ value }) {
  const label = value || 'UNKNOWN'
  const style = STATUS_STYLES[label] || {
    badge: 'bg-slate-100 text-slate-700 border-slate-200',
    dot: 'bg-slate-400',
  }
  return (
    <span
      className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full border text-[11px] font-medium whitespace-nowrap ${style.badge}`}
    >
      <span className={`w-1.5 h-1.5 rounded-full shrink-0 ${style.dot}`} />
      <span>{String(label).replaceAll('_', ' ')}</span>
    </span>
  )
}
