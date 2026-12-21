export function StatCard({ title, value, subtitle, icon: Icon, accent = 'neutral', progress, onClick }) {
  const styles = {
    sky: {
      topBar: 'from-[#0F5C6E] to-cyan-500',
      iconBox: 'text-[#0F5C6E] bg-gradient-to-br from-[#F0F7F9] to-cyan-50 border-[#CBE2E7]',
      barFill: 'bg-gradient-to-r from-[#0F5C6E] to-cyan-500',
    },
    emerald: {
      topBar: 'from-emerald-500 to-teal-500',
      iconBox: 'text-emerald-700 bg-gradient-to-br from-emerald-50 to-teal-50 border-emerald-200/80',
      barFill: 'bg-gradient-to-r from-emerald-500 to-teal-500',
    },
    amber: {
      topBar: 'from-amber-500 to-orange-400',
      iconBox: 'text-amber-700 bg-gradient-to-br from-amber-50 to-orange-50 border-amber-200/80',
      barFill: 'bg-gradient-to-r from-amber-500 to-orange-400',
    },
    rose: {
      topBar: 'from-rose-500 to-pink-500',
      iconBox: 'text-rose-700 bg-gradient-to-br from-rose-50 to-pink-50 border-rose-200/80',
      barFill: 'bg-gradient-to-r from-rose-500 to-pink-500',
    },
    indigo: {
      topBar: 'from-indigo-500 to-sky-500',
      iconBox: 'text-indigo-700 bg-gradient-to-br from-indigo-50 to-sky-50 border-indigo-200/80',
      barFill: 'bg-gradient-to-r from-indigo-500 to-sky-500',
    },
    neutral: {
      topBar: 'from-slate-400 to-slate-500',
      iconBox: 'text-slate-700 bg-gradient-to-br from-slate-100 to-slate-50 border-slate-200',
      barFill: 'bg-slate-600',
    },
  }
  const theme = styles[accent] || styles.neutral

  return (
    <div
      onClick={onClick}
      className={`group relative overflow-hidden bg-white rounded-2xl border border-slate-200/80 p-5 shadow-card transition-all duration-200 ${
        onClick ? 'cursor-pointer hover:border-[#CBE2E7] hover:shadow-lift hover:-translate-y-0.5' : 'hover:shadow-lift hover:-translate-y-0.5'
      }`}
    >
      <div className={`absolute inset-x-0 top-0 h-[3px] bg-gradient-to-r ${theme.topBar} opacity-85`} />

      <div className="flex items-start justify-between gap-2.5">
        <div className="min-w-0 flex-1">
          <p className="text-[11px] font-bold uppercase tracking-wider text-slate-400 leading-tight">{title}</p>
          <p className="mt-2 font-display text-[26px] leading-none font-bold tracking-tight text-slate-900 tabular-nums">
            {value}
          </p>
          {subtitle && <p className="mt-2 text-xs text-slate-500 leading-snug">{subtitle}</p>}
        </div>
        {Icon && (
          <div className={`p-2.5 rounded-xl border shrink-0 shadow-sm transition-transform group-hover:scale-105 ${theme.iconBox}`}>
            <Icon className="w-4 h-4" />
          </div>
        )}
      </div>

      {typeof progress === 'number' && (
        <div className="mt-3.5 h-1.5 w-full rounded-full bg-slate-100 overflow-hidden">
          <div
            className={`h-full rounded-full ${theme.barFill} transition-all duration-500`}
            style={{ width: `${Math.max(4, Math.min(100, progress))}%` }}
          />
        </div>
      )}
    </div>
  )
}
