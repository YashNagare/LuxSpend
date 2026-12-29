import type { CardInput } from '../../services/financeApi'

export interface CardFormValues {
  issuer: string
  nickname: string
  cardType: 'DEBIT' | 'CREDIT'
  lastFourDigits: string
  billingCycleDay: string
  dueDayOfMonth: string
  creditLimit: string
  outstandingAmount: string
}

export function toCardInput(values: CardFormValues): CardInput {
  return {
    issuer: values.issuer.trim(),
    nickname: values.nickname.trim(),
    cardType: values.cardType,
    lastFourDigits: values.lastFourDigits || undefined,
    ...(values.cardType === 'CREDIT'
      ? {
          billingCycleDay: Number(values.billingCycleDay),
          dueDayOfMonth: Number(values.dueDayOfMonth),
          creditLimit: values.creditLimit,
          outstandingAmount: values.outstandingAmount,
        }
      : {}),
  }
}
