import { useAuth } from '../auth/authState'

export function HomePage() {
  const { user } = useAuth()

  return (
    <section className="foundation-card" aria-labelledby="foundation-heading">
      <p className="eyebrow">Phase 1</p>
      <h1 id="foundation-heading">
        Welcome{user?.displayName ? `, ${user.displayName}` : ''}
      </h1>
      <p>
        The React shell, routing, server-state provider, and API client are
        configured. Authentication and finance modules will be implemented in
        later phases.
      </p>
      <dl className="foundation-list">
        <div>
          <dt>Frontend</dt>
          <dd>React + TypeScript</dd>
        </div>
        <div>
          <dt>API</dt>
          <dd>/api/v1</dd>
        </div>
        <div>
          <dt>Timezone</dt>
          <dd>Asia/Kolkata</dd>
        </div>
      </dl>
    </section>
  )
}
