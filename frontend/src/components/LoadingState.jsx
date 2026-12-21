export function LoadingState({ message = 'Loading clinical records...' }) {
  return (
    <div className="flex items-center justify-center py-12 text-[13px] text-slate-500 gap-2.5">
      <span className="w-4 h-4 rounded-full border-2 border-[#0F5C6E] border-t-transparent animate-spin" />
      <span>{message}</span>
    </div>
  )
}

export function EmptyState({ message = 'No records found.' }) {
  return (
    <div className="py-10 px-4 text-center text-[13px] text-slate-500 bg-slate-50/70 rounded-xl border border-slate-200">
      {message}
    </div>
  )
}
