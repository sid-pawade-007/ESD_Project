import { Link } from 'react-router'
import { api, getErrorMessage } from '../api.js'
import { Icon, PageHeading, Panel, Status } from '../components/ui.jsx'
import { useResource } from '../useResource.js'
import './admin.css'

async function loadOverview(signal) {
  const [employees, departments] = await Promise.all([
    api.adminEmployees({}, { signal }),
    api.adminDepartments({ signal }),
  ])

  return { employeeCount: employees.length, departmentCount: departments.length }
}

export function AdminDashboard() {
  const overview = useResource(loadOverview)

  return (
    <>
      <PageHeading title="Administrator dashboard" description="Review employee salary records across departments." />
      <div className="admin-overview">
        <Panel className="admin-overview-feature">
          <span className="admin-feature-icon"><Icon name="users" size={22} /></span>
          <h2>Employee records</h2>
          <p>Find an employee to view their salary history and download monthly slips.</p>
          <Link className="button button-primary" to="/admin/employees">
            Browse employees <Icon name="arrow-right" size={17} />
          </Link>
        </Panel>
        <Panel className="admin-overview-stats">
          {overview.status === 'loading' && <Status kind="loading" title="Loading directory overview" />}
          {overview.status === 'error' && (
            <Status
              kind="error"
              title="Directory overview unavailable"
              message={getErrorMessage(overview.error, 'Try loading the directory overview again.')}
              onRetry={overview.retry}
            />
          )}
          {overview.status === 'success' && (
            <dl className="admin-stat-list">
              <div>
                <dt>Employees</dt>
                <dd>{overview.data.employeeCount}</dd>
              </div>
              <div>
                <dt>Departments</dt>
                <dd>{overview.data.departmentCount}</dd>
              </div>
            </dl>
          )}
        </Panel>
      </div>
    </>
  )
}
