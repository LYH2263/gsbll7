import { getStorage } from '@/utils/storage'
import { grantPoints, POINTS_FOR_REVIEW_APPROVED } from './usePoints'

export type ReviewStatus = 'pending' | 'approved' | 'hidden'

export type HandleStatus = 'todo' | 'doing' | 'done'

export interface Review {
  id: number
  attractionId: number
  spotName: string
  username: string
  rating: number
  content: string
  createdAt: number
  /** 审核状态：pending 待审核 / approved 已通过 / hidden 已隐藏 */
  status: ReviewStatus
  /** 运营标签（多选） */
  tags: string[]
  /** 官方回复 */
  officialReply?: string
  replyTime?: number
  /** 命中的敏感词（自动待审依据） */
  sensitiveHit?: string[]
  /** 差评治理：处理人 */
  handler?: string
  /** 差评治理：处理备注 */
  handleNote?: string
  /** 差评治理状态：todo 待处理 / doing 处理中 / done 已闭环，缺省视为待处理 */
  handleStatus?: HandleStatus
  handleTime?: number
  /** 是否精选评价（仅已通过评价可设为精选） */
  featured?: boolean
  /** 精选排序权重，越大越靠前 */
  featuredWeight?: number
  /** 精选展示位：detail 景点详情精华区 / home 首页口碑轮播 */
  featuredSlots?: string[]
}

export type ReportStatus = 'pending' | 'rejected' | 'hidden'

export interface ReviewReport {
  id: number
  reviewId: number
  reporter: string
  reason: string
  detail: string
  /** pending 待处理 / rejected 已驳回 / hidden 已隐藏评价 */
  status: ReportStatus
  createdAt: number
  handledAt?: number
}

const REVIEW_KEY = 'all_reviews'
const REPORT_KEY = 'review_reports'
const SENSITIVE_KEY = 'sensitive_words'

export const MIN_RATING = 1
export const MAX_RATING = 5

/** 允许的评价标签 */
export const REVIEW_TAGS = ['风景', '交通', '餐饮', '服务']

/** 举报原因预设 */
export const REPORT_REASONS = ['垃圾广告', '辱骂攻击', '不实信息', '其他']

export const REVIEW_STATUS_META: Record<ReviewStatus, { label: string; type: string }> = {
  pending: { label: '待审核', type: 'warning' },
  approved: { label: '已通过', type: 'success' },
  hidden: { label: '已隐藏', type: 'info' }
}

export const REPORT_STATUS_META: Record<ReportStatus, { label: string; type: string }> = {
  pending: { label: '待处理', type: 'warning' },
  rejected: { label: '已驳回', type: 'info' },
  hidden: { label: '已隐藏评价', type: 'danger' }
}

export const HANDLE_STATUS_META: Record<HandleStatus, { label: string; type: string }> = {
  todo: { label: '待处理', type: 'danger' },
  doing: { label: '处理中', type: 'warning' },
  done: { label: '已闭环', type: 'success' }
}

/** 默认敏感词库（首次使用初始化） */
const DEFAULT_SENSITIVE_WORDS = ['诈骗', '黄牛', '垃圾广告']

// ---------------- 敏感词库 ----------------

export const getSensitiveWords = (): string[] => {
  const stored = localStorage.getItem(SENSITIVE_KEY)
  if (stored === null) {
    localStorage.setItem(SENSITIVE_KEY, JSON.stringify(DEFAULT_SENSITIVE_WORDS))
    return [...DEFAULT_SENSITIVE_WORDS]
  }
  return getStorage<string[]>(SENSITIVE_KEY, [])
}

export const addSensitiveWord = (word: string): string => {
  const value = (word || '').trim()
  if (!value) return '敏感词不能为空'
  const words = getSensitiveWords()
  if (words.includes(value)) return '敏感词已存在'
  words.push(value)
  localStorage.setItem(SENSITIVE_KEY, JSON.stringify(words))
  return ''
}

export const removeSensitiveWord = (word: string) => {
  const words = getSensitiveWords().filter(w => w !== word)
  localStorage.setItem(SENSITIVE_KEY, JSON.stringify(words))
}

/**
 * 敏感词检测，返回命中的敏感词列表。
 * 规则：提交评价命中敏感词 → 自动进入「待审核」，不公开显示；
 *      未命中 → 直接「已通过」公开展示。
 */
export const checkSensitive = (content: string): string[] => {
  if (!content) return []
  return getSensitiveWords().filter(w => w && content.includes(w))
}

// ---------------- 评价基础逻辑 ----------------

/**
 * 校验评分：只能是 1~5 的整数，禁止小数。
 * @returns 错误信息；校验通过返回空字符串
 */
export const validateRating = (rating: unknown): string => {
  if (rating === null || rating === undefined || rating === '') {
    return '请先选择评分'
  }
  const value = Number(rating)
  if (!Number.isInteger(value)) {
    return '评分只能是 1~5 的整数，不允许小数'
  }
  if (value < MIN_RATING || value > MAX_RATING) {
    return `评分必须在 ${MIN_RATING}~${MAX_RATING} 之间`
  }
  return ''
}

/** 校验评价内容 */
export const validateContent = (content: string): string => {
  if (!content || !content.trim()) {
    return '评价内容不能为空'
  }
  return ''
}

/**
 * 判断用户是否已游览/已购票某景点（存在有效订单）
 */
export const canReview = (attractionName: string, username: string): boolean => {
  if (!username) return false
  const orders = getStorage<any[]>('all_orders', [])
  return orders.some(
    (o: any) =>
      o.user === username &&
      o.spot === attractionName &&
      ['paid', 'completed', 'finished'].includes(o.status)
  )
}

/** 读取全部评价，兼容第 1 轮旧数据（无状态字段视为已通过） */
export const loadAllReviews = (): Review[] => {
  return getStorage<any[]>(REVIEW_KEY, []).map(r => ({
    ...r,
    status: r.status || 'approved',
    tags: Array.isArray(r.tags) ? r.tags : []
  }))
}

const saveAll = (reviews: Review[]) => {
  localStorage.setItem(REVIEW_KEY, JSON.stringify(reviews))
  window.dispatchEvent(new Event('reviews-updated'))
}

/**
 * 提交评价。校验失败时抛出带提示信息的 Error。
 * 敏感词规则：命中 → 状态为 pending（自动待审，不公开）；未命中 → approved（直接公开）。
 */
export const submitReview = (input: {
  attractionId: number
  spotName: string
  username: string
  rating: unknown
  content: string
}): Review => {
  const ratingError = validateRating(input.rating)
  if (ratingError) throw new Error(ratingError)
  const contentError = validateContent(input.content)
  if (contentError) throw new Error(contentError)
  if (!canReview(input.spotName, input.username)) {
    throw new Error('仅已购票/已游览的用户可以评价该景点')
  }

  const content = input.content.trim()
  const hits = checkSensitive(content)

  const review: Review = {
    id: Date.now(),
    attractionId: input.attractionId,
    spotName: input.spotName,
    username: input.username,
    rating: Number(input.rating),
    content,
    createdAt: Date.now(),
    status: hits.length > 0 ? 'pending' : 'approved',
    tags: [],
    sensitiveHit: hits.length > 0 ? hits : undefined
  }
  const reviews = loadAllReviews()
  reviews.unshift(review)
  saveAll(reviews)
  // 评价通过 → 发放积分（幂等）
  if (review.status === 'approved') {
    grantPoints(review.username, POINTS_FOR_REVIEW_APPROVED, 'REVIEW_APPROVED', review.id)
  }
  return review
}

/** 用户端景点评价列表：仅展示已通过（新→旧） */
export const getAttractionReviews = (attractionId: number): Review[] => {
  return loadAllReviews().filter(r => r.attractionId === attractionId && r.status === 'approved')
}

/** 我的评价列表：本人可见全部状态（新→旧） */
export const getUserReviews = (username: string): Review[] => {
  return loadAllReviews().filter(r => r.username === username)
}

/** 删除本人评价，返回是否删除成功 */
export const deleteReview = (id: number, username: string): boolean => {
  const reviews = loadAllReviews()
  const target = reviews.find(r => r.id === id)
  if (!target || target.username !== username) return false
  saveAll(reviews.filter(r => r.id !== id))
  return true
}

/** 计算景点平均分（仅统计已通过评价），保留 1 位小数；无评价返回 0 */
export const getAverageRating = (attractionId: number): number => {
  const reviews = getAttractionReviews(attractionId)
  if (reviews.length === 0) return 0
  const avg = reviews.reduce((sum, r) => sum + r.rating, 0) / reviews.length
  return Math.round(avg * 10) / 10
}

// ---------------- 用户举报 ----------------

export const loadAllReports = (): ReviewReport[] => getStorage<ReviewReport[]>(REPORT_KEY, [])

const saveAllReports = (reports: ReviewReport[]) => {
  localStorage.setItem(REPORT_KEY, JSON.stringify(reports))
  window.dispatchEvent(new Event('reviews-updated'))
}

/**
 * 用户举报评价。校验失败时抛出带提示信息的 Error。
 */
export const reportReview = (input: {
  reviewId: number
  reporter: string
  reason: string
  detail?: string
}): ReviewReport => {
  if (!input.reporter) throw new Error('请先登录后再举报')
  const review = loadAllReviews().find(r => r.id === input.reviewId)
  if (!review) throw new Error('评价不存在')
  if (review.username === input.reporter) throw new Error('不能举报自己的评价')
  if (!input.reason) throw new Error('请选择举报原因')
  const reports = loadAllReports()
  if (reports.some(r => r.reviewId === input.reviewId && r.reporter === input.reporter && r.status === 'pending')) {
    throw new Error('您已举报过该评价，请等待处理')
  }

  const report: ReviewReport = {
    id: Date.now(),
    reviewId: input.reviewId,
    reporter: input.reporter,
    reason: input.reason,
    detail: (input.detail || '').trim(),
    status: 'pending',
    createdAt: Date.now()
  }
  reports.unshift(report)
  saveAllReports(reports)
  return report
}

export function useReviews() {
  return {
    validateRating,
    validateContent,
    canReview,
    checkSensitive,
    submitReview,
    getAttractionReviews,
    getUserReviews,
    deleteReview,
    getAverageRating,
    reportReview
  }
}
