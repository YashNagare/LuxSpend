import { describe, expect, it } from 'vitest'
import { toCardInput } from './cardForm'

describe('toCardInput', () => {
  it('omits credit-only fields for debit cards', () => {
    const input = toCardInput({
      issuer: '  Issuer ',
      nickname: ' Daily ',
      cardType: 'DEBIT',
      lastFourDigits: '1234',
      billingCycleDay: '10',
      dueDayOfMonth: '20',
      creditLimit: '1000.00',
      outstandingAmount: '100.00',
    })

    expect(input).toEqual({
      issuer: 'Issuer',
      nickname: 'Daily',
      cardType: 'DEBIT',
      lastFourDigits: '1234',
    })
  })

  it('converts and sends credit metadata without collecting full card details', () => {
    const input = toCardInput({
      issuer: 'Bank',
      nickname: 'Travel',
      cardType: 'CREDIT',
      lastFourDigits: '',
      billingCycleDay: '31',
      dueDayOfMonth: '5',
      creditLimit: '50000.00',
      outstandingAmount: '52000.00',
    })

    expect(input).toEqual({
      issuer: 'Bank',
      nickname: 'Travel',
      cardType: 'CREDIT',
      lastFourDigits: undefined,
      billingCycleDay: 31,
      dueDayOfMonth: 5,
      creditLimit: '50000.00',
      outstandingAmount: '52000.00',
    })
    expect(input).not.toHaveProperty('cardNumber')
    expect(input).not.toHaveProperty('cvv')
    expect(input).not.toHaveProperty('pin')
  })
})
