import { useEffect, useRef, useState } from 'react'
import { Link, Navigate, NavLink, Outlet, Route, Routes, useLocation, useSearchParams } from 'react-router'
import { api, getErrorMessage, onUnauthorized, statusOf } from './api.js'
import { useResource } from './useResource.js'
import { Avatar, Brand, Icon, PageHeading, Panel, Status } from './components/ui.jsx'
import { EmployeeDashboard, EmployeeHistory, EmployeeProfile } from './employee.jsx'
import { AdminDashboard } from './admin/AdminDashboard.jsx'
import { EmployeeDirectory } from './admin/EmployeeDirectory.jsx'
import { AdminEmployee } from './admin/AdminEmployee.jsx'

async function loadSession(signal) {
  try {
    return await api.session({ signal })
  } catch (error) {
    if (statusOf(error) === 401) return null
    throw error
  }
}

export default function App() {
  const session = useResource(loadSession)
  const [signInReason, setSignInReason] = useState(null)
  useEffect(() => onUnauthorized(() => setSignInReason((reason) => reason ?? 'expired')), [])

  if (session.status === 'loading') return <SessionStatus title="Checking your session…" kind="loading" />
  if (session.status === 'error') return (
    <SessionStatus title="Academic ERP is unavailable" kind="error" message="Check that the backend is running, then try again." onRetry={session.retry} />
  )
  const account = signInReason ? null : session.data
  if (!account) return (
    <Routes>
      <Route path="/login" element={<Login reason={signInReason} />} />
      <Route path="*" element={<Navigate to="/login" replace />} />
    </Routes>
  )

  const home = account.role === 'ADMIN' ? '/admin' : '/employee'
  return (
    <Routes>
      <Route element={<Workspace account={account} onSignOut={() => setSignInReason('signed-out')} />}>
        <Route index element={<Navigate to={home} replace />} />
        <Route path="/login" element={<Navigate to={home} replace />} />
        <Route element={<RoleRoute account={account} role="USER" />}>
          <Route path="/employee" element={<EmployeeDashboard />} />
          <Route path="/employee/history" element={<EmployeeHistory />} />
          <Route path="/employee/profile" element={<EmployeeProfile />} />
        </Route>
        <Route element={<RoleRoute account={account} role="ADMIN" />}>
          <Route path="/admin" element={<AdminDashboard />} />
          <Route path="/admin/employees" element={<EmployeeDirectory />} />
          <Route path="/admin/employees/:employeeId" element={<AdminEmployee />} />
        </Route>
        <Route path="/access-denied" element={<RouteMessage title="Access denied" message="This page is unavailable for your account role." home={home} />} />
        <Route path="*" element={<RouteMessage title="Page not found" message="The requested page could not be found." home={home} />} />
      </Route>
    </Routes>
  )
}

function RoleRoute({ account, role }) {
  return account.role === role ? <Outlet /> : <Navigate to="/access-denied" replace />
}

function Login({ reason }) {
  const [params] = useSearchParams()
  return (
    <main className="auth-screen">
      <section className="auth-card" aria-labelledby="sign-in-title">
        <Brand />
        <div className="auth-intro">
          <h1 id="sign-in-title">Employee salary portal</h1>
          <p>Sign in with your registered Google account to view salary records and download monthly slips.</p>
        </div>
        {params.has('error') && <p className="form-notice" role="alert">Google sign-in failed. Use the Google account registered for your employee record.</p>}
        {reason === 'expired' && <p className="form-notice" role="alert">Your session has ended. Sign in again to continue.</p>}
        {reason === 'signed-out' && <p className="form-notice" role="status">You have signed out.</p>}
        <a href="/oauth2/authorization/google" className="button button-secondary google-sign-in">
          <span aria-hidden="true" className="google-letter">G</span> Continue with Google <Icon name="arrow-right" size={18} />
        </a>
      </section>
    </main>
  )
}

function SessionStatus(props) {
  return <main className="auth-screen"><section className="auth-card"><Brand /><Status {...props} /></section></main>
}

const employeeLinks = [
  ['/employee', 'Overview', 'dashboard'],
  ['/employee/history', 'Salary history', 'history'],
  ['/employee/profile', 'My profile', 'user'],
]
const adminLinks = [
  ['/admin', 'Overview', 'dashboard'],
  ['/admin/employees', 'Employee directory', 'users'],
]

function Workspace({ account, onSignOut }) {
  const admin = account.role === 'ADMIN'
  const { pathname } = useLocation()
  const content = useRef(null)
  const previousPath = useRef(pathname)
  const [menuPath, setMenuPath] = useState(null)
  const [signingOut, setSigningOut] = useState(false)
  const [logoutError, setLogoutError] = useState('')
  const menuOpen = menuPath === pathname

  useEffect(() => {
    if (previousPath.current !== pathname) {
      previousPath.current = pathname
      content.current?.focus()
    }
  }, [pathname])

  async function signOut() {
    setSigningOut(true)
    setLogoutError('')
    try {
      await api.logout(account.csrf)
      onSignOut()
    } catch (error) {
      if (statusOf(error) !== 401) setLogoutError(getErrorMessage(error, 'Sign-out failed. Try again.'))
    } finally {
      setSigningOut(false)
    }
  }

  return (
    <div className="workspace">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <header className="topbar">
        <button type="button" className="button button-ghost menu-toggle" aria-expanded={menuOpen}
          aria-controls="workspace-navigation" onClick={() => setMenuPath(menuOpen ? null : pathname)}>
          <Icon name="menu" size={19} /> Menu
        </button>
        <span className="topbar-context">Human Resources</span>
        <div className="topbar-account">
          <Avatar name={account.displayName} size="small" />
          <span className="account-name">{account.displayName}</span>
          <button type="button" className="button button-secondary" disabled={signingOut} onClick={signOut}>
            {signingOut ? 'Signing out…' : 'Sign out'}
          </button>
        </div>
      </header>
      <aside className={`sidebar ${menuOpen ? 'sidebar-open' : ''}`}>
        <Brand />
        <p className="workspace-role">{admin ? 'Administrator' : 'Employee'} workspace</p>
        <nav id="workspace-navigation" aria-label="Workspace navigation">
          {(admin ? adminLinks : employeeLinks).map(([to, label, icon], index) => (
            <NavLink key={to} to={to} end={index === 0} onClick={() => {
              if (menuOpen && to === pathname) content.current?.focus()
              setMenuPath(null)
            }}>
              <Icon name={icon} size={19} /> {label}
            </NavLink>
          ))}
        </nav>
      </aside>
      <main ref={content} id="main-content" className="workspace-content" tabIndex={-1}>
        {logoutError && <p className="form-notice" role="alert">{logoutError}</p>}
        <Outlet />
      </main>
    </div>
  )
}

function RouteMessage({ title, message, home }) {
  return (
    <>
      <PageHeading title={title} description={message} />
      <Panel><Link className="button button-primary" to={home}>Back to overview</Link></Panel>
    </>
  )
}
