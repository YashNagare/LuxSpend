import type { TransferInput } from '../../services/financeApi'
import { getRequestAttempt, type RequestAttempt } from '../../utils/requestIdempotency'

export function getTransferAttempt(
  input: TransferInput,
  currentAttempt: RequestAttempt | null,
): RequestAttempt {
  return getRequestAttempt(input, currentAttempt)
}
