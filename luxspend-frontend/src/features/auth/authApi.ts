import { apiClient } from '../../services/apiClient'
import type { AuthResponse, UserResponse } from './authTypes'

export async function registerUser(input: {
  email: string
  displayName: string
  password: string
}) {
  const response = await apiClient.post<AuthResponse>('/auth/register', input)
  return response.data
}

export async function loginUser(input: { email: string; password: string }) {
  const response = await apiClient.post<AuthResponse>('/auth/login', input)
  return response.data
}

export async function refreshUser() {
  const response = await apiClient.post<AuthResponse>('/auth/refresh')
  return response.data
}

export async function logoutUser() {
  await apiClient.post('/auth/logout')
}

export async function getCurrentUser() {
  const response = await apiClient.get<UserResponse>('/users/me')
  return response.data
}

export async function updateCurrentUser(displayName: string) {
  const response = await apiClient.put<UserResponse>('/users/me', { displayName })
  return response.data
}
