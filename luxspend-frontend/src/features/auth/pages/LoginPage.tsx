import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../authState'
import { getAuthError } from '../getAuthError'
import { loginSchema, type LoginValues } from '../authSchemas'

export function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
  })

  const submit = async (values: LoginValues) => {
    setError('')
    try {
      await login(values)
      navigate('/', { replace: true })
    } catch (caught) {
      setError(getAuthError(caught, 'Unable to log in. Please try again.'))
    }
  }

  return (
    <section className="auth-card" aria-labelledby="login-heading">
      <p className="eyebrow">Welcome back</p>
      <h1 id="login-heading">Log in to LuxSpend</h1>
      {error && <div className="form-error" role="alert">{error}</div>}
      <form onSubmit={handleSubmit(submit)} noValidate>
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
          autoComplete="current-password"
          aria-invalid={Boolean(errors.password)}
          {...register('password')}
        />
        {errors.password && <span className="field-error">{errors.password.message}</span>}

        <button className="primary-button" type="submit" disabled={isSubmitting}>
          {isSubmitting ? 'Logging in...' : 'Log in'}
        </button>
      </form>
      <p className="auth-switch">
        New to LuxSpend? <Link to="/register">Create an account</Link>
      </p>
    </section>
  )
}
