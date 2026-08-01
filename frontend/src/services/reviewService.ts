export type ReviewStatus = 'PENDING' | 'APPROVED' | 'HIDDEN'

export interface Review {
  id: string | number
  attractionId: number
  attractionName: string
  attractionImage?: string
  username: string
  userAvatar?: string
  orderNo?: string
  rating: number
  content: string
  tags?: string[]
  status?: ReviewStatus
  hiddenReason?: string
  reply?: ReviewReply | null
  createdAt: number | string
}

export interface ReviewReply {
  id: number
  reviewId: number
  admin: string
  content: string
  createdAt: string
}

export const MIN_RATING = 1
export const MAX_RATING = 5

export const REVIEW_STATUS_TEXT: Record<ReviewStatus, string> = {
  PENDING: '待审核',
  APPROVED: '已通过',
  HIDDEN: '已隐藏'
}

export const REVIEW_STATUS_TYPE: Record<ReviewStatus, string> = {
  PENDING: 'warning',
  APPROVED: 'success',
  HIDDEN: 'info'
}

export const REVIEW_TAGS = ['风景', '交通', '餐饮', '服务', '住宿', '性价比']

export const isValidRating = (value: unknown): value is number => {
  if (typeof value === 'boolean') return false
  const num = Number(value)
  if (!Number.isFinite(num)) return false
  if (!Number.isInteger(num)) return false
  if (num < MIN_RATING || num > MAX_RATING) return false
  return true
}

export const validateReview = (input: {
  rating: unknown
  content: string
}): { valid: boolean; message?: string } => {
  if (!isValidRating(input.rating)) {
    return { valid: false, message: `评分必须为 ${MIN_RATING}～${MAX_RATING} 的整数` }
  }
  const content = (input.content || '').trim()
  if (content.length === 0) {
    return { valid: false, message: '请填写评价内容' }
  }
  if (content.length > 500) {
    return { valid: false, message: '评价内容不能超过 500 字' }
  }
  return { valid: true }
}

export const calculateAverageRating = (reviews: Pick<Review, 'rating'>[]): number => {
  if (!reviews || reviews.length === 0) return 0
  const total = reviews.reduce((sum, r) => sum + r.rating, 0)
  return Math.round((total / reviews.length) * 10) / 10
}

export const getRatingDistribution = (
  reviews: Pick<Review, 'rating'>[]
): Record<number, number> => {
  const dist: Record<number, number> = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
  reviews.forEach((r) => {
    if (isValidRating(r.rating)) {
      dist[r.rating] += 1
    }
  })
  return dist
}
