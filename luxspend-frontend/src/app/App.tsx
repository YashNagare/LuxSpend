import { BrowserRouter } from 'react-router-dom'
import { ApplicationErrorBoundary } from './ApplicationErrorBoundary'
import { AppProviders } from './providers'
import { AppRoutes } from './router'

export default function App() {
  return (
    <AppProviders>
      <BrowserRouter>
        <ApplicationErrorBoundary>
          <AppRoutes />
        </ApplicationErrorBoundary>
      </BrowserRouter>
    </AppProviders>
  )
}
