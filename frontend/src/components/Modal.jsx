import { useEffect } from 'react'
import { X } from 'lucide-react'

export function Modal({ open, title, subtitle, onClose, children, maxWidth = 'max-w-lg' }) {
  useEffect(() => {
    if (!open) return undefined
    const handleKey = (e) => {
      if (e.key === 'Escape') onClose?.()
    }
    window.addEventListener('keydown', handleKey)
    return () => window.removeEventListener('keydown', handleKey)
  }, [open, onClose])

  if (!open) return null

  return (
    <div
      className="fixed inset-0 z-40 flex items-center justify-center bg-slate-900/50 backdrop-blur-[2px] p-4 overflow-y-auto"
      role="dialog"
      aria-modal="true"
    >
      <div className={`bg-white rounded-2xl shadow-2xl border border-slate-200/80 w-full ${maxWidth} my-8 overflow-hidden`}>
        <div className="flex items-start justify-between gap-3 px-6 py-4 border-b border-white/10 bg-gradient-to-r from-[#0B3B48] to-[#0F5C6E] text-white">
          <div>
            <h3 className="font-display text-base font-bold">{title}</h3>
            {subtitle && <p className="text-xs text-teal-100/90 mt-0.5">{subtitle}</p>}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close dialog"
            className="p-1.5 rounded-full text-teal-100 hover:text-white hover:bg-white/15 transition-colors"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="p-5 max-h-[80vh] overflow-y-auto">{children}</div>
      </div>
    </div>
  )
}
