import type { TransferInput } from './coreApi'
import { getRequestAttempt, type RequestAttempt } from './requestIdempotency'

export function getTransferAttempt(
  input: TransferInput,
  currentAttempt: RequestAttempt | null,
): RequestAttempt {
  return getRequestAttempt(input, currentAttempt)
}
