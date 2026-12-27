import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { HelpPage } from './HelpPage'

describe('HelpPage', () => {
  it('explains current finance behavior and unavailable support tickets', () => {
    render(<HelpPage />)

    expect(screen.getByRole('heading', { name: 'Help & FAQ' })).toBeInTheDocument()
    expect(screen.getByText(/balances are not synchronized with a bank/i)).toBeInTheDocument()
    expect(screen.getByText(/Support ticket submission is not available/i)).toBeInTheDocument()
  })
})
