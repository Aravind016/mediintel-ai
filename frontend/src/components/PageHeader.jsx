export function PageHeader({ title, description, meta, actions }) {
  return (
    <div className="relative overflow-hidden bg-white/85 backdrop-blur-md border border-slate-200/80 rounded-2xl shadow-card px-6 py-5 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
      <div className="pointer-events-none absolute -right-10 -top-10 w-44 h-44 rounded-full bg-gradient-to-br from-teal-400/15 to-cyan-400/10 blur-2xl" />
      <div className="relative z-10 min-w-0 flex items-start gap-3.5">
        <span className="w-1.5 self-stretch rounded-full bg-gradient-to-b from-[#0F5C6E] via-[#0E7490] to-teal-400 shrink-0 hidden sm:block" />
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2.5">
            <h2 className="font-display text-xl sm:text-2xl font-bold tracking-tight text-slate-900">
              {title}
            </h2>
            {meta}
          </div>
          {description && (
            <p className="mt-1 text-[13px] text-slate-500 leading-relaxed">{description}</p>
          )}
        </div>
      </div>
      {actions && (
        <div className="relative z-10 flex flex-wrap items-center gap-2.5 shrink-0">{actions}</div>
      )}
    </div>
  )
}
