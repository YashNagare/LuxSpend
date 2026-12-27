import { useEffect, useState } from 'react'
import { useForm } from 'react-hook-form'
import { useAuth } from '../authState'
import { getAuthError } from '../getAuthError'

interface ProfileValues {
  displayName: string
}

export function ProfilePage() {
  const { user, updateProfile } = useAuth()
  const [error, setError] = useState('')
  const [saved, setSaved] = useState(false)
  const { register, handleSubmit, reset, formState: { isSubmitting, errors } } =
    useForm<ProfileValues>({
      defaultValues: { displayName: user?.displayName ?? '' },
    })

  useEffect(() => {
    reset({ displayName: user?.displayName ?? '' })
  }, [reset, user?.displayName])

  const submit = async (values: ProfileValues) => {
    setError('')
    setSaved(false)
    try {
      await updateProfile(values.displayName)
      setSaved(true)
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to update your profile.'))
    }
  }

  return (
    <section className="auth-card" aria-labelledby="profile-heading">
      <p className="eyebrow">Account</p>
      <h1 id="profile-heading">Profile</h1>
      {error && <div className="form-error" role="alert">{error}</div>}
      {saved && <div className="form-success" role="status">Profile updated.</div>}
      <form onSubmit={handleSubmit(submit)} noValidate>
        <label htmlFor="profile-email">Email</label>
        <input id="profile-email" value={user?.email ?? ''} readOnly />

        <label htmlFor="displayName">Display name</label>
        <input
          id="displayName"
          maxLength={100}
          aria-invalid={Boolean(errors.displayName)}
          {...register('displayName', {
            required: 'Display name is required',
            maxLength: { value: 100, message: 'Display name is too long' },
          })}
        />
        {errors.displayName && <span className="field-error">{errors.displayName.message}</span>}

        <button className="primary-button" type="submit" disabled={isSubmitting}>
          {isSubmitting ? 'Saving...' : 'Save profile'}
        </button>
      </form>
    </section>
  )
}
