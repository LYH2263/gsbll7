import api from '@/utils/api'

export interface OverviewData {
  days: number
  totalReviews: number
  averageRating: number
  averageChange: number
  pendingCount: number
  reportPendingCount: number
  newReportCount: number
  sensitiveHitCount: number
  sensitiveIntoReviewCount: number
  trendDates: string[]
  trendCounts: number[]
  trendAverages: number[]
  tagDistribution: { tag: string; count: number; ratio: number }[]
  ratingDistribution: Record<number, number>
}

export interface RankingRow {
  attractionId: number
  attractionName: string
  attractionImage?: string
  reviewCount: number
  averageRating: number
  goodRate: number
}

export interface NegativeReview {
  id: number
  attractionId: number
  attractionName: string
  attractionImage?: string
  username: string
  orderNo?: string
  rating: number
  content: string
  tags: string[]
  status: string
  sensitiveHit: boolean
  matchedWords: string[]
  closureStatus: 'PENDING' | 'PROCESSING' | 'CLOSED'
  assignee?: string
  closureRemark?: string
  closedAt?: string
  createdAt: string
}

export interface WeeklyReport {
  weekStart: string
  weekEnd: string
  totalReviews: number
  averageRating: number
  averageChange: number
  newReportCount: number
  sensitiveHitCount: number
  negativeCount: number
  closureRate: number
  ranking: { attractionName: string; reviewCount: number; averageRating: number }[]
  markdown: string
}

export const analyticsApi = {
  overview: (days: 7 | 30 = 7) =>
    api.get<OverviewData>('/analytics/overview', { params: { days } }).then((r) => r.data),

  ranking: (params: { startDate?: string; endDate?: string; sort?: 'average' | 'count' | 'goodRate' }) =>
    api.get<RankingRow[]>('/analytics/ranking', { params }).then((r) => r.data),

  negative: (params: { startDate?: string; endDate?: string; closureStatus?: string }) =>
    api.get<NegativeReview[]>('/analytics/negative', { params }).then((r) => r.data),

  assign: (
    id: number,
    data: {
      assignee?: string
      closureStatus: 'PENDING' | 'PROCESSING' | 'CLOSED'
      closureRemark?: string
      syncHide?: boolean
      hiddenReason?: string
    }
  ) => api.post(`/analytics/negative/${id}/assign`, data).then((r) => r.data),

  weeklyList: () =>
    api.get<WeeklyReport[]>('/analytics/weekly').then((r) => r.data),

  weeklyDetail: (weekStart: string) =>
    api.get<WeeklyReport>(`/analytics/weekly/${weekStart}`).then((r) => r.data),

  weeklyExportUrl: (weekStart: string) =>
    `/api/analytics/weekly/${weekStart}/export`
}
