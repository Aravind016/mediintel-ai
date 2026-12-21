import axios from 'axios'

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('mediintel_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    const requestUrl = error.config?.url || ''
    if (status === 401 && !requestUrl.includes('/api/auth/login') && !requestUrl.includes('/api/auth/register')) {
      localStorage.removeItem('mediintel_token')
      localStorage.removeItem('mediintel_user')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  },
)

export function extractErrorMessage(err, fallback = 'Operation failed') {
  const data = err?.response?.data
  if (data?.data && typeof data.data === 'object' && !Array.isArray(data.data)) {
    const fieldMsgs = Object.entries(data.data).map(([k, v]) => `${k}: ${v}`)
    if (fieldMsgs.length > 0) {
      return fieldMsgs.join(' | ')
    }
  }
  return data?.message || err?.message || fallback
}

export default api
