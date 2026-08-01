import api from '@/utils/api'

export interface FeaturedReviewReply {
  id: number
  admin: string
  content: string
  createdAt: string
}

export interface FeaturedReview {
  id: number
  attractionId: number
  attractionName: string
  attractionImage?: string
  username: string
  userAvatar?: string
  rating: number
  content: string
  tags: string[]
  featured: boolean
  featureWeight: number
  featurePosition: string
  helpfulCount: number
  qualityScore: number
  createdAt: string
  reply?: FeaturedReviewReply | null
}

export interface ReviewTask {
  id: number
  attractionId: number
  attractionName: string
  title: string
  description?: string
  targetAvg?: number
  targetGoodRate?: number
  dueDate?: string
  assignee?: string
  status: 'IN_PROGRESS' | 'DONE'
  createdAt: string
  currentAvg?: number
  currentGoodRate?: number
  reviewCount?: number
  negativeCount?: number
  negativeClosed?: number
  targetMet?: boolean
  overdue?: boolean
}

export interface AppNotification {
  id: number
  recipient: string
  type: 'REPLY' | 'FEATURED' | 'REPORT' | 'TASK' | 'TASK_DUE'
  title: string
  content: string
  refId?: number
  read: boolean
  createdAt: string
}

export interface PointRecord {
  id: number
  username: string
  points: number
  source: string
  reviewId?: number
  remark?: string
  createdAt: string
}

export const contentApi = {
  featured: (params?: { position?: string; tag?: string }) =>
    api.get<FeaturedReview[]>('/review-content/featured', { params }).then((r) => r.data),
  featuredByAttraction: (id: number, tag?: string) =>
    api.get<FeaturedReview[]>(`/review-content/featured/attraction/${id}`, { params: tag ? { tag } : {} }).then((r) => r.data),
  candidates: (limit = 20) =>
    api.get<FeaturedReview[]>('/review-content/candidates', { params: { limit } }).then((r) => r.data),
  setFeatured: (id: number, featured: boolean, weight: number, position: string) =>
    api.post(`/review-content/${id}/featured`, { featured, weight, position }).then((r) => r.data),
  helpful: (id: number, username: string) =>
    api.post(`/review-content/${id}/helpful`, { username }).then((r) => r.data),
  hasVoted: (id: number, username: string) =>
    api.get<{ voted: boolean }>(`/review-content/${id}/voted`, { params: { username } }).then((r) => r.data)
}

export const taskApi = {
  list: () => api.get<ReviewTask[]>('/review-tasks').then((r) => r.data),
  create: (data: Partial<ReviewTask>) => api.post('/review-tasks', data).then((r) => r.data),
  update: (id: number, data: Partial<ReviewTask>) => api.put(`/review-tasks/${id}`, data).then((r) => r.data),
  remove: (id: number) => api.delete(`/review-tasks/${id}`).then((r) => r.data)
}

export const notificationApi = {
  list: (recipient: string) =>
    api.get<AppNotification[]>('/notifications', { params: { recipient } }).then((r) => r.data),
  unreadCount: (recipient: string) =>
    api.get<{ count: number }>('/notifications/unread-count', { params: { recipient } }).then((r) => r.data),
  markRead: (id: number) => api.post(`/notifications/${id}/read`).then((r) => r.data),
  markAllRead: (recipient: string) =>
    api.post('/notifications/read-all', { recipient }).then((r) => r.data)
}

export const pointApi = {
  byUser: (username: string) =>
    api.get<{ total: number; records: PointRecord[] }>('/points', { params: { username } }).then((r) => r.data)
}

export const NOTIFICATION_TYPE_TEXT: Record<string, string> = {
  REPLY: '官方回复',
  FEATURED: '精选入选',
  REPORT: '举报结果',
  TASK: '任务分配',
  TASK_DUE: '任务到期'
}
