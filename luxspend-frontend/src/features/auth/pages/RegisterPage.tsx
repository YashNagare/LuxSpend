import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../authState'
import { getAuthError } from '../getAuthError'
import { registerSchema, type RegisterValues } from '../authSchemas'

export function RegisterPage() {
  const { register: registerUser } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
  })

  const submit = async (values: RegisterValues) => {
    setError('')
    try {
      await registerUser(values)
      navigate('/', { replace: true })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to create your account.'))
    }
  }

  return (
    <section className="auth-card" aria-labelledby="register-heading">
      <p className="eyebrow">Get started</p>
      <h1 id="register-heading">Create your LuxSpend account</h1>
      {error && <div className="form-error" role="alert">{error}</div>}
      <form onSubmit={handleSubmit(submit)} noValidate>
        <label htmlFor="displayName">Display name</label>
        <input
          id="displayName"
          autoComplete="name"
          aria-invalid={Boolean(errors.displayName)}
          {...register('displayName')}
        />
        {errors.displayName && <span className="field-error">{errors.displayName.message}</span>}

        <label htmlFor="email">Email</label>
        <input
          id="email"
          type="email"
          autoComplete="email"
          aria-invalid={Boolean(errors.email)}
          {...register('email')}
        />
        {errors.email && <span className="field-error">{errors.email.message}</span>}

        <label htmlFor="password">Password</label>
        <input
          id="password"
          type="password"
          autoComplete="new-password"
          aria-invalid={Boolean(errors.password)}
          {...register('password')}
        />
        {errors.password && <span className="field-error">{errors.password.message}</span>}

        <button className="primary-button" type="submit" disabled={isSubmitting}>
          {isSubmitting ? 'Creating account...' : 'Create account'}
        </button>
      </form>
      <p className="auth-switch">
        Already have an account? <Link to="/login">Log in</Link>
      </p>
    </section>
  )
}
