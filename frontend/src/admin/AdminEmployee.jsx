import { useCallback } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { api, getErrorMessage } from '../api.js'
import { SalaryHistorySection, SalarySlipControl, usePaymentHistory } from '../components/salary.jsx'
import { Avatar, Icon, PageHeading, Panel, ProfileDetails, Status } from '../components/ui.jsx'
import { useResource } from '../useResource.js'
import './admin.css'

export function AdminEmployee() {
  const { employeeId } = useParams()
  const { search } = useLocation()

  return <SelectedEmployee key={employeeId} employeeId={employeeId} directorySearch={search} />
}

function SelectedEmployee({ employeeId, directorySearch }) {
  const loadProfile = useCallback((signal) => api.adminProfile(employeeId, { signal }), [employeeId])
  const loadHistory = useCallback((filters, options) => api.adminHistory(employeeId, filters, options), [employeeId])
  const downloadSlip = useCallback((period, options) => api.adminSlip(employeeId, period, options), [employeeId])
  const profile = useResource(loadProfile)
  const payments = usePaymentHistory(loadHistory, profile.status === 'success')
  const employee = profile.data

  return (
    <>
      <Link className="admin-back-link" to={`/admin/employees${directorySearch}`}>
        <Icon name="arrow-left" size={17} /> Back to employees
      </Link>
      <PageHeading title={employee ? `${employee.firstName} ${employee.lastName}` : 'Employee record'} />
      {profile.status === 'loading' && <Status kind="loading" title="Loading employee profile" />}
      {profile.status === 'error' && (
        <Status
          kind="error"
          title="Employee profile unavailable"
          message={getErrorMessage(profile.error, 'Try loading the employee profile again.')}
          onRetry={profile.retry}
        />
      )}
      {profile.status === 'success' && (
        <>
          <div className="admin-record-overview">
            <Panel title="Employee profile" className="admin-profile-panel">
              <div className="admin-profile-content">
                <Avatar name={`${employee.firstName} ${employee.lastName}`} size="large" />
                <ProfileDetails employee={employee} />
              </div>
            </Panel>
            <SalarySlipControl downloadSlip={downloadSlip} history={payments} />
          </div>
          <SalaryHistorySection loadHistory={loadHistory} allPayments={payments} />
        </>
      )}
    </>
  )
}
