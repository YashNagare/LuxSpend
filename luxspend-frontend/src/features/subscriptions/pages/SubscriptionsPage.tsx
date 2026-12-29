import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { getAuthError } from '../../auth/getAuthError'
import {
  coreApi,
  type BillPaymentInput,
  type SubscriptionInput,
} from '../../../services/financeApi'
import { formatDate, formatMoney } from '../../../utils/money'
import type {
  Bill,
  BillingFrequency,
  Category,
  Subscription,
  SubscriptionStatus,
} from '../../../types/finance'

interface SubscriptionFormValues {
  name: string
  amount: string
  frequency: BillingFrequency
  startDate: string
  firstDueDate: string
}

interface PaymentFormValues {
  accountId: string
  categoryId: string
  amount: string
  paymentDate: string
  paymentMode: '' | 'CASH' | 'UPI' | 'CARD' | 'BANK_TRANSFER' | 'OTHER'
}

const frequencies: Array<{ value: BillingFrequency; label: string }> = [
  { value: 'DAILY', label: 'Daily' },
  { value: 'WEEKLY', label: 'Weekly' },
  { value: 'MONTHLY', label: 'Monthly' },
  { value: 'QUARTERLY', label: 'Quarterly' },
  { value: 'HALF_YEARLY', label: 'Half-yearly' },
  { value: 'YEARLY', label: 'Yearly' },
]

function getFinancialDate() {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(new Date())
  const part = (type: string) => parts.find((item) => item.type === type)?.value ?? ''
  return `${part('year')}-${part('month')}-${part('day')}`
}

function positiveAmount(value: string) {
  return /^\d+(\.\d{1,2})?$/.test(value) && Number(value) > 0
    ? true
    : 'Enter a positive amount with up to 2 decimal places'
}

function isPayable(status: Bill['status']) {
  return status !== 'PAID'
}

export function SubscriptionsPage() {
  const queryClient = useQueryClient()
  const today = getFinancialDate()
  const [includeArchived, setIncludeArchived] = useState(false)
  const [subscriptionPage, setSubscriptionPage] = useState(0)
  const [billPage, setBillPage] = useState(0)
  const [editing, setEditing] = useState<Subscription | null>(null)
  const [selectedBill, setSelectedBill] = useState<Bill | null>(null)
  const [error, setError] = useState('')
  const [paymentNotice, setPaymentNotice] = useState('')
  const subscriptionsQuery = useQuery({
    queryKey: ['subscriptions', includeArchived, subscriptionPage],
    queryFn: () => coreApi.subscriptions(includeArchived, subscriptionPage),
  })
  const billsQuery = useQuery({
    queryKey: ['bills', billPage],
    queryFn: () => coreApi.bills(billPage),
  })
  const accountsQuery = useQuery({
    queryKey: ['accounts'],
    queryFn: () => coreApi.accounts(false),
  })
  const categoriesQuery = useQuery({
    queryKey: ['categories'],
    queryFn: () => coreApi.categories(false),
  })
  const expenseCategories = (categoriesQuery.data ?? []).filter(
    (category: Category) => category.type === 'EXPENSE',
  )
  const subscriptionForm = useForm<SubscriptionFormValues>({
    defaultValues: {
      name: '',
      amount: '',
      frequency: 'MONTHLY',
      startDate: today,
      firstDueDate: today,
    },
  })
  const paymentForm = useForm<PaymentFormValues>({
    defaultValues: {
      accountId: '',
      categoryId: '',
      amount: '',
      paymentDate: today,
      paymentMode: '',
    },
  })
  const startDate = subscriptionForm.watch('startDate')

  const refreshBillingData = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['subscriptions'] }),
      queryClient.invalidateQueries({ queryKey: ['bills'] }),
      queryClient.invalidateQueries({ queryKey: ['transactions'] }),
      queryClient.invalidateQueries({ queryKey: ['accounts'] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard'] }),
    ])
  }
  const saveSubscription = useMutation({
    mutationFn: (input: SubscriptionInput) =>
      editing
        ? coreApi.updateSubscription(editing.id, input)
        : coreApi.createSubscription(input),
    onSuccess: async () => {
      await refreshBillingData()
      setEditing(null)
      subscriptionForm.reset({
        name: '',
        amount: '',
        frequency: 'MONTHLY',
        startDate: today,
        firstDueDate: today,
      })
    },
  })
  const changeStatus = useMutation({
    mutationFn: ({ id, status }: { id: string; status: SubscriptionStatus }) =>
      coreApi.changeSubscriptionStatus(id, status),
    onSuccess: refreshBillingData,
  })
  const archiveSubscription = useMutation({
    mutationFn: coreApi.archiveSubscription,
    onSuccess: refreshBillingData,
  })
  const payBill = useMutation({
    mutationFn: ({ id, input }: { id: string; input: BillPaymentInput }) =>
      coreApi.payBill(id, input),
    onSuccess: async (response) => {
      setSelectedBill(response.bill)
      setPaymentNotice(
        response.created
          ? 'Bill paid and linked expense recorded.'
          : 'This bill was already paid; the existing payment was returned.',
      )
      await refreshBillingData()
    },
  })
  const archiveBill = useMutation({
    mutationFn: coreApi.archiveBill,
    onSuccess: refreshBillingData,
  })

  const submitSubscription = async (values: SubscriptionFormValues) => {
    setError('')
    const input: SubscriptionInput = {
      name: values.name.trim(),
      amount: values.amount,
      frequency: values.frequency,
      startDate: values.startDate,
      firstDueDate: values.firstDueDate,
    }
    try {
      await saveSubscription.mutateAsync(input)
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save the subscription.'))
    }
  }

  const selectBill = (bill: Bill) => {
    setSelectedBill(bill)
    setError('')
    setPaymentNotice('')
    paymentForm.reset({
      accountId: '',
      categoryId: '',
      amount: '',
      paymentDate: today,
      paymentMode: '',
    })
  }

  const submitPayment = async (values: PaymentFormValues) => {
    if (!selectedBill) return
    setError('')
    setPaymentNotice('')
    const input: BillPaymentInput = {
      accountId: values.accountId,
      categoryId: values.categoryId,
      amount: values.amount || undefined,
      paymentDate: values.paymentDate || undefined,
      paymentMode: values.paymentMode || undefined,
    }
    try {
      await payBill.mutateAsync({ id: selectedBill.id, input })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to pay the bill.'))
    }
  }

  const subscriptions = subscriptionsQuery.data
  const bills = billsQuery.data
  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Finance</p><h1>Subscriptions &amp; bills</h1></div>
        <button
          className="secondary-button"
          type="button"
          aria-pressed={includeArchived}
          onClick={() => {
            setIncludeArchived((current) => !current)
            setSubscriptionPage(0)
          }}
        >
          {includeArchived ? 'Hide archived' : 'Include archived'}
        </button>
      </div>
      <p className="page-description">
        Track recurring commitments and due occurrences. Paying a bill records
        its expense and account debit together through the backend.
      </p>
      {error && <div className="form-error" role="alert">{error}</div>}
      {paymentNotice && <div className="form-success" role="status">{paymentNotice}</div>}

      <div className="two-column">
        <section className="panel">
          <h2>{editing ? 'Edit subscription' : 'Add subscription'}</h2>
          <form className="standard-form" onSubmit={subscriptionForm.handleSubmit(submitSubscription)} noValidate>
            <label htmlFor="subscription-name">Name</label>
            <input
              id="subscription-name"
              maxLength={150}
              aria-invalid={Boolean(subscriptionForm.formState.errors.name)}
              {...subscriptionForm.register('name', {
                required: 'Name is required',
                maxLength: { value: 150, message: 'Name must be 150 characters or fewer' },
              })}
            />
            {subscriptionForm.formState.errors.name && <span className="field-error">{subscriptionForm.formState.errors.name.message}</span>}

            <label htmlFor="subscription-amount">Expected amount (INR)</label>
            <input
              id="subscription-amount"
              inputMode="decimal"
              aria-invalid={Boolean(subscriptionForm.formState.errors.amount)}
              {...subscriptionForm.register('amount', {
                required: 'Amount is required',
                validate: positiveAmount,
              })}
            />
            {subscriptionForm.formState.errors.amount && <span className="field-error">{subscriptionForm.formState.errors.amount.message}</span>}

            <label htmlFor="subscription-frequency">Frequency</label>
            <select id="subscription-frequency" {...subscriptionForm.register('frequency', { required: true })}>
              {frequencies.map((frequency) => <option key={frequency.value} value={frequency.value}>{frequency.label}</option>)}
            </select>

            <label htmlFor="subscription-start-date">Start date</label>
            <input id="subscription-start-date" type="date" {...subscriptionForm.register('startDate', { required: 'Start date is required' })} />
            {subscriptionForm.formState.errors.startDate && <span className="field-error">{subscriptionForm.formState.errors.startDate.message}</span>}

            <label htmlFor="subscription-first-due">First due date</label>
            <input
              id="subscription-first-due"
              type="date"
              min={startDate}
              {...subscriptionForm.register('firstDueDate', {
                required: 'First due date is required',
                validate: (value) => value >= subscriptionForm.getValues('startDate') || 'First due date cannot precede the start date',
              })}
            />
            {subscriptionForm.formState.errors.firstDueDate && <span className="field-error">{subscriptionForm.formState.errors.firstDueDate.message}</span>}

            <div className="form-actions">
              <button className="primary-button" type="submit" disabled={subscriptionForm.formState.isSubmitting || saveSubscription.isPending}>
                {saveSubscription.isPending ? 'Saving...' : editing ? 'Save subscription' : 'Add subscription'}
              </button>
              {editing && <button type="button" className="secondary-button" onClick={() => {
                setEditing(null)
                subscriptionForm.reset()
              }}>Cancel</button>}
            </div>
          </form>
        </section>

        <section className="panel">
          <h2>{includeArchived ? 'Subscriptions' : 'Active subscriptions'}</h2>
          {subscriptionsQuery.isLoading && <div className="loading-state">Loading subscriptions...</div>}
          {subscriptionsQuery.isError && (
            <div className="page-state" role="alert">
              <p>Unable to load subscriptions.</p>
              <button type="button" className="secondary-button" onClick={() => void subscriptionsQuery.refetch()}>Try again</button>
            </div>
          )}
          {subscriptions?.items.length === 0 && <p className="empty-state">No subscriptions yet.</p>}
          <div className="record-list">
            {subscriptions?.items.map((subscription) => (
              <article className="subscription-row" key={subscription.id}>
                <div className="subscription-summary">
                  <div><strong>{subscription.name}</strong><span>{frequencies.find((item) => item.value === subscription.frequency)?.label} · {formatMoney(subscription.amount)}</span></div>
                  <div><small className={`goal-status status-${subscription.status.toLowerCase()}`}>{subscription.status.toLowerCase()}</small></div>
                  <div><span>Next due</span><strong>{subscription.nextDueDate ? formatDate(subscription.nextDueDate) : '—'}</strong></div>
                </div>
                {!subscription.archivedAt && (
                  <div className="row-actions">
                    {subscription.status !== 'CANCELLED' && (
                      <>
                        <button type="button" onClick={() => {
                          setEditing(subscription)
                          subscriptionForm.reset({
                            name: subscription.name,
                            amount: subscription.amount,
                            frequency: subscription.frequency,
                            startDate: subscription.startDate,
                            firstDueDate: subscription.firstDueDate,
                          })
                        }} disabled={saveSubscription.isPending}>Edit</button>
                        {subscription.status === 'ACTIVE' ? (
                          <button type="button" onClick={() => changeStatus.mutate({ id: subscription.id, status: 'PAUSED' })}>Pause</button>
                        ) : (
                          <button type="button" onClick={() => changeStatus.mutate({ id: subscription.id, status: 'ACTIVE' })}>Resume</button>
                        )}
                        <button type="button" onClick={() => {
                          if (window.confirm(`Cancel "${subscription.name}"? Future unpaid bills will be archived.`)) {
                            changeStatus.mutate({ id: subscription.id, status: 'CANCELLED' })
                          }
                        }}>Cancel</button>
                      </>
                    )}
                    <button type="button" onClick={() => {
                      if (window.confirm(`Archive "${subscription.name}"? Future unpaid bills will be archived.`)) {
                        archiveSubscription.mutate(subscription.id)
                      }
                    }}>Archive</button>
                  </div>
                )}
              </article>
            ))}
          </div>
          {subscriptions && subscriptions.totalPages > 1 && (
            <div className="pagination-controls">
              <button className="secondary-button" type="button" disabled={subscriptionPage === 0} onClick={() => setSubscriptionPage((current) => Math.max(0, current - 1))}>Previous</button>
              <span>Page {subscriptions.page + 1} of {subscriptions.totalPages}</span>
              <button className="secondary-button" type="button" disabled={subscriptionPage + 1 >= subscriptions.totalPages} onClick={() => setSubscriptionPage((current) => current + 1)}>Next</button>
            </div>
          )}
        </section>
      </div>

      <section className="panel">
        <h2>Bills</h2>
        {billsQuery.isLoading && <div className="loading-state">Loading bills...</div>}
        {billsQuery.isError && (
          <div className="page-state" role="alert">
            <p>Unable to load bills.</p>
            <button type="button" className="secondary-button" onClick={() => void billsQuery.refetch()}>Try again</button>
          </div>
        )}
        {bills?.items.length === 0 && <p className="empty-state">No bill occurrences yet. Active subscriptions generate upcoming bills.</p>}
        <div className="bill-list">
          {bills?.items.map((bill) => (
            <article className="bill-row" key={bill.id}>
              <div className="bill-info">
                <strong>{bill.subscriptionName}</strong>
                <span>Due {formatDate(bill.dueDate)} · Expected {formatMoney(bill.expectedAmount)}</span>
                {bill.status === 'PAID' && bill.paidAmount !== null && <span>Paid {formatMoney(bill.paidAmount)}</span>}
              </div>
              <span className={`bill-status bill-${bill.status.toLowerCase()}`}>{bill.status.toLowerCase()}</span>
              <div className="row-actions">
                {isPayable(bill.status) && (
                  <button type="button" onClick={() => selectBill(bill)}>Pay bill</button>
                )}
                <button type="button" onClick={() => {
                  if (window.confirm(`Archive the ${bill.subscriptionName} bill due ${formatDate(bill.dueDate)}?`)) {
                    archiveBill.mutate(bill.id)
                  }
                }}>Archive</button>
              </div>
            </article>
          ))}
        </div>
        {bills && bills.totalPages > 1 && (
          <div className="pagination-controls">
            <button className="secondary-button" type="button" disabled={billPage === 0} onClick={() => setBillPage((current) => Math.max(0, current - 1))}>Previous</button>
            <span>Page {bills.page + 1} of {bills.totalPages}</span>
            <button className="secondary-button" type="button" disabled={billPage + 1 >= bills.totalPages} onClick={() => setBillPage((current) => current + 1)}>Next</button>
          </div>
        )}
      </section>

      {selectedBill && isPayable(selectedBill.status) && (
        <section className="panel" aria-labelledby="pay-bill-heading">
          <div className="page-heading">
            <div><p className="eyebrow">{selectedBill.subscriptionName} · Due {formatDate(selectedBill.dueDate)}</p><h2 id="pay-bill-heading">Pay bill</h2></div>
            <button type="button" className="secondary-button" onClick={() => setSelectedBill(null)}>Close</button>
          </div>
          <p className="history-note">
            Expected amount: {formatMoney(selectedBill.expectedAmount)}. Leave the
            actual amount blank to pay the expected amount. Payment creates a
            linked expense transaction and account ledger entry.
          </p>
          {(accountsQuery.data?.length ?? 0) === 0 && <p className="empty-state">Create an active account before paying this bill.</p>}
          {expenseCategories.length === 0 && <p className="empty-state">Create an active expense category before paying this bill.</p>}
          <form className="standard-form payment-form" onSubmit={paymentForm.handleSubmit(submitPayment)} noValidate>
            <label htmlFor="bill-payment-account">Pay from account</label>
            <select id="bill-payment-account" {...paymentForm.register('accountId', { required: 'Select an account' })}>
              <option value="">Select account</option>
              {(accountsQuery.data ?? []).map((account) => <option value={account.id} key={account.id}>{account.name}</option>)}
            </select>
            {paymentForm.formState.errors.accountId && <span className="field-error">{paymentForm.formState.errors.accountId.message}</span>}

            <label htmlFor="bill-payment-category">Expense category</label>
            <select id="bill-payment-category" {...paymentForm.register('categoryId', { required: 'Select an expense category' })}>
              <option value="">Select category</option>
              {expenseCategories.map((category) => <option value={category.id} key={category.id}>{category.name}</option>)}
            </select>
            {paymentForm.formState.errors.categoryId && <span className="field-error">{paymentForm.formState.errors.categoryId.message}</span>}

            <label htmlFor="bill-payment-amount">Actual amount (optional)</label>
            <input
              id="bill-payment-amount"
              inputMode="decimal"
              {...paymentForm.register('amount', {
                validate: (value) => !value || positiveAmount(value),
              })}
            />
            {paymentForm.formState.errors.amount && <span className="field-error">{paymentForm.formState.errors.amount.message}</span>}

            <label htmlFor="bill-payment-date">Payment date</label>
            <input
              id="bill-payment-date"
              type="date"
              max={today}
              {...paymentForm.register('paymentDate', {
                validate: (value) => !value || value <= today || 'Payment date cannot be in the future',
              })}
            />
            {paymentForm.formState.errors.paymentDate && <span className="field-error">{paymentForm.formState.errors.paymentDate.message}</span>}

            <label htmlFor="bill-payment-mode">Payment mode (optional)</label>
            <select id="bill-payment-mode" {...paymentForm.register('paymentMode')}>
              <option value="">Not specified</option>
              <option value="CASH">Cash</option>
              <option value="UPI">UPI</option>
              <option value="CARD">Card</option>
              <option value="BANK_TRANSFER">Bank transfer</option>
              <option value="OTHER">Other</option>
            </select>

            <button
              className="primary-button"
              type="submit"
              disabled={paymentForm.formState.isSubmitting || payBill.isPending || !accountsQuery.data?.length || expenseCategories.length === 0}
            >
              {payBill.isPending ? 'Paying...' : 'Confirm payment'}
            </button>
          </form>
        </section>
      )}
    </div>
  )
}
