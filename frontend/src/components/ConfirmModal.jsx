import { AlertTriangle } from 'lucide-react'
import { Modal } from './Modal'

export function ConfirmModal({
  open,
  title = 'Confirm Action',
  message,
  confirmLabel = 'Confirm',
  danger = false,
  onConfirm,
  onCancel,
}) {
  return (
    <Modal open={open} title={title} onClose={onCancel} maxWidth="max-w-md">
      <div className="flex items-start gap-3">
        <div
          className={`p-2.5 rounded-full border shrink-0 ${
            danger ? 'bg-rose-50 text-rose-700 border-rose-200' : 'bg-[#F0F7F9] text-[#0F5C6E] border-[#CBE2E7]'
          }`}
        >
          <AlertTriangle className="w-4 h-4" />
        </div>
        <p className="text-[13px] text-slate-600 leading-relaxed">{message}</p>
      </div>
      <div className="mt-5 pt-4 border-t border-slate-100 flex justify-end gap-2">
        <button type="button" onClick={onCancel} className="btn-secondary">
          Cancel
        </button>
        <button
          type="button"
          onClick={onConfirm}
          className={danger ? 'btn-danger' : 'btn-primary'}
        >
          {confirmLabel}
        </button>
      </div>
    </Modal>
  )
}
