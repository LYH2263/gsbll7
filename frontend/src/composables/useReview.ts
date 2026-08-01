import { ref } from 'vue'
import { getStorage } from '@/utils/storage'

export type ReviewStatus = 'PENDING' | 'APPROVED' | 'HIDDEN'
export type HandleStatus = 'PENDING' | 'PROCESSING' | 'CLOSED'

export interface Review {
  id: number
  userId: number
  username: string
  attractionId: number
  attractionName: string
  rating: number
  content: string
  status: ReviewStatus
  tags: string[]
  officialReply: string | null
  officialRepliedAt: string | null
  orderId: string | null
  sensitiveHit: boolean
  handleStatus: HandleStatus | null
  handler: string | null
  handleNote: string | null
  handledAt: string | null
  featured: boolean
  featuredWeight: number
  featuredPosition: string
  helpfulCount: number
  pointsAwarded: number
  createdAt: string
}

export interface ReviewStats {
  averageRating: number
  count: number
  distribution: number[]
}

export interface ReviewReport {
  id: number
  reviewId: number
  reporterId: number
  reporterName: string
  reason: string
  status: 'PENDING' | 'RESOLVED' | 'REJECTED'
  handleNote: string | null
  createdAt: string
  handledAt: string | null
}

export interface ReplyTemplate {
  id: number
  title: string
  content: string
  createdAt: string
  updatedAt: string
}

export interface SensitiveWord {
  id: number
  word: string
  createdAt: string
}

export interface ReviewQuery {
  attractionId?: number
  rating?: number
  status?: ReviewStatus | ''
  tag?: string
  startTime?: string
  endTime?: string
  page: number
  pageSize: number
}

export interface WeeklyReport {
  id: number
  weekStart: string
  weekEnd: string
  weekLabel: string
  reviewCount: number
  avgRating: number
  prevAvgRating: number
  newReports: number
  sensitiveHits: number
  negativeCount: number
  negativeClosed: number
  closeRate: number
  summary: string
  createdAt: string
}

export interface ReputationTask {
  id: number
  attractionId: number
  attractionName: string
  title: string
  description: string
  targetAvgRating: number | null
  targetPositiveRate: number | null
  deadline: string
  owner: string
  status: 'IN_PROGRESS' | 'COMPLETED' | 'OVERDUE'
  createdAt: string
}

export interface AppNotification {
  id: number
  userId: number | null
  targetRole: 'USER' | 'ADMIN' | null
  title: string
  content: string
  type: string
  isRead: boolean
  relatedId: number | null
  createdAt: string
}

export interface PointRecord {
  id: number
  userId: number
  reviewId: number | null
  points: number
  reason: string
  type: string
  createdAt: string
}

export type FeaturedPosition = 'HOME' | 'DETAIL' | 'ALL'

const REVIEWS_KEY = 'attraction_reviews'
const REPORTS_KEY = 'review_reports'
const TEMPLATES_KEY = 'reply_templates'
const WORDS_KEY = 'sensitive_words'
const WEEKLY_KEY = 'weekly_reports'
const TASKS_KEY = 'reputation_tasks'
const NOTIFICATIONS_KEY = 'app_notifications'
const POINTS_KEY = 'point_records'
const SEEDED_KEY = 'review_seed_v3'
const SEEDED_V4_KEY = 'review_seed_v4'

export const REVIEW_TAGS = ['风景', '交通', '餐饮', '服务', '性价比', '体验'] as const

let reviewIdCounter = Date.now()
let reportIdCounter = Date.now()
let templateIdCounter = Date.now()
let wordIdCounter = Date.now()
let weeklyIdCounter = Date.now()
let taskIdCounter = Date.now()
let notificationIdCounter = Date.now()
let pointIdCounter = Date.now()

const DEFAULT_WORDS: SensitiveWord[] = [
  { id: wordIdCounter++, word: '垃圾', createdAt: new Date().toISOString() },
  { id: wordIdCounter++, word: '骗子', createdAt: new Date().toISOString() },
  { id: wordIdCounter++, word: '假货', createdAt: new Date().toISOString() },
  { id: wordIdCounter++, word: '辱骂', createdAt: new Date().toISOString() }
]

const DEFAULT_TEMPLATES: ReplyTemplate[] = [
  {
    id: templateIdCounter++,
    title: '感谢好评',
    content: '感谢您的好评与支持！我们会继续努力，为您提供更优质的游览体验。',
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString()
  },
  {
    id: templateIdCounter++,
    title: '致歉与改进',
    content: '非常抱歉给您带来不佳体验，您反馈的问题我们已记录并将尽快整改，期待再次为您服务。',
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString()
  },
  {
    id: templateIdCounter++,
    title: '欢迎再来',
    content: '感谢您的到访，期待您再次光临黄山，祝您生活愉快！',
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString()
  }
]

const load = <T>(key: string, fallback: T): T => getStorage<T>(key, fallback)
const save = (key: string, data: unknown) => localStorage.setItem(key, JSON.stringify(data))

const ensureSeed = () => {
  if (!localStorage.getItem(WORDS_KEY)) save(WORDS_KEY, DEFAULT_WORDS)
  if (!localStorage.getItem(TEMPLATES_KEY)) save(TEMPLATES_KEY, DEFAULT_TEMPLATES)
}
ensureSeed()

const migrateReviews = (list: any[]): Review[] => {
  let changed = false
  const normalized = list.map((r) => {
    const hasGovernance = r.sensitiveHit !== undefined && r.handleStatus !== undefined
    const hasDistribution = r.featured !== undefined && r.helpfulCount !== undefined
    if (r.status && r.tags !== undefined && r.officialReply !== undefined && hasGovernance && hasDistribution) return r as Review
    changed = true
    return {
      id: r.id,
      userId: r.userId,
      username: r.username,
      attractionId: r.attractionId,
      attractionName: r.attractionName,
      rating: r.rating,
      content: r.content,
      status: r.status || 'APPROVED',
      tags: Array.isArray(r.tags) ? r.tags : [],
      officialReply: r.officialReply ?? null,
      officialRepliedAt: r.officialRepliedAt ?? null,
      orderId: r.orderId ?? null,
      sensitiveHit: r.sensitiveHit ?? false,
      handleStatus: r.handleStatus ?? (r.rating <= 2 ? 'PENDING' : null),
      handler: r.handler ?? null,
      handleNote: r.handleNote ?? null,
      handledAt: r.handledAt ?? null,
      featured: r.featured ?? false,
      featuredWeight: r.featuredWeight ?? 100,
      featuredPosition: r.featuredPosition ?? 'DETAIL',
      helpfulCount: r.helpfulCount ?? 0,
      pointsAwarded: r.pointsAwarded ?? 0,
      createdAt: r.createdAt
    } as Review
  })
  if (changed) save(REVIEWS_KEY, normalized)
  return normalized
}

/**
 * 质量分计算（独立模块，不放在页面组件里）
 * 规则（满分 100）：
 *  - 评分权重：评分 * 10，上限 50
 *  - 正文长度：每 50 字 +5，上限 20
 *  - 标签数：每个标签 +5，上限 15
 *  - 有用数：每个 +2，上限 15
 * 用于精选候选排序与内容分发
 */
export const calculateQualityScore = (review: Pick<Review, 'rating' | 'content' | 'tags' | 'helpfulCount'>): number => {
  let score = 0
  score += Math.min(review.rating * 10, 50)
  const len = review.content?.length || 0
  score += Math.min(Math.floor(len / 50) * 5, 20)
  const tagCount = Array.isArray(review.tags) ? review.tags.length : 0
  score += Math.min(tagCount * 5, 15)
  const helpful = review.helpfulCount || 0
  score += Math.min(helpful * 2, 15)
  return Math.round(score * 10) / 10
}

export const validateRating = (rating: unknown): { valid: boolean; message: string } => {
  if (rating === null || rating === undefined || rating === '') {
    return { valid: false, message: '请选择评分' }
  }
  const num = Number(rating)
  if (!Number.isInteger(num)) {
    return { valid: false, message: '评分必须为整数' }
  }
  if (num < 1 || num > 5) {
    return { valid: false, message: '评分必须在1到5之间' }
  }
  return { valid: true, message: '' }
}

export const calculateAverageRating = (reviews: Review[]): number => {
  if (!reviews || reviews.length === 0) return 0
  const sum = reviews.reduce((acc, r) => acc + r.rating, 0)
  return Math.round((sum / reviews.length) * 10) / 10
}

export const calculateDistribution = (reviews: Review[]): number[] => {
  const dist = [0, 0, 0, 0, 0]
  if (!reviews) return dist
  reviews.forEach((r) => {
    if (r.rating >= 1 && r.rating <= 5) dist[r.rating - 1]++
  })
  return dist
}

const containsSensitive = (content: string, words: SensitiveWord[]): string | null => {
  const lower = content.toLowerCase()
  for (const w of words) {
    if (w.word && lower.includes(w.word.toLowerCase())) return w.word
  }
  return null
}

const findUserOrder = (userId: number, attractionName: string): string | null => {
  const orders = getStorage<any[]>('all_orders', [])
  const match = orders.find(
    (o) => o.user && o.spot === attractionName && String(o.user) === String(userId)
  )
  return match ? match.orderId : null
}

export const useReview = () => {
  const reviews = ref<Review[]>(migrateReviews(load<any[]>(REVIEWS_KEY, [])))
  const reports = ref<ReviewReport[]>(load<ReviewReport[]>(REPORTS_KEY, []))
  const templates = ref<ReplyTemplate[]>(load<ReplyTemplate[]>(TEMPLATES_KEY, DEFAULT_TEMPLATES))
  const words = ref<SensitiveWord[]>(load<SensitiveWord[]>(WORDS_KEY, DEFAULT_WORDS))
  const tasks = ref<ReputationTask[]>(load<ReputationTask[]>(TASKS_KEY, []))
  const notifications = ref<AppNotification[]>(load<AppNotification[]>(NOTIFICATIONS_KEY, []))
  const pointRecords = ref<PointRecord[]>(load<PointRecord[]>(POINTS_KEY, []))

  const persistReviews = () => save(REVIEWS_KEY, reviews.value)
  const persistReports = () => save(REPORTS_KEY, reports.value)
  const persistTemplates = () => save(TEMPLATES_KEY, templates.value)
  const persistWords = () => save(WORDS_KEY, words.value)
  const persistTasks = () => save(TASKS_KEY, tasks.value)
  const persistNotifications = () => save(NOTIFICATIONS_KEY, notifications.value)
  const persistPoints = () => save(POINTS_KEY, pointRecords.value)

  const refresh = () => {
    reviews.value = migrateReviews(load<any[]>(REVIEWS_KEY, []))
    reports.value = load<ReviewReport[]>(REPORTS_KEY, [])
    templates.value = load<ReplyTemplate[]>(TEMPLATES_KEY, DEFAULT_TEMPLATES)
    words.value = load<SensitiveWord[]>(WORDS_KEY, DEFAULT_WORDS)
    tasks.value = load<ReputationTask[]>(TASKS_KEY, [])
    notifications.value = load<AppNotification[]>(NOTIFICATIONS_KEY, [])
    pointRecords.value = load<PointRecord[]>(POINTS_KEY, [])
  }

  const getApprovedByAttraction = (attractionId: number): Review[] => {
    return reviews.value
      .filter((r) => r.attractionId === attractionId && r.status === 'APPROVED')
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  }

  const getByUser = (userId: number): Review[] => {
    return reviews.value
      .filter((r) => r.userId === userId)
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  }

  const getAttractionStats = (attractionId: number): ReviewStats => {
    const list = getApprovedByAttraction(attractionId)
    return {
      averageRating: calculateAverageRating(list),
      count: list.length,
      distribution: calculateDistribution(list)
    }
  }

  const hasUserReviewed = (userId: number, attractionId: number): boolean => {
    return reviews.value.some((r) => r.userId === userId && r.attractionId === attractionId)
  }

  const addReview = (data: {
    userId: number
    username: string
    attractionId: number
    attractionName: string
    rating: number
    content: string
    tags?: string[]
  }): { success: boolean; message: string; review?: Review; blocked?: boolean } => {
    const ratingCheck = validateRating(data.rating)
    if (!ratingCheck.valid) return { success: false, message: ratingCheck.message }
    if (!data.content || !data.content.trim()) return { success: false, message: '请填写评价内容' }
    if (data.content.length > 2000) return { success: false, message: '评价内容不能超过2000个字符' }
    if (hasUserReviewed(data.userId, data.attractionId)) {
      return { success: false, message: '您已评价过该景点' }
    }

    const hit = containsSensitive(data.content, words.value)
    const status: ReviewStatus = hit ? 'PENDING' : 'APPROVED'

    const newReview: Review = {
      id: reviewIdCounter++,
      userId: data.userId,
      username: data.username,
      attractionId: data.attractionId,
      attractionName: data.attractionName,
      rating: data.rating,
      content: data.content.trim(),
      status,
      tags: data.tags || [],
      officialReply: null,
      officialRepliedAt: null,
      orderId: findUserOrder(data.userId, data.attractionName),
      sensitiveHit: !!hit,
      handleStatus: data.rating <= 2 ? 'PENDING' : null,
      handler: null,
      handleNote: null,
      handledAt: null,
      featured: false,
      featuredWeight: 100,
      featuredPosition: 'DETAIL',
      helpfulCount: 0,
      pointsAwarded: 0,
      createdAt: new Date().toISOString()
    }

    reviews.value.unshift(newReview)
    persistReviews()

    if (status === 'APPROVED') {
      awardPointsForReview(newReview)
    }

    if (hit) {
      return {
        success: true,
        blocked: true,
        message: `提交成功，内容含敏感词「${hit}」，已进入待审核状态`,
        review: newReview
      }
    }
    return { success: true, message: '评价提交成功', review: newReview }
  }

  const deleteReview = (reviewId: number, userId: number): { success: boolean; message: string } => {
    const idx = reviews.value.findIndex((r) => r.id === reviewId)
    if (idx === -1) return { success: false, message: '评价不存在' }
    if (reviews.value[idx].userId !== userId) return { success: false, message: '无权删除他人评价' }
    reviews.value.splice(idx, 1)
    persistReviews()
    return { success: true, message: '评价已删除' }
  }

  const queryReviews = (q: ReviewQuery) => {
    let list = [...reviews.value]
    if (q.attractionId) list = list.filter((r) => r.attractionId === q.attractionId)
    if (q.rating) list = list.filter((r) => r.rating === q.rating)
    if (q.status) list = list.filter((r) => r.status === q.status)
    if (q.tag) list = list.filter((r) => (r.tags || []).includes(q.tag as string))
    if (q.startTime) list = list.filter((r) => new Date(r.createdAt) >= new Date(q.startTime!))
    if (q.endTime) {
      const end = new Date(q.endTime)
      end.setHours(23, 59, 59, 999)
      list = list.filter((r) => new Date(r.createdAt) <= end)
    }
    list.sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
    const total = list.length
    const start = (q.page - 1) * q.pageSize
    const paged = list.slice(start, start + q.pageSize)
    return { list: paged, total, page: q.page, pageSize: q.pageSize }
  }

  const approve = (id: number) => {
    const r = reviews.value.find((x) => x.id === id)
    if (r) {
      r.status = 'APPROVED'
      persistReviews()
      if (!r.pointsAwarded) awardPointsForReview(r)
    }
  }

  const hide = (id: number) => {
    const r = reviews.value.find((x) => x.id === id)
    if (r) {
      r.status = 'HIDDEN'
      r.featured = false
      r.officialReply = null
      r.officialRepliedAt = null
      persistReviews()
    }
  }

  const batchApprove = (ids: number[]) => {
    ids.forEach((id) => {
      const r = reviews.value.find((x) => x.id === id)
      if (r) r.status = 'APPROVED'
    })
    persistReviews()
  }

  const batchHide = (ids: number[]) => {
    ids.forEach((id) => {
      const r = reviews.value.find((x) => x.id === id)
      if (r) {
        r.status = 'HIDDEN'
        r.featured = false
        r.officialReply = null
        r.officialRepliedAt = null
      }
    })
    persistReviews()
  }

  const reply = (id: number, content: string): { success: boolean; message: string } => {
    if (!content || !content.trim()) return { success: false, message: '回复内容不能为空' }
    const r = reviews.value.find((x) => x.id === id)
    if (!r) return { success: false, message: '评价不存在' }
    if (r.status !== 'APPROVED') return { success: false, message: '仅已通过的评价可官方回复' }
    r.officialReply = content.trim()
    r.officialRepliedAt = new Date().toISOString()
    persistReviews()
    addNotification({
      userId: r.userId,
      title: '您的评价收到官方回复',
      content: `您对「${r.attractionName}」的评价有了新的官方回复，快去看看吧。`,
      type: 'REPLY',
      relatedId: r.id
    })
    return { success: true, message: '回复成功' }
  }

  const updateTags = (id: number, tags: string[]) => {
    const r = reviews.value.find((x) => x.id === id)
    if (r) {
      r.tags = tags
      persistReviews()
    }
  }

  const adminDelete = (id: number) => {
    reviews.value = reviews.value.filter((r) => r.id !== id)
    persistReviews()
  }

  const addReport = (data: {
    reviewId: number
    reporterId: number
    reporterName: string
    reason: string
  }): { success: boolean; message: string } => {
    if (!reviews.value.some((r) => r.id === data.reviewId)) {
      return { success: false, message: '被举报评价不存在' }
    }
    reports.value.unshift({
      id: reportIdCounter++,
      reviewId: data.reviewId,
      reporterId: data.reporterId,
      reporterName: data.reporterName,
      reason: data.reason,
      status: 'PENDING',
      handleNote: null,
      createdAt: new Date().toISOString(),
      handledAt: null
    })
    persistReports()
    return { success: true, message: '举报已提交，我们将尽快处理' }
  }

  const getReports = (status?: string) => {
    if (!status) return reports.value
    return reports.value.filter((r) => r.status === status)
  }

  const rejectReport = (id: number, note: string) => {
    const r = reports.value.find((x) => x.id === id)
    if (r) {
      r.status = 'REJECTED'
      r.handleNote = note
      r.handledAt = new Date().toISOString()
      persistReports()
    }
  }

  const resolveReport = (id: number, note: string) => {
    const r = reports.value.find((x) => x.id === id)
    if (r) {
      r.status = 'RESOLVED'
      r.handleNote = note
      r.handledAt = new Date().toISOString()
      hide(r.reviewId)
      persistReports()
    }
  }

  const getTemplates = () => templates.value
  const addTemplate = (title: string, content: string): { success: boolean; message: string } => {
    if (!title.trim()) return { success: false, message: '标题不能为空' }
    if (!content.trim()) return { success: false, message: '内容不能为空' }
    templates.value.unshift({
      id: templateIdCounter++,
      title: title.trim(),
      content: content.trim(),
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString()
    })
    persistTemplates()
    return { success: true, message: '模板已添加' }
  }
  const updateTemplate = (id: number, title: string, content: string) => {
    const t = templates.value.find((x) => x.id === id)
    if (t) {
      t.title = title
      t.content = content
      t.updatedAt = new Date().toISOString()
      persistTemplates()
    }
  }
  const deleteTemplate = (id: number) => {
    templates.value = templates.value.filter((t) => t.id !== id)
    persistTemplates()
  }

  const getWords = () => words.value
  const addWord = (word: string): { success: boolean; message: string } => {
    const w = word.trim()
    if (!w) return { success: false, message: '敏感词不能为空' }
    if (words.value.some((x) => x.word === w)) return { success: false, message: '敏感词已存在' }
    words.value.unshift({ id: wordIdCounter++, word: w, createdAt: new Date().toISOString() })
    persistWords()
    return { success: true, message: '已添加' }
  }
  const deleteWord = (id: number) => {
    words.value = words.value.filter((w) => w.id !== id)
    persistWords()
  }

  const exportCsv = (q: Omit<ReviewQuery, 'page' | 'pageSize'>): string => {
    const { list } = queryReviews({ ...q, page: 1, pageSize: 100000 })
    const header = 'ID,用户,景点,评分,状态,标签,评价内容,官方回复,关联订单,创建时间'
    const esc = (v: string | number | null | undefined) => {
      if (v === null || v === undefined) return ''
      const s = String(v)
      if (s.includes(',') || s.includes('"') || s.includes('\n')) {
        return '"' + s.replace(/"/g, '""') + '"'
      }
      return s
    }
    const statusMap: Record<ReviewStatus, string> = {
      PENDING: '待审',
      APPROVED: '已通过',
      HIDDEN: '已隐藏'
    }
    const rows = list.map((r) =>
      [
        r.id,
        esc(r.username),
        esc(r.attractionName),
        r.rating,
        statusMap[r.status],
        esc((r.tags || []).join('/')),
        esc(r.content),
        esc(r.officialReply),
        esc(r.orderId),
        esc(r.createdAt)
      ].join(',')
    )
    return '\uFEFF' + [header, ...rows].join('\n')
  }

  const downloadCsv = (q: Omit<ReviewQuery, 'page' | 'pageSize'>, filename = 'reviews.csv') => {
    const csv = exportCsv(q)
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = filename
    link.click()
    URL.revokeObjectURL(url)
  }

  const weeklyReports = ref<WeeklyReport[]>(load<WeeklyReport[]>(WEEKLY_KEY, []))
  const persistWeekly = () => save(WEEKLY_KEY, weeklyReports.value)

  const inRange = (iso: string, start: Date, end: Date) => {
    const d = new Date(iso)
    return d >= start && d <= end
  }

  const getDashboard = (days: number) => {
    const end = new Date()
    end.setHours(23, 59, 59, 999)
    const start = new Date(end)
    start.setDate(start.getDate() - (days - 1))
    start.setHours(0, 0, 0, 0)

    const inRangeList = reviews.value.filter((r) => inRange(r.createdAt, start, end))
    const dates: string[] = []
    const counts: number[] = []
    const avgs: number[] = []
    for (let i = days - 1; i >= 0; i--) {
      const day = new Date(end)
      day.setDate(day.getDate() - i)
      day.setHours(0, 0, 0, 0)
      const dayEnd = new Date(day)
      dayEnd.setHours(23, 59, 59, 999)
      dates.push(`${day.getMonth() + 1}/${day.getDate()}`)
      const dayReviews = inRangeList.filter((r) => inRange(r.createdAt, day, dayEnd))
      counts.push(dayReviews.length)
      avgs.push(dayReviews.length ? Math.round(dayReviews.reduce((s, r) => s + r.rating, 0) / dayReviews.length * 10) / 10 : 0)
    }

    const pendingCount = reviews.value.filter((r) => r.status === 'PENDING').length
    const hiddenCount = reviews.value.filter((r) => r.status === 'HIDDEN').length
    const sensitiveHits = reviews.value.filter((r) => r.sensitiveHit).length
    const negativePending = reviews.value.filter((r) => r.rating <= 2 && r.handleStatus !== 'CLOSED').length
    const reportPending = reports.value.filter((r) => r.status === 'PENDING').length

    const tagDistribution: Record<string, number> = {}
    REVIEW_TAGS.forEach((t) => (tagDistribution[t] = 0))
    reviews.value.forEach((r) => (r.tags || []).forEach((t) => { if (tagDistribution[t] !== undefined) tagDistribution[t]++ }))

    return {
      dates, counts, averages: avgs,
      totalInRange: inRangeList.length,
      pendingCount, hiddenCount, sensitiveHits, negativePending, reportPending,
      tagDistribution
    }
  }

  const getRanking = (sortBy: 'average' | 'count' | 'positiveRate', startTime?: string, endTime?: string) => {
    const start = startTime ? new Date(startTime) : null
    const end = endTime ? new Date(endTime + 'T23:59:59') : null
    const approved = reviews.value.filter((r) => {
      if (r.status !== 'APPROVED') return false
      if (start && new Date(r.createdAt) < start) return false
      if (end && new Date(r.createdAt) > end) return false
      return true
    })
    const map = new Map<number, { attractionId: number; attractionName: string; reviews: Review[] }>()
    approved.forEach((r) => {
      if (!map.has(r.attractionId)) map.set(r.attractionId, { attractionId: r.attractionId, attractionName: r.attractionName, reviews: [] })
      map.get(r.attractionId)!.reviews.push(r)
    })
    const list = Array.from(map.values()).map((g) => {
      const avg = g.reviews.reduce((s, r) => s + r.rating, 0) / g.reviews.length
      const positive = g.reviews.filter((r) => r.rating >= 4).length
      return {
        attractionId: g.attractionId,
        attractionName: g.attractionName,
        averageRating: Math.round(avg * 10) / 10,
        reviewCount: g.reviews.length,
        positiveRate: g.reviews.length ? Math.round((positive / g.reviews.length) * 1000) / 10 : 0
      }
    })
    list.sort((a, b) => {
      if (sortBy === 'count') return b.reviewCount - a.reviewCount
      if (sortBy === 'positiveRate') return b.positiveRate - a.positiveRate
      return b.averageRating - a.averageRating
    })
    return list
  }

  const getNegativeReviews = (handleStatus?: string) => {
    return reviews.value
      .filter((r) => r.rating <= 2)
      .filter((r) => !handleStatus || r.handleStatus === handleStatus || (handleStatus === 'PENDING' && !r.handleStatus))
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  }

  const assignHandler = (reviewId: number, handler: string) => {
    const r = reviews.value.find((x) => x.id === reviewId)
    if (r) {
      r.handler = handler
      if (!r.handleStatus || r.handleStatus === 'PENDING') r.handleStatus = 'PROCESSING'
      persistReviews()
    }
  }

  const updateHandleStatus = (reviewId: number, handleStatus: HandleStatus, handleNote?: string) => {
    const r = reviews.value.find((x) => x.id === reviewId)
    if (r) {
      r.handleStatus = handleStatus
      if (handleNote !== undefined) r.handleNote = handleNote
      if (handleStatus === 'CLOSED') r.handledAt = new Date().toISOString()
      persistReviews()
    }
  }

  const getMonday = (d: Date) => {
    const date = new Date(d)
    const day = date.getDay()
    const diff = date.getDate() - day + (day === 0 ? -6 : 1)
    date.setDate(diff)
    date.setHours(0, 0, 0, 0)
    return date
  }

  const generateWeeklyReport = (weekStartDate?: Date): WeeklyReport => {
    const weekStart = weekStartDate ? getMonday(weekStartDate) : getMonday(new Date())
    const weekEnd = new Date(weekStart)
    weekEnd.setDate(weekEnd.getDate() + 6)
    weekEnd.setHours(23, 59, 59, 999)

    const inWeek = reviews.value.filter((r) => inRange(r.createdAt, weekStart, weekEnd))
    const prevStart = new Date(weekStart)
    prevStart.setDate(prevStart.getDate() - 7)
    const prevEnd = new Date(weekStart)
    prevEnd.setSeconds(-1)
    const prevWeek = reviews.value.filter((r) => inRange(r.createdAt, prevStart, prevEnd))

    const avg = inWeek.length ? inWeek.reduce((s, r) => s + r.rating, 0) / inWeek.length : 0
    const prevAvg = prevWeek.length ? prevWeek.reduce((s, r) => s + r.rating, 0) / prevWeek.length : 0
    const sensitiveHits = inWeek.filter((r) => r.sensitiveHit).length
    const negatives = inWeek.filter((r) => r.rating <= 2)
    const negClosed = negatives.filter((r) => r.handleStatus === 'CLOSED').length
    const closeRate = negatives.length ? Math.round((negClosed / negatives.length) * 1000) / 10 : 100

    const summary = `本周共收到评价 ${inWeek.length} 条，平均分 ${avg.toFixed(1)}` +
      (prevWeek.length ? `（环比${avg >= prevAvg ? '上升' : '下降'} ${Math.abs(avg - prevAvg).toFixed(1)} 分）` : '') +
      `。敏感词命中 ${sensitiveHits} 次。差评 ${negatives.length} 条，已闭环 ${negClosed} 条。`

    const existing = weeklyReports.value.find((w) => w.weekStart === weekStart.toISOString().slice(0, 10))
    const report: WeeklyReport = {
      id: existing?.id || weeklyIdCounter++,
      weekStart: weekStart.toISOString().slice(0, 10),
      weekEnd: weekEnd.toISOString().slice(0, 10),
      weekLabel: `${weekStart.toISOString().slice(0, 10)} ~ ${weekEnd.toISOString().slice(0, 10)}`,
      reviewCount: inWeek.length,
      avgRating: Math.round(avg * 10) / 10,
      prevAvgRating: Math.round(prevAvg * 10) / 10,
      newReports: reports.value.filter((rp) => inRange(rp.createdAt, weekStart, weekEnd)).length,
      sensitiveHits,
      negativeCount: negatives.length,
      negativeClosed: negClosed,
      closeRate,
      summary,
      createdAt: existing?.createdAt || new Date().toISOString()
    }
    if (existing) {
      Object.assign(existing, report)
    } else {
      weeklyReports.value.unshift(report)
    }
    persistWeekly()
    return report
  }

  const getWeeklyReports = () => {
    return [...weeklyReports.value].sort((a, b) => b.weekStart.localeCompare(a.weekStart))
  }

  const exportWeeklyMarkdown = (report: WeeklyReport): string => {
    return `# 评价运营周报（${report.weekLabel}）

## 核心指标

- 评价总量：${report.reviewCount} 条
- 平均评分：${report.avgRating} 分${report.prevAvgRating ? `（较上周 ${report.avgRating >= report.prevAvgRating ? '+' : ''}${(report.avgRating - report.prevAvgRating).toFixed(1)}）` : ''}
- 新增举报：${report.newReports} 条
- 敏感词命中：${report.sensitiveHits} 次
- 差评数量：${report.negativeCount} 条
- 差评闭环率：${report.closeRate}%

## 总结

${report.summary}
`
  }

  const awardPointsForReview = (review: Review) => {
    let points = 20 + review.rating * 5
    if (review.tags && review.tags.length > 0) points += 10
    const record: PointRecord = {
      id: pointIdCounter++,
      userId: review.userId,
      reviewId: review.id,
      points,
      reason: '评价通过奖励',
      type: 'REVIEW_APPROVED',
      createdAt: new Date().toISOString()
    }
    pointRecords.value.unshift(record)
    persistPoints()
    review.pointsAwarded = points
    addNotification({
      userId: review.userId,
      title: '积分到账',
      content: `恭喜！您的评价已通过审核，获得 ${points} 积分。`,
      type: 'POINTS',
      relatedId: review.id
    })
  }

  const setFeatured = (id: number, featured: boolean, weight = 100, position: FeaturedPosition = 'DETAIL') => {
    const r = reviews.value.find((x) => x.id === id)
    if (!r) return { success: false, message: '评价不存在' }
    if (featured && r.status !== 'APPROVED') {
      return { success: false, message: '仅已通过评价可设为精选' }
    }
    r.featured = featured
    r.featuredWeight = weight
    r.featuredPosition = featured ? position : 'DETAIL'
    persistReviews()
    if (featured) {
      addNotification({
        userId: r.userId,
        title: '您的评价被设为精选',
        content: `您对「${r.attractionName}」的评价已被官方选为精选评价，感谢您的分享！`,
        type: 'FEATURED',
        relatedId: r.id
      })
    }
    return { success: true, message: featured ? '已设为精选' : '已取消精选' }
  }

  const getFeaturedReviews = (position?: FeaturedPosition, tag?: string): Review[] => {
    return reviews.value
      .filter((r) => r.featured && r.status === 'APPROVED')
      .filter((r) => !position || position === 'ALL' || r.featuredPosition === position || r.featuredPosition === 'ALL')
      .filter((r) => !tag || (r.tags || []).includes(tag))
      .sort((a, b) => {
        if (b.featuredWeight !== a.featuredWeight) return b.featuredWeight - a.featuredWeight
        return calculateQualityScore(b) - calculateQualityScore(a)
      })
  }

  const incrementHelpful = (id: number, userId: number): { success: boolean; message: string } => {
    const r = reviews.value.find((x) => x.id === id)
    if (!r) return { success: false, message: '评价不存在' }
    if (r.userId === userId) return { success: false, message: '不能给自己的评价点有用' }
    const helpfulKey = `helpful_${userId}_${id}`
    if (localStorage.getItem(helpfulKey)) return { success: false, message: '您已点过有用' }
    r.helpfulCount = (r.helpfulCount || 0) + 1
    localStorage.setItem(helpfulKey, '1')
    persistReviews()
    return { success: true, message: '感谢反馈' }
  }

  const getQualityScore = (id: number): number => {
    const r = reviews.value.find((x) => x.id === id)
    return r ? calculateQualityScore(r) : 0
  }

  const getTasks = (): ReputationTask[] => {
    return [...tasks.value].sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  }

  const createTask = (data: Omit<ReputationTask, 'id' | 'createdAt' | 'status'> & { status?: ReputationTask['status']; targetAvgRating?: number | null; targetPositiveRate?: number | null }): ReputationTask => {
    const task: ReputationTask = {
      id: taskIdCounter++,
      ...data,
      status: data.status || 'IN_PROGRESS',
      createdAt: new Date().toISOString()
    }
    tasks.value.unshift(task)
    persistTasks()
    addNotification({
      userId: null,
      targetRole: 'ADMIN',
      title: '新的口碑改善任务',
      content: `针对景点「${task.attractionName}」创建了改善任务：${task.title}`,
      type: 'TASK',
      relatedId: task.id
    })
    return task
  }

  const updateTask = (id: number, data: Partial<ReputationTask>) => {
    const t = tasks.value.find((x) => x.id === id)
    if (t) {
      Object.assign(t, data)
      persistTasks()
    }
  }

  const deleteTask = (id: number) => {
    tasks.value = tasks.value.filter((t) => t.id !== id)
    persistTasks()
  }

  const getTaskProgress = (taskId: number) => {
    const task = tasks.value.find((t) => t.id === taskId)
    if (!task) return null
    const approved = reviews.value.filter((r) => r.attractionId === task.attractionId && r.status === 'APPROVED')
    const avg = approved.length ? Math.round(approved.reduce((s, r) => s + r.rating, 0) / approved.length * 10) / 10 : 0
    const positive = approved.filter((r) => r.rating >= 4).length
    const positiveRate = approved.length ? Math.round((positive / approved.length) * 1000) / 10 : 0
    const negativeOpen = reviews.value.filter(
      (r) => r.attractionId === task.attractionId && r.rating <= 2 && r.handleStatus !== 'CLOSED'
    ).length
    const overdue = task.deadline && new Date(task.deadline) < new Date() && task.status !== 'COMPLETED'
    return {
      task,
      currentAvg: avg,
      currentPositiveRate: positiveRate,
      negativeOpen,
      overdue,
      avgReached: task.targetAvgRating != null && avg >= task.targetAvgRating,
      rateReached: task.targetPositiveRate != null && positiveRate >= task.targetPositiveRate
    }
  }

  const addNotification = (data: {
    userId: number | null
    targetRole?: 'USER' | 'ADMIN'
    title: string
    content: string
    type: string
    relatedId?: number | null
  }) => {
    notifications.value.unshift({
      id: notificationIdCounter++,
      userId: data.userId,
      targetRole: data.targetRole || (data.userId != null ? 'USER' : 'ADMIN'),
      title: data.title,
      content: data.content,
      type: data.type,
      isRead: false,
      relatedId: data.relatedId || null,
      createdAt: new Date().toISOString()
    })
    persistNotifications()
  }

  const getUserNotifications = (userId: number): AppNotification[] => {
    return notifications.value
      .filter((n) => n.userId === userId)
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  }

  const getAdminNotifications = (): AppNotification[] => {
    return notifications.value
      .filter((n) => n.targetRole === 'ADMIN')
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  }

  const getUserUnreadCount = (userId: number): number => {
    return notifications.value.filter((n) => n.userId === userId && !n.isRead).length
  }

  const getAdminUnreadCount = (): number => {
    return notifications.value.filter((n) => n.targetRole === 'ADMIN' && !n.isRead).length
  }

  const markNotificationRead = (id: number) => {
    const n = notifications.value.find((x) => x.id === id)
    if (n) {
      n.isRead = true
      persistNotifications()
    }
  }

  const markAllUserRead = (userId: number) => {
    notifications.value.forEach((n) => {
      if (n.userId === userId) n.isRead = true
    })
    persistNotifications()
  }

  const markAllAdminRead = () => {
    notifications.value.forEach((n) => {
      if (n.targetRole === 'ADMIN') n.isRead = true
    })
    persistNotifications()
  }

  const getPointRecords = (userId: number): PointRecord[] => {
    return pointRecords.value
      .filter((p) => p.userId === userId)
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  }

  const getTotalPoints = (userId: number): number => {
    return pointRecords.value.filter((p) => p.userId === userId).reduce((s, p) => s + p.points, 0)
  }

  const seedDemoData = () => {
    if (localStorage.getItem(SEEDED_KEY)) return
    const attractions = [
      { id: 1, name: '迎客松' }, { id: 2, name: '西海大峡谷' }, { id: 3, name: '光明顶' },
      { id: 4, name: '宏村' }, { id: 5, name: '莲花峰' }
    ]
    const users = [
      { id: 101, name: '山风徐来' }, { id: 102, name: '云海行者' }, { id: 103, name: '松间月' },
      { id: 104, name: '徽州客' }, { id: 105, name: '青石阶' }, { id: 106, name: '日出捕手' },
      { id: 107, name: '雾里看花' }, { id: 108, name: '背包客阿明' }, { id: 109, name: '烟雨平生' },
      { id: 110, name: '登高望远' }
    ]
    const sampleContents: Record<number, string[]> = {
      5: ['黄山奇松名不虚传，迎客松姿态优美，值得一去！', '风景绝好，空气清新，全家玩得很开心。', '非常震撼，大自然的鬼斧神工，推荐。', '日出时分的迎客松最美，强烈推荐早到。', '服务很周到，讲解员专业。'],
      4: ['峡谷幽深，云雾缭绕，步行道修得很好。', '风景超棒但交通不太方便，接驳车等了很久。', '梦幻景区名不虚传，就是太累了。', '西海大峡谷值得一来，山体壮观。', '体验很好，下次还会再来。'],
      3: ['光明顶看日出云海一绝，就是人太多。', '海拔高风大，注意保暖，风景值得。', '山顶视野开阔，360度观景很赞。', '等日出等了两小时，看到云海值了。', '性价比很高，免费景点。'],
      2: ['宏村徽派建筑很美，写生的好地方。', '餐饮一般，价格偏贵，但古村落有韵味。', '南湖月沼很漂亮，适合拍照。', '商业化有点重，但整体值得。', '导游讲解到位，了解了很多徽文化。'],
      1: ['莲花峰险峻，攀登有挑战，风景绝美。', '排队时间太长，限流体验不好。', '最高点俯瞰群山，心旷神怡。', '路很陡，老人小孩不建议。', '风景满分，服务也跟得上。']
    }
    const tagPool = [['风景'], ['风景', '体验'], ['交通'], ['风景', '性价比'], ['服务'], ['餐饮'], ['风景', '交通'], ['体验', '服务']]

    const now = Date.now()
    const day = 86400000
    const seeded: Review[] = []
    let rid = reviewIdCounter + 100000

    attractions.forEach((attr, ai) => {
      const contents = sampleContents[attr.id === 1 ? 1 : attr.id === 2 ? 2 : attr.id === 3 ? 3 : attr.id === 4 ? 4 : 5]
      contents.forEach((content, ci) => {
        const rating = ci === 1 && (ai === 1 || ai === 4) ? 2 : ci === 2 && ai === 1 ? 1 : (ci >= 3 ? 4 : 5)
        const daysAgo = (ai * 3 + ci * 2) % 28
        const isSensitive = content.includes('垃圾') || content.includes('骗子')
        const status: ReviewStatus = isSensitive ? 'PENDING' : (rating <= 2 ? 'APPROVED' : 'APPROVED')
        seeded.push({
          id: rid++,
          userId: users[(ai + ci) % users.length].id,
          username: users[(ai + ci) % users.length].name,
          attractionId: attr.id,
          attractionName: attr.name,
          rating,
          content,
          status,
          tags: tagPool[(ai + ci) % tagPool.length],
          officialReply: rating >= 4 && ci % 2 === 0 ? '感谢您的好评与支持，欢迎再次光临黄山！' : null,
          officialRepliedAt: rating >= 4 && ci % 2 === 0 ? new Date(now - (daysAgo - 1) * day).toISOString() : null,
          orderId: `ORD-${10000 + ai * 10 + ci}`,
          sensitiveHit: isSensitive,
          handleStatus: rating <= 2 ? (ci % 3 === 0 ? 'CLOSED' : 'PENDING') : null,
          handler: rating <= 2 && ci % 3 === 0 ? '客服小王' : null,
          handleNote: rating <= 2 && ci % 3 === 0 ? '已联系游客致歉并补偿索道票' : null,
          handledAt: rating <= 2 && ci % 3 === 0 ? new Date(now - (daysAgo - 2) * day).toISOString() : null,
          featured: false,
          featuredWeight: 100,
          featuredPosition: 'DETAIL',
          helpfulCount: 0,
          pointsAwarded: 0,
          createdAt: new Date(now - daysAgo * day).toISOString()
        })
      })
    })

    const sensitiveReview = seeded.find((r) => r.rating <= 2)
    if (sensitiveReview) {
      reports.value.unshift({
        id: reportIdCounter + 50000,
        reviewId: sensitiveReview.id,
        reporterId: 105,
        reporterName: '青石阶',
        reason: '人身攻击/辱骂',
        status: 'PENDING',
        handleNote: null,
        createdAt: new Date(now - 2 * day).toISOString(),
        handledAt: null
      })
    }

    const existing = load<Review[]>(REVIEWS_KEY, [])
    const merged = [...seeded, ...existing]
    reviews.value = merged
    persistReviews()
    persistReports()
    localStorage.setItem(SEEDED_KEY, '1')
  }

  const seedV4Data = () => {
    if (localStorage.getItem(SEEDED_V4_KEY)) return
    const allReviews = reviews.value
    const approved = allReviews.filter((r) => r.status === 'APPROVED')
    const highQuality = [...approved].sort((a, b) => calculateQualityScore(b) - calculateQualityScore(a)).slice(0, 6)
    highQuality.forEach((r, idx) => {
      r.featured = true
      r.featuredWeight = 100 - idx * 10
      r.featuredPosition = idx < 3 ? 'ALL' : 'DETAIL'
    })
    approved.forEach((r, idx) => {
      r.helpfulCount = (idx * 7 + 3) % 25
      if (!r.pointsAwarded) {
        const points = 20 + r.rating * 5 + (r.tags.length > 0 ? 10 : 0)
        r.pointsAwarded = points
        pointRecords.value.unshift({
          id: pointIdCounter++,
          userId: r.userId,
          reviewId: r.id,
          points,
          reason: '评价通过奖励',
          type: 'REVIEW_APPROVED',
          createdAt: r.createdAt
        })
      }
    })
    persistReviews()
    persistPoints()

    if (tasks.value.length === 0) {
      tasks.value.push({
        id: taskIdCounter++,
        attractionId: 1,
        attractionName: '迎客松',
        title: '提升迎客松景区服务口碑',
        description: '针对排队时间长、讲解不足的反馈，优化导览服务。',
        targetAvgRating: 4.8,
        targetPositiveRate: 90,
        deadline: new Date(Date.now() + 14 * 86400000).toISOString().slice(0, 10),
        owner: '客服小王',
        status: 'IN_PROGRESS',
        createdAt: new Date(Date.now() - 3 * 86400000).toISOString()
      })
      persistTasks()
    }

    if (notifications.value.filter((n) => n.targetRole === 'ADMIN').length === 0) {
      addNotification({
        userId: null,
        targetRole: 'ADMIN',
        title: '欢迎使用评价运营系统',
        content: '您可以在评价运营模块管理精选评价、口碑任务与差评闭环。',
        type: 'SYSTEM',
        relatedId: null
      })
    }
    localStorage.setItem(SEEDED_V4_KEY, '1')
  }

  seedDemoData()
  seedV4Data()

  return {
    reviews,
    reports,
    templates,
    words,
    weeklyReports,
    tasks,
    notifications,
    pointRecords,
    refresh,
    getApprovedByAttraction,
    getByUser,
    getAttractionStats,
    hasUserReviewed,
    addReview,
    deleteReview,
    queryReviews,
    approve,
    hide,
    batchApprove,
    batchHide,
    reply,
    updateTags,
    adminDelete,
    addReport,
    getReports,
    rejectReport,
    resolveReport,
    getTemplates,
    addTemplate,
    updateTemplate,
    deleteTemplate,
    getWords,
    addWord,
    deleteWord,
    exportCsv,
    downloadCsv,
    getDashboard,
    getRanking,
    getNegativeReviews,
    assignHandler,
    updateHandleStatus,
    generateWeeklyReport,
    getWeeklyReports,
    exportWeeklyMarkdown,
    seedDemoData,
    calculateQualityScore,
    getQualityScore,
    setFeatured,
    getFeaturedReviews,
    incrementHelpful,
    getTasks,
    createTask,
    updateTask,
    deleteTask,
    getTaskProgress,
    addNotification,
    getUserNotifications,
    getAdminNotifications,
    getUserUnreadCount,
    getAdminUnreadCount,
    markNotificationRead,
    markAllUserRead,
    markAllAdminRead,
    getPointRecords,
    getTotalPoints
  }
}
