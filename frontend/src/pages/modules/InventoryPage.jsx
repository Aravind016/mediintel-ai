import { useCallback, useEffect, useState } from 'react'
import { AlertTriangle, Plus, Search } from 'lucide-react'
import { inventoryApi } from '../../services/hospitalApi'
import { extractErrorMessage } from '../../services/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { PageHeader } from '../../components/PageHeader'
import { SectionCard } from '../../components/SectionCard'
import { PaginationBar } from '../../components/PaginationBar'
import { Modal } from '../../components/Modal'
import { EmptyState, LoadingState } from '../../components/LoadingState'

export function InventoryPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'

  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [filters, setFilters] = useState({ category: '', lowStockOnly: false, search: '', page: 0 })
  const [createOpen, setCreateOpen] = useState(false)
  const [form, setForm] = useState({ sku: '', name: '', category: 'MEDICATION', quantityAvailable: 50, unit: 'UNITS', minStockLevel: 15, unitPrice: 50, supplierName: '' })
  const [txItem, setTxItem] = useState(null)
  const [txForm, setTxForm] = useState({ transactionType: 'STOCK_IN', quantity: 10, referenceNote: '' })

  const loadItems = useCallback(async () => {
    setLoading(true)
    try {
      const res = await inventoryApi.list({
        category: filters.category || undefined,
        lowStockOnly: filters.lowStockOnly,
        search: filters.search || undefined,
        page: filters.page,
        size: 10,
      })
      setData(res)
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    } finally {
      setLoading(false)
    }
  }, [filters, showToast])

  useEffect(() => {
    loadItems()
  }, [loadItems])

  const handleCreate = async (e) => {
    e.preventDefault()
    try {
      await inventoryApi.create({
        ...form,
        quantityAvailable: Number(form.quantityAvailable),
        minStockLevel: Number(form.minStockLevel),
        unitPrice: Number(form.unitPrice),
      })
      showToast('Inventory item added')
      setCreateOpen(false)
      loadItems()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  const handleRecordTx = async (e) => {
    e.preventDefault()
    try {
      await inventoryApi.recordTransaction(txItem.id, {
        ...txForm,
        quantity: Number(txForm.quantity),
      })
      showToast('Stock updated')
      setTxItem(null)
      loadItems()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Medical Inventory & Pharmacy Stock"
        description="Track stock transactions, expiry dates, suppliers, and minimum stock alerts"
        actions={
          canManage && (
            <button type="button" onClick={() => setCreateOpen(true)} className="btn-primary">
              <Plus className="w-4 h-4" /> Add Item
            </button>
          )
        }
      />

      <SectionCard noPadding>
        <div className="p-4 border-b border-slate-200/80 grid grid-cols-1 sm:grid-cols-4 gap-3 items-center">
          <div className="relative sm:col-span-2">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search SKU or item name..."
              value={filters.search}
              onChange={(e) => setFilters((p) => ({ ...p, search: e.target.value, page: 0 }))}
              className="field-input pl-9"
            />
          </div>
          <select
            value={filters.category}
            onChange={(e) => setFilters((p) => ({ ...p, category: e.target.value, page: 0 }))}
            className="field-select"
          >
            <option value="">All Categories</option>
            {['MEDICATION', 'CONSUMABLE', 'SURGICAL', 'LAB_SUPPLY', 'OTHER'].map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
          <label className="inline-flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={filters.lowStockOnly}
              onChange={(e) => setFilters((p) => ({ ...p, lowStockOnly: e.target.checked, page: 0 }))}
              className="rounded border-slate-300 text-[#0F5C6E]"
            />
            Low Stock Only
          </label>
        </div>

        {loading ? (
          <LoadingState />
        ) : data.content.length === 0 ? (
          <div className="p-5">
            <EmptyState message="No inventory items found." />
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>SKU</th>
                    <th>Item</th>
                    <th>Category</th>
                    <th>Available / Min</th>
                    <th>Expiry</th>
                    {canManage && <th className="text-right">Stock Tx</th>}
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((item) => (
                    <tr key={item.id}>
                      <td className="font-mono text-xs font-semibold text-[#0F5C6E]">{item.sku}</td>
                      <td>
                        <p className="font-medium text-slate-900">{item.name}</p>
                        <p className="text-[11px] text-slate-500">{item.supplierName || 'Internal'}</p>
                      </td>
                      <td>{item.category}</td>
                      <td className="tabular-nums">
                        <span className={`font-semibold ${item.lowStock ? 'text-rose-700' : 'text-emerald-700'}`}>
                          {item.quantityAvailable} {item.unit}
                        </span>
                        <span className="text-slate-400"> (min {item.minStockLevel})</span>
                        {item.lowStock && (
                          <span className="ml-2 inline-flex items-center gap-1 px-1.5 py-0.5 rounded bg-rose-50 border border-rose-200 text-[10px] font-semibold text-rose-700">
                            <AlertTriangle className="w-3 h-3" /> LOW
                          </span>
                        )}
                      </td>
                      <td className="tabular-nums text-slate-600">{item.expiryDate || '—'}</td>
                      {canManage && (
                        <td className="text-right">
                          <button
                            type="button"
                            onClick={() => {
                              setTxItem(item)
                              setTxForm({ transactionType: 'STOCK_IN', quantity: 10, referenceNote: '' })
                            }}
                            className="text-xs font-medium text-[#0F5C6E] hover:underline"
                          >
                            Adjust Stock
                          </button>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <PaginationBar page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={(page) => setFilters((p) => ({ ...p, page }))} />
          </>
        )}
      </SectionCard>

      <Modal open={createOpen} title="Add Inventory Item" onClose={() => setCreateOpen(false)}>
        <form onSubmit={handleCreate} className="grid grid-cols-2 gap-3.5">
          <div>
            <label className="field-label">SKU *</label>
            <input required value={form.sku} onChange={(e) => setForm((p) => ({ ...p, sku: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Category *</label>
            <select value={form.category} onChange={(e) => setForm((p) => ({ ...p, category: e.target.value }))} className="field-select w-full">
              {['MEDICATION', 'CONSUMABLE', 'SURGICAL', 'LAB_SUPPLY', 'OTHER'].map((c) => <option key={c} value={c}>{c}</option>)}
            </select>
          </div>
          <div className="col-span-2">
            <label className="field-label">Item Name *</label>
            <input required value={form.name} onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Initial Qty *</label>
            <input type="number" min={0} required value={form.quantityAvailable} onChange={(e) => setForm((p) => ({ ...p, quantityAvailable: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Min Stock Level *</label>
            <input type="number" min={0} required value={form.minStockLevel} onChange={(e) => setForm((p) => ({ ...p, minStockLevel: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Unit *</label>
            <input required value={form.unit} onChange={(e) => setForm((p) => ({ ...p, unit: e.target.value }))} className="field-input" />
          </div>
          <div>
            <label className="field-label">Unit Price (₹) *</label>
            <input type="number" min={0} required value={form.unitPrice} onChange={(e) => setForm((p) => ({ ...p, unitPrice: e.target.value }))} className="field-input" />
          </div>
          <div className="col-span-2 pt-3 border-t border-slate-100 flex justify-end gap-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="btn-secondary">Cancel</button>
            <button type="submit" className="btn-primary">Save Item</button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(txItem)} title={txItem ? `Adjust Stock — ${txItem.name}` : ''} onClose={() => setTxItem(null)} maxWidth="max-w-md">
        {txItem && (
          <form onSubmit={handleRecordTx} className="space-y-3.5">
            <p className="text-[13px] text-slate-600">
              Current Stock: <strong className="text-slate-900 tabular-nums">{txItem.quantityAvailable} {txItem.unit}</strong>
            </p>
            <div>
              <label className="field-label">Transaction Type</label>
              <select value={txForm.transactionType} onChange={(e) => setTxForm((p) => ({ ...p, transactionType: e.target.value }))} className="field-select w-full">
                <option value="STOCK_IN">STOCK IN (+)</option>
                <option value="STOCK_OUT">STOCK OUT (-)</option>
                <option value="EXPIRED">EXPIRED (-)</option>
                <option value="ADJUSTMENT">ADJUSTMENT (Set Exact)</option>
              </select>
            </div>
            <div>
              <label className="field-label">Quantity *</label>
              <input type="number" min={1} required value={txForm.quantity} onChange={(e) => setTxForm((p) => ({ ...p, quantity: e.target.value }))} className="field-input" />
            </div>
            <div>
              <label className="field-label">Reference Note</label>
              <input value={txForm.referenceNote} onChange={(e) => setTxForm((p) => ({ ...p, referenceNote: e.target.value }))} className="field-input" />
            </div>
            <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
              <button type="button" onClick={() => setTxItem(null)} className="btn-secondary">Cancel</button>
              <button type="submit" className="btn-primary">Record Transaction</button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  )
}
