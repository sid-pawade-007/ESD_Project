import { Fragment, useCallback, useEffect, useId, useRef, useState } from 'react'

import { getErrorMessage, statusOf } from '../api.js'
import { useResource } from '../useResource.js'
import { Icon, Panel, Status } from './ui.jsx'
import './salary.css'

const currencyFormat = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })
const dateFormat = new Intl.DateTimeFormat('en-IN', {
  day: '2-digit', month: 'short', year: 'numeric', timeZone: 'UTC',
})
const monthFormat = new Intl.DateTimeFormat('en-IN', { month: 'long', timeZone: 'UTC' })
const monthNames = Array.from({ length: 12 }, (_, index) => monthFormat.format(Date.UTC(2024, index, 1)))

const defaultFilters = { year: '', month: '', sort: 'desc' }
const defaultQuery = { sort: 'desc' }

export function formatINR(amount) {
  return currencyFormat.format(amount)
}

export function formatPaymentDate(date) {
  return dateFormat.format(new Date(`${date}T00:00:00Z`))
}

export function formatMonth(month) {
  return monthNames[month - 1]
}

function currentPeriod() {
  const today = new Date()
  return { year: today.getFullYear(), month: today.getMonth() + 1 }
}

export function latestPeriod(payments = []) {
  const date = payments.reduce((latest, payment) => payment.paymentDate > latest ? payment.paymentDate : latest, '')
  if (!date) return currentPeriod()
  const [year, month] = date.split('-').map(Number)
  return { year, month }
}

export function paymentYears(payments = []) {
  const years = [...new Set(payments.map((payment) => Number(payment.paymentDate.slice(0, 4))))]
  return years.length ? years.sort((first, second) => second - first) : [currentPeriod().year]
}

export function usePaymentHistory(loadHistory, enabled = true) {
  const load = useCallback((signal) => loadHistory(defaultQuery, { signal }), [loadHistory])
  return useResource(load, undefined, enabled)
}

function paymentTotal(payments) {
  // Sum the API's two-decimal strings as whole paise.
  const paise = payments.reduce((sum, payment) => sum + BigInt(payment.amount.replace('.', '')), 0n)
  return formatINR(`${paise / 100n}.${String(paise % 100n).padStart(2, '0')}`)
}

export function MonthField({ label = 'Month', value, onChange, optional = false, disabled = false }) {
  return (
    <label className="salary-field">
      <span>{label}</span>
      <select value={value} onChange={(event) => onChange(event.target.value)} required={!optional} disabled={disabled}>
        {optional && <option value="">All months</option>}
        {monthNames.map((month, index) => <option key={month} value={index + 1}>{month}</option>)}
      </select>
    </label>
  )
}

export function YearField({ label = 'Year', value, years, onChange, optional = false, disabled = false }) {
  return (
    <label className="salary-field salary-year-field">
      <span>{label}</span>
      <select value={value} onChange={(event) => onChange(event.target.value)} required={!optional} disabled={disabled}>
        {optional && <option value="">All years</option>}
        {years.map((year) => <option key={year} value={year}>{year}</option>)}
      </select>
    </label>
  )
}

export function SalaryTable({ payments, showDetails = true }) {
  const [expanded, setExpanded] = useState(null)
  const detailsPrefix = useId()

  if (!payments.length) return <Status kind="empty" title="No disbursements found" />

  return (
    <div className="salary-table-scroll" role="region" aria-label="Salary disbursements" tabIndex={0}>
      <table className="salary-table">
        <thead>
          <tr>
            <th scope="col">Payment ID</th>
            <th scope="col">Payment date</th>
            <th scope="col">Description</th>
            <th scope="col" className="salary-table-amount">Amount</th>
            {showDetails && <th scope="col"><span className="sr-only">Details</span></th>}
          </tr>
        </thead>
        <tbody>
          {payments.map((payment) => {
            const isExpanded = expanded === payment.id
            const detailsId = `${detailsPrefix}-${payment.id}`
            return (
              <Fragment key={payment.id}>
                <tr>
                  <th scope="row">{payment.id}</th>
                  <td><time dateTime={payment.paymentDate}>{formatPaymentDate(payment.paymentDate)}</time></td>
                  <td className="salary-table-description">
                    <span>{payment.description || '—'}</span>
                  </td>
                  <td className="salary-table-amount">{formatINR(payment.amount)}</td>
                  {showDetails && (
                    <td className="salary-table-action">
                      <button
                        className="salary-detail-button"
                        type="button"
                        aria-expanded={isExpanded}
                        aria-controls={isExpanded ? detailsId : undefined}
                        aria-label={`${isExpanded ? 'Hide' : 'View'} details for payment ${payment.id}`}
                        onClick={() => setExpanded(isExpanded ? null : payment.id)}
                      >
                        {isExpanded ? 'Hide details' : 'View details'}
                      </button>
                    </td>
                  )}
                </tr>
                {showDetails && isExpanded && (
                  <tr id={detailsId} className="salary-detail-row">
                    <td colSpan={5}>
                      <strong>Payment {payment.id}</strong>
                      <p>{payment.description || 'No description provided.'}</p>
                    </td>
                  </tr>
                )}
              </Fragment>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

export function SalaryHistorySection({ loadHistory, allPayments }) {
  const [draft, setDraft] = useState(defaultFilters)
  const [query, setQuery] = useState(null)
  const load = useCallback((signal, filters) => loadHistory(filters, { signal }), [loadHistory])
  const filtered = useResource(load, query, query !== null)
  const history = query ? filtered : allPayments
  const years = paymentYears(allPayments.data)
  const checking = allPayments.status === 'loading'

  function applyFilters(event) {
    event.preventDefault()
    if (!draft.year && draft.sort === 'desc') {
      setQuery(null)
      return
    }
    setQuery({
      sort: draft.sort,
      ...(draft.year && { year: Number(draft.year) }),
      ...(draft.month && { month: Number(draft.month) }),
    })
  }

  function resetFilters() {
    setDraft(defaultFilters)
    setQuery(null)
  }

  return (
    <Panel title="Disbursements">
      <form className="salary-form" onSubmit={applyFilters}>
        <YearField
          value={draft.year}
          years={years}
          optional
          disabled={checking}
          onChange={(year) => setDraft({ ...draft, year, month: year ? draft.month : '' })}
        />
        <MonthField
          value={draft.month}
          optional
          disabled={checking}
          onChange={(month) => setDraft({ ...draft, month, year: draft.year || (month ? years[0] : '') })}
        />
        <label className="salary-field">
          <span>Sort by date</span>
          <select value={draft.sort} onChange={(event) => setDraft({ ...draft, sort: event.target.value })}>
            <option value="desc">Newest first</option>
            <option value="asc">Oldest first</option>
          </select>
        </label>
        <button className="button button-primary" type="submit">Apply filters</button>
        <button className="button button-secondary" type="button" onClick={resetFilters}>Reset filters</button>
      </form>
      {history.status === 'loading' && <Status kind="loading" title="Loading salary history…" />}
      {history.status === 'error' && (
        <Status kind="error" title="Could not load salary history." onRetry={history.retry}
          message={getErrorMessage(history.error, 'Try loading the history again.')} />
      )}
      {history.data && (
        <>
          <p className="salary-results" role="status">
            {history.data.length} {history.data.length === 1 ? 'transaction' : 'transactions'} · Total {paymentTotal(history.data)}
          </p>
          <SalaryTable payments={history.data} />
        </>
      )}
    </Panel>
  )
}

export function SalarySlipControl({ downloadSlip, period, history, monthCount }) {
  const [selection, setSelection] = useState(null)
  const [pending, setPending] = useState(false)
  const [failure, setFailure] = useState(null)
  const activeDownload = useRef(null)
  const availabilityId = useId()
  useEffect(() => () => activeDownload.current?.abort(), [])
  const current = period ?? selection ?? latestPeriod(history.data)
  const periodKey = `${current.year}-${String(current.month).padStart(2, '0')}`
  const hasPayments = monthCount == null
    ? history.data?.some(({ paymentDate }) => paymentDate.slice(0, 7) === periodKey)
    : monthCount > 0
  const checking = hasPayments == null && history.status === 'loading'
  const disabled = pending || checking || hasPayments === false
  const message = checking ? 'Checking salary payments…' : hasPayments === false
    ? 'No salary slip is available because no payments were recorded for this month.' : ''

  function select(next) {
    setSelection(next)
    setFailure(null)
  }

  async function download(event) {
    event.preventDefault()
    if (disabled || activeDownload.current) return
    const controller = new AbortController()
    activeDownload.current = controller
    setPending(true)
    setFailure(null)
    try {
      await downloadSlip({ year: Number(current.year), month: Number(current.month) }, { signal: controller.signal })
    } catch (error) {
      if (!controller.signal.aborted) {
        setFailure({ periodKey, message: getErrorMessage(error, statusOf(error) === 404
          ? 'No salary slip is available for this month.' : 'Could not download the salary slip. Try again.') })
      }
    } finally {
      activeDownload.current = null
      if (!controller.signal.aborted) setPending(false)
    }
  }

  return (
    <Panel title="Monthly salary slip">
      <form className="salary-form salary-slip-form" onSubmit={download} aria-busy={pending}>
        {period ? (
          <p className="salary-slip-period">{formatMonth(period.month)} {period.year}</p>
        ) : (
          <>
            <MonthField label="Slip month" value={current.month} disabled={pending || checking}
              onChange={(month) => select({ ...current, month })} />
            <YearField label="Slip year" value={current.year} years={paymentYears(history.data)}
              disabled={pending || checking} onChange={(year) => select({ ...current, year })} />
          </>
        )}
        <button className="button button-primary" type="submit" disabled={disabled} aria-describedby={message ? availabilityId : undefined}>
          <Icon name="download" />
          {pending ? 'Downloading…' : 'Download PDF'}
        </button>
      </form>
      {message && <p className="salary-results" id={availabilityId} role="status">{message}</p>}
      {failure?.periodKey === periodKey && <p className="salary-inline-error" role="alert">{failure.message}</p>}
    </Panel>
  )
}
