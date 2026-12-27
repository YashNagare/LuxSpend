export interface UserResponse {
  id: string
  email: string
  displayName: string
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  expiresIn: number
  user: UserResponse
}
