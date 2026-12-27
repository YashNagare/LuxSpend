export interface RequestAttempt {
  signature: string
  key: string
}

export function getRequestAttempt<T>(
  input: T,
  currentAttempt: RequestAttempt | null,
): RequestAttempt {
  const signature = JSON.stringify(input)
  if (currentAttempt?.signature === signature) {
    return currentAttempt
  }
  return { signature, key: crypto.randomUUID() }
}
