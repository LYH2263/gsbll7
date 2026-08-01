import { ref, computed } from 'vue'
import { getStorage } from '@/utils/storage'

/**
 * Review domain logic (validation + average + visibility + sensitive-word gating)
 * lives here so that page components only call and display. This mirrors the backend
 * ReviewService rules: a rating must be an integer between 1 and 5 — no decimals.
 *
 * Status machine (aligned with backend):
 *  - pending  待审核：命中敏感词的评价进入此状态，普通用户不可见
 *  - approved 已通过：默认状态，详情页/平均分只统计此状态
 *  - hidden   已隐藏：管理端隐藏或举报据此隐藏，普通用户不可见
 * 作者本人在「我的评价」中始终可见全部状态。
 */

export type ReviewStatus = 'pending' | 'approved' | 'hidden'

// Negative-governance status (round 3). null/'' = not in governance workflow.
export type HandleStatus = 'pending' | 'processing' | 'closed' | ''

export interface Review {
  id: number
  userId: string
  username: string
  attractionId: number
  attractionName: string
  rating: number
  content: string
  status: ReviewStatus
  officialReply: string
  replyTime: number | null
  tags: string[]
  orderId: string
  createdAt: number
  // Round 3 — low-rating governance closed loop
  handler?: string
  handleNote?: string
  handleStatus?: HandleStatus
  handleTime?: number | null
  // Round 4 — distribution & incentive
  featured?: boolean
  featuredWeight?: number
  featuredSlot?: 'detail' | 'home' | 'both' | ''
  usefulCount?: number
  qualityScore?: number
}

export const MIN_RATING = 1
export const MAX_RATING = 5

export const REVIEW_TAGS = ['风景', '交通', '餐饮', '服务'] as const

const REVIEWS_KEY = 'attraction_reviews'
const WORDS_KEY = 'review_sensitive_words'
const REPORTS_KEY = 'review_reports'

const DEFAULT_WORDS = ['垃圾', '骗子', '广告']

/**
 * Returns an error message when the rating is invalid, or '' when it is valid.
 * Rejects null/undefined, non-integers (decimals), and out-of-range values.
 */
export const validateRating = (rating: unknown): string => {
  if (rating === null || rating === undefined || rating === '') {
    return '请先选择评分'
  }
  const num = Number(rating)
  if (Number.isNaN(num)) {
    return '评分必须是数字'
  }
  if (!Number.isInteger(num)) {
    return '评分必须是整数，不能包含小数'
  }
  if (num < MIN_RATING || num > MAX_RATING) {
    return `评分必须是 ${MIN_RATING}~${MAX_RATING} 的整数`
  }
  return ''
}

/**
 * Computes the average rating rounded to one decimal place. Returns 0 for an empty list.
 */
export const calculateAverage = (reviews: Review[]): number => {
  if (!reviews || reviews.length === 0) return 0
  const sum = reviews.reduce((acc, r) => acc + (Number(r.rating) || 0), 0)
  return Math.round((sum / reviews.length) * 10) / 10
}

export const getSensitiveWords = (): string[] => {
  const stored = getStorage<string[]>(WORDS_KEY, [])
  if (!Array.isArray(stored) || stored.length === 0) {
    localStorage.setItem(WORDS_KEY, JSON.stringify(DEFAULT_WORDS))
    return [...DEFAULT_WORDS]
  }
  return stored
}

/**
 * Returns the first sensitive word hit in the content, or '' when clean.
 */
export const matchSensitiveWord = (content: string): string => {
  if (!content) return ''
  const words = getSensitiveWords()
  return words.find(w => w && content.includes(w)) || ''
}

const readAll = (): Review[] => {
  const list = getStorage<Review[]>(REVIEWS_KEY, [])
  if (!Array.isArray(list)) return []
  // Backward-compat: fill defaults for reviews created in round 1
  return list.map(r => ({
    ...r,
    status: r.status ?? 'approved',
    officialReply: r.officialReply ?? '',
    replyTime: r.replyTime ?? null,
    tags: r.tags ?? [],
    orderId: r.orderId ?? ''
  }))
}

const writeAll = (reviews: Review[]) => {
  localStorage.setItem(REVIEWS_KEY, JSON.stringify(reviews))
  window.dispatchEvent(new Event('reviews-updated'))
}

export function useReviews() {
  const reviews = ref<Review[]>(readAll())

  const refresh = () => {
    reviews.value = readAll()
  }

  // Public visibility: approved only
  const getApprovedByAttraction = (attractionId: number) =>
    computed(() =>
      reviews.value.filter(r => r.attractionId === attractionId && r.status === 'approved')
    )

  // Author view: all statuses
  const getByUser = (userId: string) =>
    computed(() => reviews.value.filter(r => r.userId === userId))

  // Average is computed over approved reviews only
  const averageOf = (attractionId: number) =>
    computed(() =>
      calculateAverage(
        reviews.value.filter(r => r.attractionId === attractionId && r.status === 'approved')
      )
    )

  /**
   * Adds a review after validating the rating. Content hitting a sensitive word is
   * routed to "pending" (needs review); otherwise it is auto-approved.
   * Throws with a friendly message on rating failure.
   */
  const addReview = (
    input: Omit<Review, 'id' | 'createdAt' | 'status' | 'officialReply' | 'replyTime'>
  ): Review => {
    const error = validateRating(input.rating)
    if (error) {
      throw new Error(error)
    }
    const hit = matchSensitiveWord(input.content)
    const review: Review = {
      ...input,
      tags: input.tags || [],
      orderId: input.orderId || '',
      rating: Number(input.rating),
      status: hit ? 'pending' : 'approved',
      officialReply: '',
      replyTime: null,
      id: Date.now(),
      createdAt: Date.now()
    }
    const all = readAll()
    all.unshift(review)
    writeAll(all)
    refresh()
    return review
  }

  /**
   * Removes a review, only when it belongs to the given user.
   */
  const removeReview = (id: number, userId: string): boolean => {
    const all = readAll()
    const target = all.find(r => r.id === id)
    if (!target || target.userId !== userId) {
      return false
    }
    writeAll(all.filter(r => r.id !== id))
    refresh()
    return true
  }

  /**
   * Files a report against a review (stored for the admin console to handle).
   */
  const reportReview = (reviewId: number, reporterId: string, reason: string) => {
    const reports = getStorage<any[]>(REPORTS_KEY, [])
    reports.unshift({
      id: Date.now(),
      reviewId,
      reporterId,
      reason,
      status: 'pending',
      createdAt: Date.now(),
      handleTime: null
    })
    localStorage.setItem(REPORTS_KEY, JSON.stringify(reports))
    window.dispatchEvent(new Event('reports-updated'))
  }

  return {
    reviews,
    refresh,
    getApprovedByAttraction,
    getByUser,
    averageOf,
    addReview,
    removeReview,
    reportReview,
    validateRating,
    calculateAverage,
    matchSensitiveWord
  }
}
