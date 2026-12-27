import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApplicationErrorBoundary } from './ApplicationErrorBoundary'

function FailingComponent(): never {
  throw new Error('render failed')
}

describe('ApplicationErrorBoundary', () => {
  afterEach(() => {
    cleanup()
    vi.restoreAllMocks()
  })

  it('shows a reload fallback when a page fails to render', () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})

    render(
      <ApplicationErrorBoundary>
        <FailingComponent />
      </ApplicationErrorBoundary>,
    )

    expect(screen.getByRole('alert')).toHaveTextContent('LuxSpend could not load this page.')
    expect(screen.getByRole('button', { name: 'Reload app' })).toBeInTheDocument()
  })
})
