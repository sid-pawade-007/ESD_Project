import axios from 'axios'

export const http = axios.create({ withCredentials: true, timeout: 15000 })
export const statusOf = (error) => error.response?.status

export function onUnauthorized(listener) {
  const interceptor = http.interceptors.response.use(undefined, (error) => {
    if (statusOf(error) === 401 && error.config?.url !== '/api/auth/me') listener()
    return Promise.reject(error)
  })
  return () => http.interceptors.response.eject(interceptor)
}

export function getErrorMessage(error, fallback) {
  const status = statusOf(error)
  const message = error.response?.data?.message
  if ([400, 404].includes(status) && typeof message === 'string' && message) return message
  if (status === 403) return 'You do not have permission to complete this request.'
  if (status === 401) return 'Your session has ended. Sign in again to continue.'
  return fallback
}

async function get(path, options) {
  return (await http.get(path, options)).data
}

function employeePath(id) {
  return '/api/admin/employees/' + encodeURIComponent(id)
}

async function downloadSlip(path, period, { signal } = {}) {
  let response
  try {
    response = await http.get(path, { params: period, responseType: 'blob', signal })
  } catch (error) {
    const data = error.response?.data
    if (data instanceof Blob && data.type.includes('json')) {
      try {
        error.response.data = JSON.parse(await data.text())
      } catch {
        // Keep the HTTP status for an unreadable error body.
      }
    }
    throw error
  }
  if (signal?.aborted) return
  const type = response.headers['content-type'] || response.data.type
  if (!type?.toLowerCase().startsWith('application/pdf')) {
    throw new Error('The server did not return a PDF.')
  }
  const disposition = response.headers['content-disposition'] ?? ''
  const supplied = /(?:^|;)\s*filename\s*=\s*(?:"([^"]+)"|([^;]+))/i.exec(disposition)
  const filename = (supplied?.[1] ?? supplied?.[2] ?? '').trim()
  const anchor = document.createElement('a')
  const url = URL.createObjectURL(response.data)
  anchor.href = url
  anchor.download = /^[\w.-]+\.pdf$/i.test(filename) ? filename
    : `Salary_Slip_${period.year}_${String(period.month).padStart(2, '0')}.pdf`
  document.body.append(anchor)
  try {
    anchor.click()
  } finally {
    anchor.remove()
    setTimeout(URL.revokeObjectURL.bind(URL, url), 1000)
  }
}

export const api = {
  session: (options) => get('/api/auth/me', options),
  logout: (csrf) => http.post('/api/auth/logout', null, { headers: { [csrf.headerName]: csrf.token } }),
  employeeProfile: (options) => get('/api/employee/profile', options),
  employeeSummary: (params, options) => get('/api/employee/salary/summary', { ...options, params }),
  employeeHistory: (params, options) => get('/api/employee/salary/history', { ...options, params }),
  employeeSlip: (period, options) => downloadSlip('/api/employee/salary/slip', period, options),
  adminDepartments: (options) => get('/api/admin/departments', options),
  adminEmployees: (params, options) => get('/api/admin/employees', { ...options, params }),
  adminProfile: (id, options) => get(employeePath(id), options),
  adminHistory: (id, params, options) => get(employeePath(id) + '/salary/history', { ...options, params }),
  adminSlip: (id, period, options) => downloadSlip(employeePath(id) + '/salary/slip', period, options),
}
