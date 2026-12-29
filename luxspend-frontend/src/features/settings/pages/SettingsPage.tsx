import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { coreApi } from '../../../services/financeApi'
import { getAuthError } from '../../auth/getAuthError'
import type { DateFormatPreference, PaymentMode, ThemePreference } from '../../../types/finance'
import type { UserSettings } from '../../../types/finance'

function SettingsForm({ initialSettings }: { initialSettings: UserSettings }) {
  const queryClient = useQueryClient()
  const accounts = useQuery({ queryKey: ['accounts'], queryFn: () => coreApi.accounts(false) })
  const [theme, setTheme] = useState<ThemePreference>(initialSettings.theme)
  const [dateFormat, setDateFormat] = useState<DateFormatPreference>(initialSettings.dateFormat)
  const [defaultAccountId, setDefaultAccountId] = useState(initialSettings.defaultAccountId ?? '')
  const [defaultPaymentMode, setDefaultPaymentMode] = useState<PaymentMode | ''>(initialSettings.defaultPaymentMode ?? '')
  const [error, setError] = useState('')

  const save = useMutation({
    mutationFn: coreApi.updateSettings,
    onSuccess: async (saved) => {
      setError('')
      document.documentElement.dataset.theme = saved.theme.toLowerCase()
      await queryClient.invalidateQueries({ queryKey: ['settings'] })
    },
  })

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    try {
      await save.mutateAsync({
        theme,
        dateFormat,
        defaultAccountId: defaultAccountId || null,
        defaultPaymentMode: defaultPaymentMode || null,
      })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to save settings.'))
    }
  }

  return (
    <section className="panel settings-panel">
      {error && <div className="form-error" role="alert">{error}</div>}
      {save.isSuccess && <div className="form-success" role="status">Settings saved.</div>}
      <form className="standard-form" onSubmit={submit}>
        <label htmlFor="settings-theme">Theme</label>
        <select id="settings-theme" value={theme} onChange={(event) => setTheme(event.target.value as ThemePreference)}>
          <option value="SYSTEM">System</option>
          <option value="LIGHT">Light</option>
          <option value="DARK">Dark</option>
        </select>
        <label htmlFor="settings-date-format">Date format</label>
        <select id="settings-date-format" value={dateFormat} onChange={(event) => setDateFormat(event.target.value as DateFormatPreference)}>
          <option value="ISO">ISO (2026-12-27)</option>
          <option value="DAY_MONTH_YEAR">Day-month-year (27-12-2026)</option>
          <option value="MONTH_DAY_YEAR">Month-day-year (12-27-2026)</option>
        </select>
        <label htmlFor="settings-account">Default account</label>
        <select id="settings-account" value={defaultAccountId} onChange={(event) => setDefaultAccountId(event.target.value)}>
          <option value="">No default account</option>
          {(accounts.data ?? []).map((account) => (
            <option key={account.id} value={account.id}>{account.name}</option>
          ))}
        </select>
        <label htmlFor="settings-payment-mode">Default payment mode</label>
        <select id="settings-payment-mode" value={defaultPaymentMode} onChange={(event) => setDefaultPaymentMode(event.target.value as PaymentMode | '')}>
          <option value="">No default payment mode</option>
          <option value="CASH">Cash</option>
          <option value="UPI">UPI</option>
          <option value="CARD">Card</option>
          <option value="BANK_TRANSFER">Bank transfer</option>
          <option value="OTHER">Other</option>
        </select>
        <div className="form-actions">
          <button className="primary-button" type="submit" disabled={save.isPending}>
            {save.isPending ? 'Saving...' : 'Save settings'}
          </button>
        </div>
      </form>
    </section>
  )
}

export function SettingsPage() {
  const settings = useQuery({ queryKey: ['settings'], queryFn: coreApi.settings })

  return (
    <div className="page-container">
      <div className="page-heading">
        <div><p className="eyebrow">Preferences</p><h1>Settings</h1></div>
      </div>
      {settings.isLoading && <div className="loading-state">Loading settings...</div>}
      {settings.isError && (
        <section className="page-state" role="alert">
          <p>Unable to load settings.</p>
          <button className="secondary-button" type="button" onClick={() => void settings.refetch()}>Try again</button>
        </section>
      )}
      {settings.data && (
        <SettingsForm key={`${settings.data.theme}-${settings.data.dateFormat}-${settings.data.defaultAccountId ?? ''}`} initialSettings={settings.data} />
      )}
    </div>
  )
}
