import { useMemo, useState } from 'react'
import { Link } from 'react-router'
import { api, getErrorMessage } from './api.js'
import { useResource } from './useResource.js'
import {
  formatINR, formatMonth, formatPaymentDate, latestPeriod, MonthField, paymentYears,
  SalaryHistorySection, SalarySlipControl, SalaryTable, usePaymentHistory, YearField,
} from './components/salary.jsx'
import { Avatar, Icon, PageHeading, Panel, ProfileDetails, Status } from './components/ui.jsx'

const loadProfile = (signal) => api.employeeProfile({ signal })
const loadSummary = (signal, period) => api.employeeSummary(period, { signal })

export function EmployeeDashboard() {
  const [selection, setSelection] = useState(null)
  const recent = usePaymentHistory(api.employeeHistory)
  const defaultPeriod = useMemo(() => latestPeriod(recent.data), [recent.data])
  const period = selection ?? defaultPeriod
  const checkingPeriods = recent.status === 'loading'
  const summary = useResource(loadSummary, period, !checkingPeriods)

  const month = `${formatMonth(period.month)} ${period.year}`
  return (
    <>
      <PageHeading title="Salary overview" description="Review your disbursements and download monthly salary slips." />
      <section className="period-panel" aria-label="Salary summary period">
        <div className="period-caption"><span>Summary period</span><strong>{checkingPeriods ? 'Checking payments…' : month}</strong></div>
        {!checkingPeriods && (
          <div className="salary-form">
            <MonthField value={period.month} onChange={(month) => setSelection({ ...period, month: Number(month) })} />
            <YearField value={period.year} years={paymentYears(recent.data)}
              onChange={(year) => setSelection({ ...period, year: Number(year) })} />
          </div>
        )}
      </section>

      {summary.status === 'loading' && <Status kind="loading" title="Loading salary summary…" />}
      {summary.status === 'error' && (
        <Status kind="error" title="Salary summary unavailable" onRetry={summary.retry}
          message={getErrorMessage(summary.error, 'Try loading the selected period again.')} />
      )}
      {summary.status === 'success' && (
        <div className="summary-grid" aria-label="Salary summary">
          <SummaryCard label="Monthly total" amount={summary.data.monthTotal} icon="dashboard"
            detail={summary.data.monthCount
              ? `${summary.data.monthCount} ${summary.data.monthCount === 1 ? 'disbursement' : 'disbursements'} in ${month}`
              : `No payments in ${month}`} />
          <SummaryCard label="Annual total" amount={summary.data.yearTotal} icon="history"
            detail={`Calendar year ${period.year}`} />
          <SummaryCard label="Latest payment" amount={summary.data.latestPayment?.amount} icon="download"
            detail={summary.data.latestPayment
              ? formatPaymentDate(summary.data.latestPayment.paymentDate)
              : 'No salary payments yet'} />
        </div>
      )}
      <div className="overview-grid">
        <Panel title="Recent disbursements" action={<Link className="button button-ghost" to="/employee/history">View history <Icon name="arrow-right" size={16} /></Link>}>
          {recent.status === 'loading' && <Status kind="loading" title="Loading recent payments…" />}
          {recent.status === 'error' && <Status kind="error" title="Recent payments unavailable" onRetry={recent.retry} />}
          {recent.status === 'success' && <SalaryTable payments={recent.data.slice(0, 5)} showDetails={false} />}
        </Panel>
        <SalarySlipControl key={month} downloadSlip={api.employeeSlip} period={period}
          history={recent} monthCount={summary.data?.monthCount} />
      </div>
    </>
  )
}

function SummaryCard({ label, amount, detail, icon }) {
  return (
    <section className="summary-card">
      <div className="summary-label"><h2>{label}</h2><Icon name={icon} size={18} /></div>
      <p className="summary-amount">{amount == null ? '—' : formatINR(amount)}</p>
      <p className="summary-detail">{detail}</p>
    </section>
  )
}

export function EmployeeHistory() {
  const payments = usePaymentHistory(api.employeeHistory)
  return (
    <>
      <PageHeading title="Salary history" description="Filter your salary disbursements by calendar period." />
      <SalaryHistorySection loadHistory={api.employeeHistory} allPayments={payments} />
      <SalarySlipControl downloadSlip={api.employeeSlip} history={payments} />
    </>
  )
}

export function EmployeeProfile() {
  const profile = useResource(loadProfile)
  const employee = profile.data
  return (
    <>
      <PageHeading title="My profile" description="Your employment details in Academic ERP." />
      {profile.status === 'loading' && <Status kind="loading" title="Loading your profile…" />}
      {profile.status === 'error' && <Status kind="error" title="Profile unavailable" onRetry={profile.retry} />}
      {employee && (
        <Panel className="employee-profile">
          <div className="profile-identity">
            <Avatar name={`${employee.firstName} ${employee.lastName}`} size="large" />
            <h2>{employee.firstName} {employee.lastName}</h2>
          </div>
          <ProfileDetails employee={employee} />
        </Panel>
      )}
    </>
  )
}
