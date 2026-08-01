import api from '@/utils/api'

export interface ReviewReplyDTO {
  id: number
  reviewId: number
  admin: string
  content: string
  createdAt: string
}

export interface ReviewDTO {
  id: number
  attractionId: number
  attractionName: string
  attractionImage?: string
  username: string
  userAvatar?: string
  orderNo?: string
  rating: number
  content: string
  tags: string[]
  status: 'PENDING' | 'APPROVED' | 'HIDDEN'
  hiddenReason?: string
  createdAt: string
  reply?: ReviewReplyDTO | null
}

export interface ReviewPage {
  list: ReviewDTO[]
  total: number
  page: number
  size: number
}

export interface ReviewQuery {
  attractionId?: number | ''
  rating?: number | ''
  status?: string
  tag?: string
  keyword?: string
  startTime?: string
  endTime?: string
  page?: number
  size?: number
}

const toParams = (q: ReviewQuery) => {
  const params: Record<string, unknown> = {}
  Object.entries(q).forEach(([k, v]) => {
    if (v !== '' && v !== undefined && v !== null) params[k] = v
  })
  return params
}

export const reviewApi = {
  submit: (data: Record<string, unknown>) =>
    api.post('/reviews', data).then((r) => r.data),

  getByAttraction: (attractionId: number) =>
    api.get(`/reviews/attraction/${attractionId}`).then((r) => r.data),

  getByUser: (username: string) =>
    api.get(`/reviews/user/${encodeURIComponent(username)}`).then((r) => r.data),

  deleteOwn: (id: number, username: string) =>
    api.delete(`/reviews/${id}`, { params: { username } }).then((r) => r.data),

  report: (reviewId: number, data: { reporter?: string; reason?: string }) =>
    api.post(`/reviews/${reviewId}/report`, data).then((r) => r.data),

  adminList: (q: ReviewQuery) =>
    api.get('/reviews/admin/list', { params: toParams(q) }).then((r) => r.data as ReviewPage),

  approve: (id: number) => api.post(`/reviews/admin/${id}/approve`).then((r) => r.data),
  hide: (id: number, reason?: string) =>
    api.post(`/reviews/admin/${id}/hide`, { reason }).then((r) => r.data),
  batchApprove: (ids: number[]) =>
    api.post('/reviews/admin/batch-approve', { ids }).then((r) => r.data),
  batchHide: (ids: number[], reason?: string) =>
    api.post('/reviews/admin/batch-hide', { ids, reason }).then((r) => r.data),

  reply: (id: number, content: string, admin = '管理员') =>
    api.post(`/reviews/admin/${id}/reply`, { content, admin }).then((r) => r.data),
  deleteReply: (id: number) =>
    api.delete(`/reviews/admin/${id}/reply`).then((r) => r.data),

  exportUrl: (q: ReviewQuery) => {
    const params = new URLSearchParams()
    Object.entries(q).forEach(([k, v]) => {
      if (v !== '' && v !== undefined && v !== null) params.append(k, String(v))
    })
    return `/api/reviews/admin/export?${params.toString()}`
  }
}

export interface ReplyTemplate {
  id?: number
  title: string
  content: string
  category?: string
}

export const templateApi = {
  list: () => api.get('/reply-templates').then((r) => r.data as ReplyTemplate[]),
  create: (data: ReplyTemplate) => api.post('/reply-templates', data).then((r) => r.data),
  update: (id: number, data: ReplyTemplate) =>
    api.put(`/reply-templates/${id}`, data).then((r) => r.data),
  remove: (id: number) => api.delete(`/reply-templates/${id}`).then((r) => r.data)
}

export interface SensitiveWord {
  id?: number
  word: string
}

export const sensitiveWordApi = {
  list: () => api.get('/sensitive-words').then((r) => r.data as SensitiveWord[]),
  create: (word: string) => api.post('/sensitive-words', { word }).then((r) => r.data),
  remove: (id: number) => api.delete(`/sensitive-words/${id}`).then((r) => r.data)
}

export interface ReviewReportDTO {
  id: number
  reviewId: number
  reporter?: string
  reason?: string
  status: 'PENDING' | 'HIDDEN' | 'REJECTED'
  handledBy?: string
  handleRemark?: string
  createdAt: string
  handledAt?: string
  reviewContent?: string
  reviewUsername?: string
  reviewRating?: number
  attractionName?: string
  reviewStatus?: string
}

export const reportApi = {
  list: (status?: string) =>
    api.get('/review-reports', { params: status ? { status } : {} }).then((r) => r.data as ReviewReportDTO[]),
  handle: (id: number, action: 'HIDE' | 'REJECT', admin: string, remark?: string) =>
    api.post(`/review-reports/${id}/handle`, { action, admin, remark }).then((r) => r.data)
}

export const REVIEW_TAGS = ['风景', '交通', '餐饮', '服务', '住宿', '性价比']
