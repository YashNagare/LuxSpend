import { apiClient } from '../../services/apiClient'
import type {
  Account,
  Category,
  DashboardSummary,
  Investment,
  InvestmentSummary,
  InvestmentValuation,
  Goal,
  GoalContribution,
  Subscription,
  BillingFrequency,
  SubscriptionStatus,
  Bill,
  BillPaymentResponse,
  Card,
  CardType,
  Budget,
  Notification,
  NotificationType,
  UnreadNotificationCount,
  PaymentMode,
  PageResponse,
  Transaction,
  Transfer,
  AnalyticsOverview,
  CategoryBreakdownItem,
  AccountBreakdownItem,
  PaymentModeBreakdownItem,
  MerchantBreakdownItem,
  CashFlow,
  Insight,
  SearchResult,
  UserSettings,
  UserSettingsInput,
  SupportTicket,
} from './types'

export interface AccountInput {
  name: string
  type: 'BANK' | 'CASH' | 'OTHER'
  institution?: string
  openingBalance: string
}

export interface CategoryInput {
  name: string
  type: 'INCOME' | 'EXPENSE'
  parentId?: string
}

export interface TransactionInput {
  accountId: string
  categoryId: string
  type: 'INCOME' | 'EXPENSE'
  amount: string
  description: string
  merchant?: string
  transactionDate: string
  paymentMode?: 'CASH' | 'UPI' | 'CARD' | 'BANK_TRANSFER' | 'OTHER'
  notes?: string
}

export interface TransferInput {
  sourceAccountId: string
  destinationAccountId: string
  amount: string
  transferDate: string
  description: string
}

export interface InvestmentCreateInput {
  assetType: 'MUTUAL_FUND' | 'STOCK' | 'FIXED_DEPOSIT' | 'GOLD' | 'CRYPTOCURRENCY' | 'RECURRING_DEPOSIT' | 'OTHER'
  name: string
  purchaseDate: string
  investedAmount: string
  units?: string
  currentValue: string
  valuationDate: string
}

export interface InvestmentUpdateInput {
  assetType: InvestmentCreateInput['assetType']
  name: string
  purchaseDate: string
  investedAmount: string
  units?: string
}

export interface InvestmentValuationInput {
  valuationDate: string
  currentValue: string
  investedAmount?: string
}

export interface GoalInput {
  name: string
  targetAmount: string
  targetDate?: string
}

export interface GoalContributionInput {
  type: 'CONTRIBUTION' | 'WITHDRAWAL'
  amount: string
  contributionDate: string
  description?: string
}

export interface SubscriptionInput {
  name: string
  amount: string
  frequency: BillingFrequency
  startDate: string
  firstDueDate: string
}

export interface BillPaymentInput {
  accountId: string
  categoryId: string
  amount?: string
  paymentDate?: string
  paymentMode?: PaymentMode
}

export interface CardInput {
  issuer: string
  nickname: string
  cardType: CardType
  lastFourDigits?: string
  billingCycleDay?: number
  dueDayOfMonth?: number
  creditLimit?: string
  outstandingAmount?: string
}

export interface BudgetCategoryLimitInput {
  categoryId: string
  amount: string
}

export interface CreateBudgetInput {
  monthStart: string
  totalLimit: string
  categoryLimits: BudgetCategoryLimitInput[]
}

export interface UpdateBudgetInput {
  totalLimit: string
  categoryLimits: BudgetCategoryLimitInput[]
}

export const coreApi = {
  dashboard: () =>
    apiClient.get<DashboardSummary>('/dashboard/summary').then((r) => r.data),
  accounts: (includeArchived = false) =>
    apiClient
      .get<Account[]>('/accounts', { params: { includeArchived } })
      .then((r) => r.data),
  createAccount: (input: AccountInput) =>
    apiClient.post<Account>('/accounts', input).then((r) => r.data),
  updateAccount: (id: string, input: AccountInput) =>
    apiClient.put<Account>(`/accounts/${id}`, input).then((r) => r.data),
  archiveAccount: (id: string) => apiClient.delete(`/accounts/${id}`),
  categories: (includeArchived = false) =>
    apiClient
      .get<Category[]>('/categories', { params: { includeArchived } })
      .then((r) => r.data),
  createCategory: (input: CategoryInput) =>
    apiClient.post<Category>('/categories', input).then((r) => r.data),
  updateCategory: (id: string, input: CategoryInput) =>
    apiClient.put<Category>(`/categories/${id}`, input).then((r) => r.data),
  archiveCategory: (id: string) => apiClient.delete(`/categories/${id}`),
  transactions: (params: URLSearchParams) =>
    apiClient
      .get<PageResponse<Transaction>>('/transactions', { params })
      .then((r) => r.data),
  createTransaction: (input: TransactionInput) =>
    apiClient.post<Transaction>('/transactions', input).then((r) => r.data),
  updateTransaction: (id: string, input: TransactionInput) =>
    apiClient
      .put<Transaction>(`/transactions/${id}`, input)
      .then((r) => r.data),
  archiveTransaction: (id: string) =>
    apiClient.delete(`/transactions/${id}`),
  transfers: (page = 0, size = 20) =>
    apiClient
      .get<PageResponse<Transfer>>('/transfers', {
        params: { page, size, sort: 'transferDate,desc' },
      })
      .then((r) => r.data),
  createTransfer: (input: TransferInput, idempotencyKey: string) =>
    apiClient
      .post<Transfer>('/transfers', input, {
        headers: { 'Idempotency-Key': idempotencyKey },
      })
      .then((r) => r.data),
  updateTransfer: (id: string, input: TransferInput) =>
    apiClient.put<Transfer>(`/transfers/${id}`, input).then((r) => r.data),
  archiveTransfer: (id: string) => apiClient.delete(`/transfers/${id}`),
  investments: (includeArchived = false, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<Investment>>('/investments', {
        params: { includeArchived, page, size, sort: 'name,asc' },
      })
      .then((r) => r.data),
  investmentSummary: () =>
    apiClient.get<InvestmentSummary>('/investments/summary').then((r) => r.data),
  createInvestment: (input: InvestmentCreateInput) =>
    apiClient.post<Investment>('/investments', input).then((r) => r.data),
  updateInvestment: (id: string, input: InvestmentUpdateInput) =>
    apiClient.put<Investment>(`/investments/${id}`, input).then((r) => r.data),
  archiveInvestment: (id: string) => apiClient.delete(`/investments/${id}`),
  investmentValuations: (id: string, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<InvestmentValuation>>(`/investments/${id}/valuations`, {
        params: { page, size, sort: 'valuationDate,desc' },
      })
      .then((r) => r.data),
  addInvestmentValuation: (id: string, input: InvestmentValuationInput) =>
    apiClient
      .post<InvestmentValuation>(`/investments/${id}/valuations`, input)
      .then((r) => r.data),
  goals: (includeArchived = false, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<Goal>>('/goals', {
        params: { includeArchived, page, size, sort: 'name,asc' },
      })
      .then((r) => r.data),
  createGoal: (input: GoalInput) =>
    apiClient.post<Goal>('/goals', input).then((r) => r.data),
  updateGoal: (id: string, input: GoalInput) =>
    apiClient.put<Goal>(`/goals/${id}`, input).then((r) => r.data),
  archiveGoal: (id: string) => apiClient.delete(`/goals/${id}`),
  goalContributions: (id: string, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<GoalContribution>>(`/goals/${id}/contributions`, {
        params: { page, size, sort: 'contributionDate,desc' },
      })
      .then((r) => r.data),
  addGoalContribution: (
    id: string,
    input: GoalContributionInput,
    idempotencyKey: string,
  ) =>
    apiClient
      .post<GoalContribution>(`/goals/${id}/contributions`, input, {
        headers: { 'Idempotency-Key': idempotencyKey },
      })
      .then((r) => r.data),
  subscriptions: (includeArchived = false, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<Subscription>>('/subscriptions', {
        params: { includeArchived, page, size, sort: 'name,asc' },
      })
      .then((r) => r.data),
  createSubscription: (input: SubscriptionInput) =>
    apiClient.post<Subscription>('/subscriptions', input).then((r) => r.data),
  updateSubscription: (id: string, input: SubscriptionInput) =>
    apiClient.put<Subscription>(`/subscriptions/${id}`, input).then((r) => r.data),
  changeSubscriptionStatus: (id: string, status: SubscriptionStatus) =>
    apiClient
      .patch<Subscription>(`/subscriptions/${id}/status`, { status })
      .then((r) => r.data),
  archiveSubscription: (id: string) => apiClient.delete(`/subscriptions/${id}`),
  bills: (page = 0, size = 20) =>
    apiClient
      .get<PageResponse<Bill>>('/bills', {
        params: { page, size, sort: 'dueDate,asc' },
      })
      .then((r) => r.data),
  payBill: (id: string, input: BillPaymentInput) =>
    apiClient.post<BillPaymentResponse>(`/bills/${id}/payment`, input).then((r) => r.data),
  archiveBill: (id: string) => apiClient.delete(`/bills/${id}`),
  cards: (includeArchived = false, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<Card>>('/cards', {
        params: { includeArchived, page, size, sort: 'nickname,asc' },
      })
      .then((r) => r.data),
  createCard: (input: CardInput) =>
    apiClient.post<Card>('/cards', input).then((r) => r.data),
  updateCard: (id: string, input: CardInput) =>
    apiClient.put<Card>(`/cards/${id}`, input).then((r) => r.data),
  archiveCard: (id: string) => apiClient.delete(`/cards/${id}`),
  budgetForMonth: (monthStart: string) =>
    apiClient
      .get<Budget>('/budgets', { params: { monthStart } })
      .then((r) => r.data),
  createBudget: (input: CreateBudgetInput) =>
    apiClient.post<Budget>('/budgets', input).then((r) => r.data),
  updateBudget: (id: string, input: UpdateBudgetInput) =>
    apiClient.put<Budget>(`/budgets/${id}`, input).then((r) => r.data),
  archiveBudget: (id: string) => apiClient.delete(`/budgets/${id}`),
  notifications: (
    type: NotificationType | undefined,
    includeDismissed = false,
    page = 0,
    size = 20,
  ) =>
    apiClient
      .get<PageResponse<Notification>>('/notifications', {
        params: { type, includeDismissed, page, size, sort: 'createdAt,desc' },
      })
      .then((r) => r.data),
  unreadNotificationCount: () =>
    apiClient
      .get<UnreadNotificationCount>('/notifications/unread-count')
      .then((r) => r.data),
  markNotificationRead: (id: string) =>
    apiClient.patch<void>(`/notifications/${id}/read`),
  markAllNotificationsRead: () =>
    apiClient.post<void>('/notifications/read-all'),
  dismissNotification: (id: string) => apiClient.delete(`/notifications/${id}`),
  analyticsOverview: (from: string, to: string) =>
    apiClient
      .get<AnalyticsOverview>('/analytics/overview', { params: { from, to } })
      .then((r) => r.data),
  analyticsCategories: (from: string, to: string, type: 'INCOME' | 'EXPENSE' = 'EXPENSE', page = 0, size = 20) =>
    apiClient
      .get<PageResponse<CategoryBreakdownItem>>('/analytics/categories', {
        params: { from, to, type, page, size },
      })
      .then((r) => r.data),
  analyticsCashFlow: (from: string, to: string) =>
    apiClient
      .get<CashFlow>('/analytics/cash-flow', { params: { from, to } })
      .then((r) => r.data),
  analyticsAccounts: (from: string, to: string, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<AccountBreakdownItem>>('/analytics/accounts', {
        params: { from, to, page, size },
      })
      .then((r) => r.data),
  analyticsPaymentModes: (from: string, to: string, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<PaymentModeBreakdownItem>>('/analytics/payment-modes', {
        params: { from, to, page, size },
      })
      .then((r) => r.data),
  analyticsMerchants: (from: string, to: string, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<MerchantBreakdownItem>>('/analytics/merchants', {
        params: { from, to, page, size },
      })
      .then((r) => r.data),
  insights: (from: string, to: string) =>
    apiClient
      .get<Insight[]>('/insights', { params: { from, to } })
      .then((r) => r.data),
  search: (q: string, page = 0, size = 20) =>
    apiClient
      .get<PageResponse<SearchResult>>('/search', { params: { q, page, size } })
      .then((r) => r.data),
  settings: () =>
    apiClient.get<UserSettings>('/settings').then((r) => r.data),
  updateSettings: (input: UserSettingsInput) =>
    apiClient.put<UserSettings>('/settings', input).then((r) => r.data),
  supportTickets: (page = 0, size = 20) =>
    apiClient
      .get<PageResponse<SupportTicket>>('/support/tickets', { params: { page, size } })
      .then((r) => r.data),
  supportTicket: (id: string) =>
    apiClient.get<SupportTicket>(`/support/tickets/${id}`).then((r) => r.data),
  createSupportTicket: (input: { subject: string; message: string }) =>
    apiClient.post<SupportTicket>('/support/tickets', input).then((r) => r.data),
  closeSupportTicket: (id: string) =>
    apiClient.post<void>(`/support/tickets/${id}/close`),
}
