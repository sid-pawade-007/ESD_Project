import { useCallback, useEffect, useId, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, getErrorMessage } from '../api.js'
import { Avatar, Icon, PageHeading, Panel, Status } from '../components/ui.jsx'
import { useResource } from '../useResource.js'
import './admin.css'

function loadDepartments(signal) {
  return api.adminDepartments({ signal })
}

export function EmployeeDirectory() {
  const searchId = useId()
  const [params, setParams] = useSearchParams()
  const query = params.get('q') ?? ''
  const departmentId = params.get('departmentId') ?? ''
  const [search, setSearch] = useState(query)
  const [department, setDepartment] = useState(departmentId)
  const departments = useResource(loadDepartments)
  const loadEmployees = useCallback((signal) => api.adminEmployees({
    q: query || undefined,
    departmentId: departmentId || undefined,
  }, { signal }), [query, departmentId])
  const employees = useResource(loadEmployees)

  useEffect(() => setSearch(query), [query])
  useEffect(() => setDepartment(departmentId), [departmentId])

  function applyFilters(event) {
    event.preventDefault()
    const next = new URLSearchParams()
    if (search.trim()) next.set('q', search.trim())
    if (department) next.set('departmentId', department)
    setParams(next)
  }

  function resetFilters() {
    setSearch('')
    setDepartment('')
    setParams({})
  }

  const activeFilters = params.toString()
  const directorySearch = activeFilters ? `?${activeFilters}` : ''
  const departmentOptions = departments.data ?? []
  const unknownDepartment = department && departments.status === 'success'
    && !departmentOptions.some((option) => String(option.departmentId) === department)

  return (
    <>
      <PageHeading title="Employee directory" description="Search by name, employee ID, or email." />
      <Panel className="admin-directory">
        <form className="admin-directory-filters" onSubmit={applyFilters}>
          <div className="field">
            <label htmlFor={searchId}>Search employees</label>
            <div className="admin-search-input">
              <Icon name="search" size={18} />
              <input
                id={searchId}
                type="search"
                name="q"
                maxLength={254}
                placeholder="Name, ID, or email"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
              />
            </div>
          </div>
          <label className="field">
            <span>Department</span>
            <select
              name="departmentId"
              value={department}
              disabled={departments.status !== 'success'}
              onChange={(event) => setDepartment(event.target.value)}
            >
              <option value="">{departments.status === 'loading' ? 'Loading departments…' : 'All departments'}</option>
              {unknownDepartment && <option value={department}>Department {department}</option>}
              {departmentOptions.map((option) => (
                <option key={option.departmentId} value={option.departmentId}>{option.name}</option>
              ))}
            </select>
          </label>
          <div className="admin-filter-actions">
            <button className="button button-primary" type="submit">Search</button>
            <button className="button button-secondary" type="button" onClick={resetFilters}>Reset</button>
          </div>
        </form>
        {departments.status === 'error' && (
          <Status
            kind="error"
            title="Departments unavailable"
            message={getErrorMessage(departments.error, 'You can still search by name, ID, or email.')}
            onRetry={departments.retry}
          />
        )}
        <DirectoryResults employees={employees} search={directorySearch} onReset={resetFilters} />
      </Panel>
    </>
  )
}

function DirectoryResults({ employees, search, onReset }) {
  if (employees.status === 'loading') {
    return <Status kind="loading" title="Loading employees" />
  }
  if (employees.status === 'error') {
    return (
      <Status
        kind="error"
        title="Employee directory unavailable"
        message={getErrorMessage(employees.error, 'Try loading the directory again.')}
        onRetry={employees.retry}
      />
    )
  }

  const count = employees.data.length
  if (count === 0) {
    return (
      <Status
        kind="empty"
        title={search ? 'No employees match your search.' : 'No employees are registered.'}
        action={search && (
          <button className="button button-secondary" type="button" onClick={onReset}>Clear filters</button>
        )}
      />
    )
  }

  return (
    <>
      <p className="admin-result-count" role="status">{count} {count === 1 ? 'employee' : 'employees'}</p>
      <div className="table-scroll" tabIndex={0} role="region" aria-label="Employee results">
        <table className="data-table admin-directory-table" aria-label="Employees">
          <thead>
            <tr>
              <th scope="col">Employee</th>
              <th scope="col">Department</th>
              <th scope="col">Email</th>
            </tr>
          </thead>
          <tbody>
            {employees.data.map((employee) => (
              <tr key={employee.employeeId}>
                <td>
                  <div className="admin-table-employee">
                    <Avatar name={`${employee.firstName} ${employee.lastName}`} size="small" />
                    <div>
                      <Link
                        className="admin-record-link"
                        to={`/admin/employees/${encodeURIComponent(employee.employeeId)}${search}`}
                      >
                        {employee.firstName} {employee.lastName} <Icon name="arrow-right" size={15} />
                      </Link>
                      <span className="admin-employee-meta">{employee.employeeId} · {employee.title}</span>
                    </div>
                  </div>
                </td>
                <td>{employee.departmentName}</td>
                <td>{employee.email}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  )
}
