export function SectionCard({
  title,
  subtitle,
  action,
  noPadding = false,
  className = '',
  children,
}) {
  return (
    <section
      className={`bg-white/90 backdrop-blur-sm border border-slate-200/80 rounded-2xl shadow-card overflow-hidden transition-all duration-200 hover:shadow-lift ${className}`}
    >
      {(title || action) && (
        <div className="px-6 py-4 border-b border-slate-100 bg-gradient-to-r from-[#F4F8FB]/90 via-white/90 to-[#F7FAFC]/90 flex flex-wrap items-center justify-between gap-2">
          <div>
            {title && <h3 className="font-display text-[15px] font-bold tracking-tight text-slate-900">{title}</h3>}
            {subtitle && <p className="text-xs text-slate-500 mt-0.5">{subtitle}</p>}
          </div>
          {action && <div className="shrink-0">{action}</div>}
        </div>
      )}
      <div className={noPadding ? '' : 'p-6'}>{children}</div>
    </section>
  )
}
