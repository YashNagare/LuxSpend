import { Component, type ReactNode } from 'react'

interface ApplicationErrorBoundaryProps {
  children: ReactNode
}

interface ApplicationErrorBoundaryState {
  hasError: boolean
}

export class ApplicationErrorBoundary extends Component<
  ApplicationErrorBoundaryProps,
  ApplicationErrorBoundaryState
> {
  state: ApplicationErrorBoundaryState = { hasError: false }

  static getDerivedStateFromError(): ApplicationErrorBoundaryState {
    return { hasError: true }
  }

  render() {
    if (this.state.hasError) {
      return (
        <main className="app-main">
          <section className="page-state" role="alert">
            <h1>LuxSpend could not load this page.</h1>
            <p>Refresh the app to try again.</p>
            <button
              className="secondary-button"
              type="button"
              onClick={() => window.location.reload()}
            >
              Reload app
            </button>
          </section>
        </main>
      )
    }

    return this.props.children
  }
}
