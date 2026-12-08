import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { AxiosError } from 'axios'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'

import App from './App.jsx'
import { http } from './api.js'

const originalAdapter = http.defaults.adapter
const asha = { employeeId: 'EMP001', firstName: 'Asha', lastName: 'Sample', email: 'asha@example.com', title: 'Coordinator', departmentId: 1, departmentName: 'Academic Services' }
const dev = { employeeId: 'EMP002', firstName: 'Dev', lastName: 'Sample', email: 'dev@example.com', title: 'HR Officer', departmentId: 2, departmentName: 'Human Resources' }
const payment = { id: 4, paymentDate: '2026-11-27', amount: '51250.75', description: 'November disbursement' }
const departments = [{ departmentId: 1, name: 'Academic Services' }, { departmentId: 2, name: 'Human Resources' }]

function open(path, role, handlers = {}) {
  const calls = []
  const defaultHandlers = {
    '/api/auth/me': () => role
      ? [{ employeeId: role === 'ADMIN' ? 'EMP002' : 'EMP001', displayName: role === 'ADMIN' ? 'Dev Sample' : 'Asha Sample', role, csrf: { headerName: 'X-CSRF-TOKEN', token: 'fixture' } }]
      : [{ message: 'Unauthorized' }, 401],
    '/api/auth/logout': () => [null, 204],
    '/api/employee/profile': () => [asha],
    '/api/employee/salary/summary': (request) => [{
      ...request.params, monthCount: 1, monthTotal: '51250.75', yearTotal: '149750.75', latestPayment: payment,
    }],
    '/api/employee/salary/history': () => [[payment]],
    '/api/admin/departments': () => [departments],
    '/api/admin/employees': (request) => [[asha, dev].filter((employee) => {
      const q = request.params?.q?.toLowerCase() || ''
      return (!request.params?.departmentId || employee.departmentId === Number(request.params.departmentId))
        && `${employee.firstName} ${employee.lastName} ${employee.employeeId} ${employee.email}`.toLowerCase().includes(q)
    })],
    '/api/admin/employees/EMP001': () => [asha],
    '/api/admin/employees/EMP001/salary/history': () => [[payment]],
  }

  http.defaults.adapter = async (config) => {
    calls.push(config)
    const handler = handlers[config.url] ?? defaultHandlers[config.url]
    if (!handler) throw new Error(`Unexpected request: ${config.url}`)
    const [data, status = 200, headers = {}] = await handler(config)
    const response = { config, data, status, headers }
    if (status >= 400) throw new AxiosError('Fixture error', 'ERR_BAD_REQUEST', config, null, response)
    return response
  }
  render(<MemoryRouter initialEntries={[path]}><App /></MemoryRouter>)
  return calls
}

afterEach(() => {
  cleanup()
  http.defaults.adapter = originalAdapter
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test('redirects anonymous users to Google sign-in and explains a rejected callback', async () => {
  open('/employee/history', null)
  const signIn = await screen.findByRole('link', { name: 'Continue with Google' })
  expect(signIn.getAttribute('href')).toBe('/oauth2/authorization/google')
  cleanup()
  open('/login?error', null)
  expect((await screen.findByRole('alert')).textContent).toContain('Google sign-in failed')
})

test('recovers from failure to check the session', async () => {
  let attempts = 0
  open('/', 'USER', {
    '/api/auth/me': () => ++attempts === 1 ? [null, 503] : [null, 401],
  })
  expect((await screen.findByRole('alert')).textContent).toContain('Academic ERP is unavailable')
  fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByRole('link', { name: 'Continue with Google' })).toBeDefined()
})

test('starts at the latest payment and applies month and year selections immediately', async () => {
  const calls = open('/', 'USER', {
    '/api/employee/salary/history': () => [[payment, { ...payment, id: 1, paymentDate: '2025-10-30' }]],
  })
  expect(await screen.findByRole('heading', { name: 'Salary overview' })).toBeDefined()
  expect(await screen.findByText('₹1,49,750.75')).toBeDefined()
  const summaryPeriods = () => calls.filter(({ url }) => url.endsWith('/summary')).map(({ params }) => params)
  expect(summaryPeriods()).toEqual([{ year: 2026, month: 11 }])
  const year = screen.getByRole('combobox', { name: 'Year' })
  expect(within(year).getAllByRole('option').map((option) => option.value)).toEqual(['2026', '2025'])
  fireEvent.change(screen.getByLabelText('Month'), { target: { value: '10' } })
  await waitFor(() => expect(summaryPeriods().at(-1)).toEqual({ year: 2026, month: 10 }))
  fireEvent.change(year, { target: { value: '2025' } })
  await waitFor(() => expect(summaryPeriods().at(-1)).toEqual({ year: 2025, month: 10 }))
  expect(await screen.findByText('October 2025', { selector: '.period-caption strong' })).toBeDefined()
  expect(calls.every(({ withCredentials }) => withCredentials)).toBe(true)
  fireEvent.click(screen.getByRole('link', { name: 'My profile' }))
  expect(await screen.findByText('asha@example.com')).toBeDefined()
})

test('filters history, shows row details, resets, and supports empty results', async () => {
  const calls = open('/employee/history', 'USER', {
    '/api/employee/salary/history': (request) => [request.params.month ? [] : [payment]],
  })
  const row = await screen.findByRole('row', { name: /November disbursement/ })
  expect(await screen.findByText('1 transaction · Total ₹51,250.75')).toBeDefined()
  fireEvent.click(within(row).getByRole('button', { name: 'View details for payment 4' }))
  expect(screen.getByRole('button', { name: 'Hide details for payment 4' }).getAttribute('aria-expanded')).toBe('true')
  fireEvent.change(screen.getByLabelText('Month'), { target: { value: '2' } })
  fireEvent.change(screen.getByLabelText('Year'), { target: { value: '2026' } })
  fireEvent.change(screen.getByLabelText('Sort by date'), { target: { value: 'asc' } })
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }))
  expect(await screen.findByText('No disbursements found')).toBeDefined()
  expect(screen.getByText('0 transactions · Total ₹0.00')).toBeDefined()
  expect(calls.at(-1).params).toEqual({ year: 2026, month: 2, sort: 'asc' })
  fireEvent.click(screen.getByRole('button', { name: 'Reset filters' }))
  expect(await screen.findByRole('row', { name: /November disbursement/ })).toBeDefined()
  expect(screen.getByText('1 transaction · Total ₹51,250.75')).toBeDefined()
  expect(calls.find(({ url }) => url.endsWith('/history')).params).toEqual({ sort: 'desc' })
})

test('adds the amounts of the filtered transactions', async () => {
  const filtered = [
    { ...payment, id: 2, amount: '50000.10' },
    { ...payment, id: 3, amount: '75000.20' },
  ]
  open('/employee/history', 'USER', {
    '/api/employee/salary/history': ({ params }) => [params.month ? filtered : [...filtered, {
      ...payment, paymentDate: '2026-10-30',
    }]],
  })
  expect(await screen.findByText('3 transactions · Total ₹1,76,251.05')).toBeDefined()
  fireEvent.change(screen.getByLabelText('Month'), { target: { value: '11' } })
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }))
  expect(await screen.findByText('2 transactions · Total ₹1,25,000.30')).toBeDefined()
})

test('shows no payments and prevents downloading when the overview is empty', async () => {
  const calls = open('/employee', 'USER', {
    '/api/employee/salary/summary': () => [{ monthCount: 0, monthTotal: '0.00', yearTotal: '0.00', latestPayment: null }],
    '/api/employee/salary/history': () => [[]],
  })
  expect(await screen.findByText('No salary payments yet')).toBeDefined()
  expect(screen.getAllByText('₹0.00')).toHaveLength(2)
  expect(await screen.findByText('No disbursements found')).toBeDefined()
  expect(screen.getByText(/no salary slip is available because no payments/i)).toBeDefined()
  const download = screen.getByRole('button', { name: 'Download PDF' })
  expect(download.disabled).toBe(true)
  fireEvent.click(download)
  expect(calls.some(({ url }) => url.endsWith('/slip'))).toBe(false)
})

test('clears an overview API error after switching to a month with no payments', async () => {
  open('/employee', 'USER', {
    '/api/employee/salary/summary': ({ params }) => params.month === 11
      ? [{ message: 'This summary could not be loaded.' }, 400]
      : [{ monthCount: 0, monthTotal: '0.00', yearTotal: '51250.75', latestPayment: payment }],
  })
  expect((await screen.findByRole('alert')).textContent).toContain('This summary could not be loaded.')
  fireEvent.change(screen.getByLabelText('Month'), { target: { value: '2' } })
  expect(await screen.findByText('No payments in February 2026')).toBeDefined()
  expect(screen.queryByRole('alert')).toBeNull()
  expect(screen.getByRole('button', { name: 'Download PDF' }).disabled).toBe(true)
})

test('keeps a non-session error on the page and supports retry', async () => {
  let calls = 0
  open('/employee/history', 'USER', {
    '/api/employee/salary/history': () => ++calls === 1 ? [null, 500] : [[payment]],
  })
  expect((await screen.findByRole('alert')).textContent).toContain('Could not load salary history')
  fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByText('November disbursement')).toBeDefined()
})

test('shows a loading status while history is in flight', async () => {
  let respond
  const response = new Promise((resolve) => { respond = resolve })
  open('/employee/history', 'USER', { '/api/employee/salary/history': () => response })
  expect(await screen.findByText('Loading salary history…')).toBeDefined()
  respond([[payment]])
  expect(await screen.findByRole('row', { name: /November disbursement/ })).toBeDefined()
})

test('discards the session on a protected API 401', async () => {
  open('/employee/history', 'USER', { '/api/employee/salary/history': () => [null, 401] })
  expect((await screen.findByRole('alert')).textContent).toContain('Your session has ended')
  expect(screen.queryByRole('navigation')).toBeNull()
})

test('signs out using the CSRF header from the server session', async () => {
  const calls = open('/employee/profile', 'USER')
  fireEvent.click(await screen.findByRole('button', { name: 'Sign out' }))
  expect(await screen.findByText('You have signed out.')).toBeDefined()
  const logout = calls.find(({ url }) => url === '/api/auth/logout')
  expect(logout.method).toBe('post')
  expect(logout.headers.get('X-CSRF-TOKEN')).toBe('fixture')
})

test('moves focus to the destination when closing mobile navigation', async () => {
  open('/employee/profile', 'USER')
  await screen.findByRole('heading', { name: 'My profile' })
  const menu = screen.getByRole('button', { name: 'Menu' })
  fireEvent.click(menu)
  expect(menu.getAttribute('aria-expanded')).toBe('true')
  const historyLink = screen.getByRole('link', { name: 'Salary history' })
  historyLink.focus()
  fireEvent.click(historyLink)
  await screen.findByRole('heading', { name: 'Salary history' })
  expect(menu.getAttribute('aria-expanded')).toBe('false')
  expect(document.activeElement).toBe(screen.getByRole('main'))
})

test.each([['USER', '/admin/employees'], ['ADMIN', '/employee/history']])('shows access denied for %s at %s', async (role, url) => {
  const calls = open(url, role)
  expect(await screen.findByRole('heading', { name: 'Access denied' })).toBeDefined()
  expect(calls.map(({ url: requestUrl }) => requestUrl)).toEqual(['/api/auth/me'])
})

test('searches and filters the administrator directory and opens an employee record', async () => {
  const calls = open('/', 'ADMIN')
  fireEvent.click(await screen.findByRole('link', { name: 'Browse employees' }))
  const table = await screen.findByRole('table', { name: 'Employees' })
  expect(within(table).getByRole('link', { name: 'Dev Sample' })).toBeDefined()
  fireEvent.change(screen.getByLabelText('Search employees'), { target: { value: 'asha@example.com' } })
  fireEvent.change(await screen.findByLabelText('Department'), { target: { value: '1' } })
  fireEvent.click(screen.getByRole('button', { name: 'Search' }))
  await waitFor(() => expect(calls.at(-1).params).toEqual({ q: 'asha@example.com', departmentId: '1' }))
  expect(screen.queryByRole('link', { name: 'Dev Sample' })).toBeNull()
  fireEvent.click(await screen.findByRole('link', { name: 'Asha Sample' }))
  expect(await screen.findByRole('heading', { name: 'Asha Sample' })).toBeDefined()
  expect(await screen.findByText('November disbursement')).toBeDefined()
  expect(screen.getByRole('link', { name: 'Back to employees' }).getAttribute('href')).toContain('departmentId=1')
})

test('offers a filter reset when administrator search returns no employees', async () => {
  open('/admin/employees?q=no-match', 'ADMIN')
  expect(await screen.findByText('No employees match your search.')).toBeDefined()
  fireEvent.click(screen.getByRole('button', { name: 'Clear filters' }))
  expect(await screen.findByRole('link', { name: 'Asha Sample' })).toBeDefined()
})

test.each([
  ['USER', '/employee/history', '/api/employee/salary/slip'],
  ['ADMIN', '/admin/employees/EMP001', '/api/admin/employees/EMP001/salary/slip'],
])('downloads an authorized PDF for %s with the server filename', async (role, route, endpoint) => {
  const createObjectURL = vi.fn(() => 'blob:test-slip')
  vi.stubGlobal('URL', Object.assign(class extends globalThis.URL {}, { createObjectURL, revokeObjectURL: vi.fn() }))
  let filename
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function () { filename = this.download })
  const calls = open(route, role, {
    [endpoint]: () => [new Blob(['%PDF'], { type: 'application/pdf' }), 200, {
      'content-type': 'application/pdf',
      'content-disposition': 'attachment; filename="Salary_Slip_EMP001_2026_11.pdf"',
    }],
  })
  const button = await screen.findByRole('button', { name: 'Download PDF' })
  await waitFor(() => expect(button.disabled).toBe(false))
  expect(screen.getByLabelText('Slip month').value).toBe('11')
  expect(screen.getByLabelText('Slip year').value).toBe('2026')
  fireEvent.click(button)
  await waitFor(() => expect(filename).toBe('Salary_Slip_EMP001_2026_11.pdf'))
  const download = calls.find(({ url }) => url === endpoint)
  expect(download.params).toEqual({ month: 11, year: 2026 })
  expect(download.responseType).toBe('blob')
  expect(createObjectURL).toHaveBeenCalledOnce()
})

test('cancels an in-flight PDF download when the employee signs out', async () => {
  const createObjectURL = vi.fn(() => 'blob:test-slip')
  vi.stubGlobal('URL', Object.assign(class extends globalThis.URL {}, { createObjectURL }))
  let completeSlip
  const response = new Promise((resolve) => { completeSlip = resolve })
  const calls = open('/employee/history', 'USER', { '/api/employee/salary/slip': () => response })
  const button = await screen.findByRole('button', { name: 'Download PDF' })
  await waitFor(() => expect(button.disabled).toBe(false))
  fireEvent.click(button)
  const download = calls.find(({ url }) => url === '/api/employee/salary/slip')
  expect(download.signal.aborted).toBe(false)

  fireEvent.click(screen.getByRole('button', { name: 'Sign out' }))
  await screen.findByText('You have signed out.')
  expect(download.signal.aborted).toBe(true)
  await act(async () => {
    completeSlip([new Blob(['%PDF'], { type: 'application/pdf' })])
    await response
  })
  expect(createObjectURL).not.toHaveBeenCalled()
})

test('shows the backend slip error and clears it when the selected month changes', async () => {
  const error = new Blob(['{"message":"No salary slip is available for this month."}'], { type: 'application/json' })
  const calls = open('/employee/history', 'USER', { '/api/employee/salary/slip': () => [error, 404] })
  const button = await screen.findByRole('button', { name: 'Download PDF' })
  await waitFor(() => expect(button.disabled).toBe(false))
  fireEvent.click(button)
  expect((await screen.findByRole('alert')).textContent).toContain('No salary slip is available for this month.')
  fireEvent.change(screen.getByLabelText('Slip month'), { target: { value: '2' } })
  expect(screen.queryByRole('alert')).toBeNull()
  expect(button.disabled).toBe(true)
  expect(screen.getByText(/no salary slip is available because no payments/i)).toBeDefined()
  fireEvent.click(button)
  expect(calls.filter(({ url }) => url.endsWith('/slip'))).toHaveLength(1)
})

test('checks the selected employee’s actual payment years and months for an admin download', async () => {
  open('/admin/employees/EMP001', 'ADMIN', {
    '/api/admin/employees/EMP001/salary/history': () => [[payment, { ...payment, id: 1, paymentDate: '2024-10-30' }]],
  })
  const button = await screen.findByRole('button', { name: 'Download PDF' })
  await waitFor(() => expect(button.disabled).toBe(false))
  fireEvent.change(screen.getByLabelText('Slip year'), { target: { value: '2024' } })
  expect(button.disabled).toBe(true)
  fireEvent.change(screen.getByLabelText('Slip month'), { target: { value: '10' } })
  expect(button.disabled).toBe(false)
})
