const symbols = {
  building: '⌂', dashboard: '▦', history: '≡', user: '○', users: '◎',
  download: '↓', search: '⌕', 'arrow-right': '→', 'arrow-left': '←', menu: '☰',
}

export function Icon({ name, size = 20, className = '' }) {
  return <span className={`icon ${className}`} aria-hidden="true" style={{ fontSize: size }}>{symbols[name]}</span>
}

export function Brand() {
  return (
    <div className="brand">
      <span className="brand-mark" aria-hidden="true">A</span>
      <span>Academic ERP</span>
    </div>
  )
}

export function Avatar({ name, size = 'normal' }) {
  const initials = name.trim().split(/\s+/u).slice(0, 2).map((word) => Array.from(word)[0]).join('')
  return <span className={`avatar avatar-${size}`} aria-hidden="true">{initials.toUpperCase()}</span>
}

export function PageHeading({ title, description, action }) {
  return (
    <div className="page-heading">
      <div><h1>{title}</h1>{description && <p>{description}</p>}</div>
      {action}
    </div>
  )
}

export function Panel({ title, description, action, className = '', children }) {
  return (
    <section className={`panel ${className}`}>
      {(title || action) && <div className="panel-heading">
        <div>{title && <h2>{title}</h2>}{description && <p>{description}</p>}</div>
        {action}
      </div>}
      {children}
    </section>
  )
}

export function Status({ kind, title, message, action, onRetry }) {
  return (
    <div className={`status status-${kind}`} role={kind === 'error' ? 'alert' : 'status'}>
      {kind === 'loading' && <span className="loading-dot" aria-hidden="true" />}
      <strong>{title}</strong>
      {message && <p>{message}</p>}
      {onRetry && <button className="button button-secondary" type="button" onClick={onRetry}>Try again</button>}
      {action}
    </div>
  )
}

export function ProfileDetails({ employee }) {
  return (
    <dl className="profile-details">
      <div><dt>Employee ID</dt><dd>{employee.employeeId}</dd></div>
      <div><dt>Department</dt><dd>{employee.departmentName}</dd></div>
      <div><dt>Designation</dt><dd>{employee.title}</dd></div>
      <div><dt>Email</dt><dd>{employee.email}</dd></div>
    </dl>
  )
}
