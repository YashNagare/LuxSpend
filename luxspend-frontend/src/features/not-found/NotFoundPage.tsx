import { Link } from 'react-router-dom'

export function NotFoundPage() {
  return (
    <section className="foundation-card" aria-labelledby="not-found-heading">
      <p className="eyebrow">404</p>
      <h1 id="not-found-heading">Page not found</h1>
      <Link className="text-link" to="/">
        Return to the foundation page
      </Link>
    </section>
  )
}
