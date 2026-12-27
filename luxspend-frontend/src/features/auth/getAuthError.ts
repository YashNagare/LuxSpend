import axios from 'axios'

interface ProblemDetails {
  detail?: string
  errors?: Array<{ field: string; message: string }>
}

export function getAuthError(error: unknown, fallback: string) {
  if (axios.isAxiosError<ProblemDetails>(error)) {
    if (error.response?.data.errors?.length) {
      return error.response.data.errors
        .map((item) => item.message)
        .join(' ')
    }
    return error.response?.data.detail || fallback
  }
  return fallback
}
