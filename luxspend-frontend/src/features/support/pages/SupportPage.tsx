import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { coreApi } from '../../../services/financeApi'
import { getAuthError } from '../../auth/getAuthError'

export function SupportPage() {
  const queryClient = useQueryClient()
  const tickets = useQuery({ queryKey: ['support-tickets'], queryFn: () => coreApi.supportTickets() })
  const [subject, setSubject] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  const create = useMutation({
    mutationFn: coreApi.createSupportTicket,
    onSuccess: async () => {
      setSubject('')
      setMessage('')
      setError('')
      await queryClient.invalidateQueries({ queryKey: ['support-tickets'] })
    },
  })
  const closeTicket = useMutation({
    mutationFn: coreApi.closeSupportTicket,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['support-tickets'] }),
  })

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    try {
      await create.mutateAsync({ subject: subject.trim(), message: message.trim() })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to create support ticket.'))
    }
  }

  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Assistance</p><h1>Support</h1></div>
      </div>
      <div className="two-column">
        <section className="panel">
          <h2>Create a ticket</h2>
          {error && <div className="form-error" role="alert">{error}</div>}
          {create.isSuccess && <div className="form-success" role="status">Support ticket created.</div>}
          <form className="standard-form" onSubmit={submit}>
            <label htmlFor="support-subject">Subject</label>
            <input
              id="support-subject"
              value={subject}
              maxLength={150}
              required
              onChange={(event) => setSubject(event.target.value)}
            />
            <label htmlFor="support-message">Message</label>
            <textarea
              id="support-message"
              value={message}
              maxLength={5000}
              required
              onChange={(event) => setMessage(event.target.value)}
            />
            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={create.isPending || !subject.trim() || !message.trim()}>
                {create.isPending ? 'Submitting...' : 'Submit ticket'}
              </button>
            </div>
          </form>
        </section>

        <section className="panel">
          <h2>Your tickets</h2>
          {tickets.isLoading && <div className="loading-state">Loading tickets...</div>}
          {tickets.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load support tickets.</p>
              <button className="secondary-button" type="button" onClick={() => void tickets.refetch()}>Try again</button>
            </div>
          )}
          {tickets.data?.items.length === 0 && <p className="empty-state">No support tickets yet.</p>}
          <div className="ticket-list">
            {tickets.data?.items.map((ticket) => (
              <article className="ticket-card" key={ticket.id}>
                <div>
                  <span className={`ticket-status ticket-${ticket.status.toLowerCase()}`}>{ticket.status}</span>
                  <strong>{ticket.subject}</strong>
                  <p>{ticket.message}</p>
                </div>
                {ticket.status === 'OPEN' && (
                  <button
                    className="secondary-button"
                    type="button"
                    disabled={closeTicket.isPending}
                    onClick={() => closeTicket.mutate(ticket.id)}
                  >
                    Close ticket
                  </button>
                )}
              </article>
            ))}
          </div>
        </section>
      </div>
    </div>
  )
}
