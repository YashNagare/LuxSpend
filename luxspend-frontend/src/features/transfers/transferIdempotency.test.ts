import { describe, expect, it, vi } from 'vitest'
import { getTransferAttempt } from './transferIdempotency'

describe('getTransferAttempt', () => {
  it('reuses the key for an unchanged request and makes a new key for changed values', () => {
    const uuid = vi.spyOn(crypto, 'randomUUID')
      .mockReturnValueOnce('00000000-0000-4000-8000-000000000001')
      .mockReturnValueOnce('00000000-0000-4000-8000-000000000002')
    const input = {
      sourceAccountId: 'source',
      destinationAccountId: 'destination',
      amount: '10.00',
      transferDate: '2026-12-27',
      description: 'Savings',
    }

    const first = getTransferAttempt(input, null)
    const retry = getTransferAttempt(input, first)
    const edited = getTransferAttempt({ ...input, amount: '20.00' }, retry)

    expect(retry.key).toBe('00000000-0000-4000-8000-000000000001')
    expect(edited.key).toBe('00000000-0000-4000-8000-000000000002')
    expect(uuid).toHaveBeenCalledTimes(2)
    uuid.mockRestore()
  })
})
