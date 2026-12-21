import api from './api'

export const authApi = {
  login: (payload) => api.post('/api/auth/login', payload).then((r) => r.data.data),
  register: (payload) => api.post('/api/auth/register', payload).then((r) => r.data.data),
  logout: () => api.post('/api/auth/logout'),
  me: () => api.get('/api/auth/me').then((r) => r.data.data),
}

export const usersApi = {
  list: (params) => api.get('/api/users', { params }).then((r) => r.data.data),
  create: (payload) => api.post('/api/users', payload).then((r) => r.data.data),
  update: (id, payload) => api.put(`/api/users/${id}`, payload).then((r) => r.data.data),
  updateStatus: (id, status) => api.patch(`/api/users/${id}/status`, { status }).then((r) => r.data.data),
  getMe: () => api.get('/api/users/me').then((r) => r.data.data),
  updateMe: (payload) => api.put('/api/users/me', payload).then((r) => r.data.data),
  changePassword: (payload) => api.patch('/api/users/me/password', payload).then((r) => r.data),
}

export const patientsApi = {
  list: (params) => api.get('/api/patients', { params }).then((r) => r.data.data),
  getById: (id) => api.get(`/api/patients/${id}`).then((r) => r.data.data),
  create: (payload) => api.post('/api/patients', payload).then((r) => r.data.data),
  update: (id, payload) => api.put(`/api/patients/${id}`, payload).then((r) => r.data.data),
  getMe: () => api.get('/api/patients/me').then((r) => r.data.data),
  updateMe: (payload) => api.put('/api/patients/me', payload).then((r) => r.data.data),
}

export const departmentsApi = {
  list: (includeInactive = false) =>
    api.get('/api/departments', { params: { includeInactive } }).then((r) => r.data.data),
  create: (payload) => api.post('/api/departments', payload).then((r) => r.data.data),
  update: (id, payload) => api.put(`/api/departments/${id}`, payload).then((r) => r.data.data),
}

export const doctorsApi = {
  list: (params) => api.get('/api/doctors', { params }).then((r) => r.data.data),
  getById: (id) => api.get(`/api/doctors/${id}`).then((r) => r.data.data),
  getMe: () => api.get('/api/doctors/me').then((r) => r.data.data),
  updateMe: (payload) => api.put('/api/doctors/me', payload).then((r) => r.data.data),
  create: (payload) => api.post('/api/doctors', payload).then((r) => r.data.data),
  update: (id, payload) => api.put(`/api/doctors/${id}`, payload).then((r) => r.data.data),
  updateAvailability: (id, isAvailable) =>
    api.patch(`/api/doctors/${id}/availability`, { isAvailable }).then((r) => r.data.data),
  getWorkload: (id) => api.get(`/api/doctors/${id}/workload`).then((r) => r.data.data),
}

export const schedulesApi = {
  listByDoctor: (doctorId) => api.get(`/api/doctor-schedules/doctor/${doctorId}`).then((r) => r.data.data),
  create: (payload) => api.post('/api/doctor-schedules', payload).then((r) => r.data.data),
  delete: (id) => api.delete(`/api/doctor-schedules/${id}`),
  listLeaves: (doctorId) => api.get(`/api/doctor-schedules/doctor/${doctorId}/leaves`).then((r) => r.data.data),
  createLeave: (payload) => api.post('/api/doctor-schedules/leaves', payload).then((r) => r.data.data),
  cancelLeave: (leaveId) => api.patch(`/api/doctor-schedules/leaves/${leaveId}/cancel`).then((r) => r.data.data),
  getSlots: (doctorId, date) =>
    api.get(`/api/doctor-schedules/doctor/${doctorId}/slots`, { params: { date } }).then((r) => r.data.data),
}

export const appointmentsApi = {
  list: (params) => api.get('/api/appointments', { params }).then((r) => r.data.data),
  book: (payload) => api.post('/api/appointments/book', payload).then((r) => r.data.data),
  cancel: (id, cancellationReason) =>
    api.patch(`/api/appointments/${id}/cancel`, { cancellationReason }).then((r) => r.data.data),
  updateStatus: (id, status) =>
    api.patch(`/api/appointments/${id}/status`, { status }).then((r) => r.data.data),
}

export const bedsApi = {
  wards: () => api.get('/api/wards').then((r) => r.data.data),
  createWard: (payload) => api.post('/api/wards', payload).then((r) => r.data.data),
  list: (params) => api.get('/api/beds', { params }).then((r) => r.data.data),
  create: (payload) => api.post('/api/beds', payload).then((r) => r.data.data),
  updateStatus: (id, payload) => api.patch(`/api/beds/${id}/status`, payload).then((r) => r.data.data),
  allocate: (payload) => api.post('/api/beds/allocate', payload).then((r) => r.data.data),
  release: (id) => api.post(`/api/beds/${id}/release`).then((r) => r.data.data),
}

export const admissionsApi = {
  list: (params) => api.get('/api/admissions', { params }).then((r) => r.data.data),
  admit: (payload) => api.post('/api/admissions', payload).then((r) => r.data.data),
  discharge: (id, dischargeSummary) =>
    api.post(`/api/admissions/${id}/discharge`, { dischargeSummary }).then((r) => r.data.data),
}

export const diagnosticsApi = {
  staff: (staffType) => api.get('/api/diagnostics/staff', { params: { staffType } }).then((r) => r.data.data),
  listTests: (params) => api.get('/api/diagnostics/tests', { params }).then((r) => r.data.data),
  orderTest: (payload) => api.post('/api/diagnostics/tests', payload).then((r) => r.data.data),
  assign: (id, staffId) => api.patch(`/api/diagnostics/tests/${id}/assign`, { staffId }).then((r) => r.data.data),
  updateStatus: (id, status) =>
    api.patch(`/api/diagnostics/tests/${id}/status`, { status }).then((r) => r.data.data),
  uploadReport: (id, payload) => api.post(`/api/diagnostics/tests/${id}/report`, payload).then((r) => r.data.data),
  getReport: (id) => api.get(`/api/diagnostics/tests/${id}/report`).then((r) => r.data.data),
}

export const equipmentApi = {
  list: (params) => api.get('/api/equipment', { params }).then((r) => r.data.data),
  register: (payload) => api.post('/api/equipment', payload).then((r) => r.data.data),
  updateStatus: (id, payload) => api.patch(`/api/equipment/${id}/status`, payload).then((r) => r.data.data),
  allocate: (id, payload) => api.post(`/api/equipment/${id}/allocate`, payload || {}).then((r) => r.data.data),
  returnEquipment: (id) => api.post(`/api/equipment/${id}/return`).then((r) => r.data.data),
  allocations: (id) => api.get(`/api/equipment/${id}/allocations`).then((r) => r.data.data),
}

export const inventoryApi = {
  list: (params) => api.get('/api/inventory', { params }).then((r) => r.data.data),
  lowStock: () => api.get('/api/inventory/low-stock').then((r) => r.data.data),
  create: (payload) => api.post('/api/inventory', payload).then((r) => r.data.data),
  recordTransaction: (id, payload) =>
    api.post(`/api/inventory/${id}/transactions`, payload).then((r) => r.data.data),
  transactions: (id, params) => api.get(`/api/inventory/${id}/transactions`, { params }).then((r) => r.data.data),
}

export const medicalRecordsApi = {
  list: (params) => api.get('/api/medical-records', { params }).then((r) => r.data.data),
  create: (payload) => api.post('/api/medical-records', payload).then((r) => r.data.data),
  update: (id, payload) => api.put(`/api/medical-records/${id}`, payload).then((r) => r.data.data),
  addPrescription: (id, payload) =>
    api.post(`/api/medical-records/${id}/prescriptions`, payload).then((r) => r.data.data),
}

export const billingApi = {
  list: (params) => api.get('/api/billing', { params }).then((r) => r.data.data),
  create: (payload) => api.post('/api/billing', payload).then((r) => r.data.data),
  addItem: (id, payload) => api.post(`/api/billing/${id}/items`, payload).then((r) => r.data.data),
  recordPayment: (payload) => api.post('/api/payments', payload).then((r) => r.data.data),
  paymentsForBill: (billId) => api.get(`/api/payments/bill/${billId}`).then((r) => r.data.data),
  downloadInvoicePdf: (id) =>
    api.get(`/api/billing/${id}/invoice`, { responseType: 'blob' }).then((r) => r.data),
}

export const notificationsApi = {
  list: (params) => api.get('/api/notifications', { params }).then((r) => r.data.data),
  send: (payload) => api.post('/api/notifications', payload).then((r) => r.data.data),
  markRead: (id) => api.patch(`/api/notifications/${id}/read`).then((r) => r.data.data),
}

export const adminApi = {
  auditLogs: (params) => api.get('/api/audit-logs', { params }).then((r) => r.data.data),
  settings: () => api.get('/api/settings').then((r) => r.data.data),
  upsertSetting: (payload) => api.put('/api/settings', payload).then((r) => r.data.data),
}

export const resourcesApi = {
  allocate: (payload) => api.post('/api/resources/allocate', payload).then((r) => r.data.data),
  recommendBed: (severity, preferredWardId) =>
    api.get('/api/resources/recommend-bed', { params: { severity, preferredWardId } }).then((r) => r.data.data),
  recommendDoctor: (departmentId, date) =>
    api.get('/api/resources/recommend-doctor', { params: { departmentId, date } }).then((r) => r.data.data),
  runAlerts: () => api.post('/api/resources/run-alerts').then((r) => r.data.data),
}
