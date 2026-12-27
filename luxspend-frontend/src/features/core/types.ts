export type AccountType = 'BANK' | 'CASH' | 'OTHER'
export type CategoryType = 'INCOME' | 'EXPENSE'
export type TransactionType = 'INCOME' | 'EXPENSE'
export type PaymentMode = 'CASH' | 'UPI' | 'CARD' | 'BANK_TRANSFER' | 'OTHER'
export type InvestmentAssetType =
  | 'MUTUAL_FUND'
  | 'STOCK'
  | 'FIXED_DEPOSIT'
  | 'GOLD'
  | 'CRYPTOCURRENCY'
  | 'RECURRING_DEPOSIT'
  | 'OTHER'

export interface Account {
  id: string
  name: string
  type: AccountType
  institution: string | null
  openingBalance: string
  balance: string
  currency: 'INR'
  createdAt: string
  archivedAt: string | null
}

export interface Category {
  id: string
  name: string
  type: CategoryType
  parentId: string | null
  createdAt: string
  archivedAt: string | null
}

export interface Transaction {
  id: string
  accountId: string
  categoryId: string
  type: TransactionType
  amount: string
  currency: 'INR'
  description: string
  merchant: string | null
  transactionDate: string
  paymentMode: PaymentMode | null
  notes: string | null
  createdAt: string
}

export interface Transfer {
  id: string
  sourceAccountId: string
  destinationAccountId: string
  amount: string
  currency: 'INR'
  transferDate: string
  description: string
  createdAt: string
  archivedAt: string | null
}

export interface Investment {
  id: string
  assetType: InvestmentAssetType
  name: string
  purchaseDate: string
  investedAmount: string
  units: string | null
  currentValue: string
  valuationDate: string
  profitLoss: string
  roiPercent: string | null
  currency: 'INR'
  createdAt: string
  updatedAt: string
  archivedAt: string | null
}

export interface InvestmentTypeBreakdown {
  assetType: InvestmentAssetType
  positionCount: number
  investedAmount: string
  currentValue: string
  profitLoss: string
  roiPercent: string | null
}

export interface InvestmentSummary {
  currency: 'INR'
  positionCount: number
  investedAmount: string
  currentValue: string
  profitLoss: string
  roiPercent: string | null
  byAssetType: InvestmentTypeBreakdown[]
}

export interface InvestmentValuation {
  id: string
  valuationDate: string
  investedAmount: string
  currentValue: string
  profitLoss: string
  roiPercent: string | null
  createdAt: string
  updatedAt: string
}

export type GoalStatus = 'ACTIVE' | 'COMPLETED' | 'ARCHIVED'
export type GoalContributionType = 'CONTRIBUTION' | 'WITHDRAWAL'

export interface Goal {
  id: string
  name: string
  targetAmount: string
  targetDate: string | null
  savedAmount: string
  remainingAmount: string
  progressPercent: string
  status: GoalStatus
  currency: 'INR'
  createdAt: string
  updatedAt: string
  archivedAt: string | null
}

export interface GoalContribution {
  id: string
  type: GoalContributionType
  amount: string
  contributionDate: string
  description: string | null
  createdAt: string
}

export type BillingFrequency =
  | 'DAILY'
  | 'WEEKLY'
  | 'MONTHLY'
  | 'QUARTERLY'
  | 'HALF_YEARLY'
  | 'YEARLY'
export type SubscriptionStatus = 'ACTIVE' | 'PAUSED' | 'CANCELLED'
export type BillStatus = 'UPCOMING' | 'PENDING' | 'PAID' | 'OVERDUE'

export interface Subscription {
  id: string
  name: string
  amount: string
  frequency: BillingFrequency
  startDate: string
  firstDueDate: string
  nextDueDate: string | null
  status: SubscriptionStatus
  currency: 'INR'
  createdAt: string
  updatedAt: string
  archivedAt: string | null
}

export interface Bill {
  id: string
  subscriptionId: string
  subscriptionName: string
  dueDate: string
  expectedAmount: string
  paidAmount: string | null
  status: BillStatus
  transactionId: string | null
  createdAt: string
  archivedAt: string | null
}

export interface BillPaymentResponse {
  bill: Bill
  transaction: Transaction
  created: boolean
}

export type CardType = 'DEBIT' | 'CREDIT'

export interface Card {
  id: string
  issuer: string
  nickname: string
  cardType: CardType
  lastFourDigits: string | null
  billingCycleDay: number | null
  dueDayOfMonth: number | null
  nextDueDate: string | null
  creditLimit: string | null
  outstandingAmount: string | null
  utilizationPercent: string | null
  currency: 'INR'
  createdAt: string
  updatedAt: string
  archivedAt: string | null
}

export interface BudgetCategoryLimit {
  categoryId: string
  categoryName: string
  limit: string
  spent: string
  remaining: string
  spentPercent: string
}

export interface Budget {
  id: string
  monthStart: string
  monthEnd: string
  totalLimit: string
  totalSpent: string
  remaining: string
  spentPercent: string
  currency: 'INR'
  categoryLimits: BudgetCategoryLimit[]
  createdAt: string
  updatedAt: string
  archivedAt: string | null
}

export type NotificationType =
  | 'BILL_DUE_SOON'
  | 'BILL_DUE_TODAY'
  | 'CARD_DUE_SOON'
  | 'CARD_DUE_TODAY'

export interface Notification {
  id: string
  type: NotificationType
  title: string
  message: string
  billId: string | null
  cardId: string | null
  dueDate: string
  createdAt: string
  readAt: string | null
  dismissedAt: string | null
}

export interface UnreadNotificationCount {
  count: number
}

export interface PageResponse<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface DashboardSummary {
  period: { from: string; to: string }
  currency: 'INR'
  totalBalance: string
  accountBalances: Account[]
  monthlyExpenses: {
    currentPeriod: { from: string; to: string }
    previousPeriod: { from: string; to: string }
    currentAmount: string
    previousAmount: string
    changePercent: string | null
  }
  topCategories: Array<{
    categoryId: string
    categoryName: string
    amount: string
    percentage: string
  }>
  recentActivities: Array<{
    id: string
    type: 'INCOME' | 'EXPENSE' | 'TRANSFER'
    amount: string
    currency: 'INR'
    description: string | null
    merchant: string | null
    date: string
    accountId: string | null
    categoryId: string | null
    categoryName: string | null
    paymentMode: PaymentMode | null
    sourceAccountId: string | null
    destinationAccountId: string | null
    createdAt: string
  }>
}
