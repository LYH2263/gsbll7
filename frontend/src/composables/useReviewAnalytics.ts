import { getStorage } from '@/utils/storage'
import {
  loadAllReviews,
  loadAllReports,
  REVIEW_TAGS,
  type Review,
  type HandleStatus
} from './useReviews'

const DAY_MS = 86400000

const round1 = (value: number) => Math.round(value * 10) / 10

const avgOf = (reviews: Review[]) =>
  reviews.length === 0 ? 0 : reviews.reduce((sum, r) => sum + r.rating, 0) / reviews.length

const dateLabel = (ts: number) => {
  const d = new Date(ts)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 取时间戳所在自然周的周一 00:00 */
const weekStartOf = (ts: number): number => {
  const d = new Date(ts)
  d.setHours(0, 0, 0, 0)
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7))
  return d.getTime()
}

const saveReviews = (reviews: Review[]) => {
  localStorage.setItem('all_reviews', JSON.stringify(reviews))
  window.dispatchEvent(new Event('reviews-updated'))
}

// ---------------- 1) 运营总览 ----------------

export interface DayStat {
  date: string
  count: number
  avg: number
}

export interface OverviewStats {
  trend: DayStat[]
  totalCount: number
  avgRating: number
  positiveRate: number
  /** 待审核积压（全量，不限时间范围） */
  pendingBacklog: number
  /** 举报待处理量（全量，不限时间范围） */
  reportPending: number
  /** 范围内敏感词命中/进审次数 */
  sensitiveHits: number
  tagDistribution: { tag: string; count: number }[]
}

/**
 * 总览统计口径：评价量按「提交」统计（全部状态），平均分/好评率/标签占比按「已通过」统计。
 */
export const getOverview = (days: 7 | 30): OverviewStats => {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const from = today.getTime() - (days - 1) * DAY_MS

  const all = loadAllReviews()
  const inRange = all.filter(r => r.createdAt >= from)
  const approved = inRange.filter(r => r.status === 'approved')

  const trend: DayStat[] = []
  for (let i = days - 1; i >= 0; i--) {
    const dayStart = today.getTime() - i * DAY_MS
    const dayEnd = dayStart + DAY_MS
    const dayAll = inRange.filter(r => r.createdAt >= dayStart && r.createdAt < dayEnd)
    const dayApproved = dayAll.filter(r => r.status === 'approved')
    trend.push({ date: dateLabel(dayStart), count: dayAll.length, avg: round1(avgOf(dayApproved)) })
  }

  const tagDistribution = REVIEW_TAGS.map(tag => ({
    tag,
    count: approved.filter(r => r.tags.includes(tag)).length
  }))

  const positive = approved.filter(r => r.rating >= 4).length

  return {
    trend,
    totalCount: inRange.length,
    avgRating: round1(avgOf(approved)),
    positiveRate: approved.length === 0 ? 0 : round1((positive * 100) / approved.length),
    pendingBacklog: all.filter(r => r.status === 'pending').length,
    reportPending: loadAllReports().filter(r => r.status === 'pending').length,
    sensitiveHits: inRange.filter(r => r.sensitiveHit && r.sensitiveHit.length > 0).length,
    tagDistribution
  }
}

// ---------------- 2) 景点口碑排行 ----------------

export interface RankingItem {
  attractionId: number
  spotName: string
  count: number
  avg: number
  positiveRate: number
  lowCount: number
}

export type RankingDimension = 'avg' | 'count' | 'positive'

/** 口碑排行（仅统计已通过评价），支持时间范围筛选 */
export const getRanking = (options: {
  startTime?: number | null
  endTime?: number | null
  dimension: RankingDimension
  order: 'top' | 'bottom'
  limit?: number
}): RankingItem[] => {
  const { startTime, endTime, dimension, order, limit = 10 } = options
  const groups = new Map<number, Review[]>()
  loadAllReviews()
    .filter(r => r.status === 'approved')
    .filter(r => !startTime || r.createdAt >= startTime)
    .filter(r => !endTime || r.createdAt <= endTime)
    .forEach(r => {
      const list = groups.get(r.attractionId) || []
      list.push(r)
      groups.set(r.attractionId, list)
    })

  const items: RankingItem[] = [...groups.entries()].map(([attractionId, reviews]) => {
    const positive = reviews.filter(r => r.rating >= 4).length
    return {
      attractionId,
      spotName: reviews[0].spotName,
      count: reviews.length,
      avg: round1(avgOf(reviews)),
      positiveRate: round1((positive * 100) / reviews.length),
      lowCount: reviews.filter(r => r.rating <= 2).length
    }
  })

  const key = dimension === 'count' ? 'count' : dimension === 'positive' ? 'positiveRate' : 'avg'
  items.sort((a, b) => (order === 'bottom' ? a[key] - b[key] : b[key] - a[key]))
  return items.slice(0, limit)
}

// ---------------- 3) 差评治理闭环 ----------------

/** 差评列表（评分<=2），可按治理状态筛选（缺省 handleStatus 视为待处理） */
export const getNegativeReviews = (handleStatus?: HandleStatus | ''): Review[] => {
  return loadAllReviews()
    .filter(r => r.rating <= 2)
    .filter(r => !handleStatus || (r.handleStatus || 'todo') === handleStatus)
    .sort((a, b) => b.createdAt - a.createdAt)
}

/**
 * 差评处理：分配处理人、备注、状态；
 * alsoHide 为 true 时联动隐藏该评价（与第 2 轮隐藏能力打通）。
 */
export const updateHandling = (
  id: number,
  input: { assignee: string; note: string; handleStatus: HandleStatus; alsoHide?: boolean }
): string => {
  const reviews = loadAllReviews()
  const target = reviews.find(r => r.id === id)
  if (!target) return '评价不存在'
  if (target.rating > 2) return '仅差评（评分≤2）需要治理'
  target.handler = input.assignee.trim()
  target.handleNote = input.note.trim()
  target.handleStatus = input.handleStatus
  target.handleTime = Date.now()
  if (input.alsoHide) {
    target.status = 'hidden'
  }
  saveReviews(reviews)
  return ''
}

// ---------------- 4) 自动周报 ----------------

export interface WeeklyReport {
  weekStart: number
  weekEnd: number
  label: string
  reviewCount: number
  avgRating: number
  /** 均分环比（上周无数据或本周无数据时为 null） */
  avgChange: number | null
  newReports: number
  sensitiveHits: number
  negativeTotal: number
  negativeClosed: number
  /** 差评闭环率（无差评为 null） */
  closedRate: number | null
}

const buildWeeklyReport = (weekStart: number): WeeklyReport => {
  const weekEnd = weekStart + 7 * DAY_MS - 1
  const prevWeekStart = weekStart - 7 * DAY_MS

  const all = loadAllReviews()
  const weekAll = all.filter(r => r.createdAt >= weekStart && r.createdAt <= weekEnd)
  const weekApproved = weekAll.filter(r => r.status === 'approved')
  const prevApproved = all.filter(
    r => r.status === 'approved' && r.createdAt >= prevWeekStart && r.createdAt < weekStart
  )

  const avg = round1(avgOf(weekApproved))
  const avgChange =
    weekApproved.length === 0 || prevApproved.length === 0
      ? null
      : round1(avg - round1(avgOf(prevApproved)))

  const negative = weekAll.filter(r => r.rating <= 2)
  const closed = negative.filter(r => r.handleStatus === 'done').length

  return {
    weekStart,
    weekEnd,
    label: `${dateLabel(weekStart)} ~ ${dateLabel(weekEnd)}`,
    reviewCount: weekAll.length,
    avgRating: avg,
    avgChange,
    newReports: loadAllReports().filter(r => r.createdAt >= weekStart && r.createdAt <= weekEnd).length,
    sensitiveHits: weekAll.filter(r => r.sensitiveHit && r.sensitiveHit.length > 0).length,
    negativeTotal: negative.length,
    negativeClosed: closed,
    closedRate: negative.length === 0 ? null : round1((closed * 100) / negative.length)
  }
}

/** 历史周报列表（最近 N 个自然周，新→旧） */
export const getWeeklyReports = (weeks = 8): WeeklyReport[] => {
  const currentWeekStart = weekStartOf(Date.now())
  const reports: WeeklyReport[] = []
  for (let i = 0; i < weeks; i++) {
    reports.push(buildWeeklyReport(currentWeekStart - i * 7 * DAY_MS))
  }
  return reports
}

/** 导出周报 Markdown */
export const exportWeeklyMarkdown = (report: WeeklyReport): string => {
  const change = report.avgChange === null ? '—' : (report.avgChange >= 0 ? '+' : '') + report.avgChange
  const closedRate = report.closedRate === null ? '—' : report.closedRate + '%'
  return `# 黄山旅游平台评价运营周报

**统计周期：** ${report.label}

| 指标 | 数值 |
| --- | --- |
| 评价量 | ${report.reviewCount} |
| 平均评分 | ${report.avgRating} |
| 均分环比 | ${change} |
| 新增举报 | ${report.newReports} |
| 敏感词命中/进审 | ${report.sensitiveHits} |
| 差评总量 | ${report.negativeTotal} |
| 差评闭环 | ${report.negativeClosed} |
| 差评闭环率 | ${closedRate} |
`
}

// ---------------- 5) 种子数据 ----------------

/** 确定性伪随机（保证每次首访生成一致的演示数据） */
const mulberry32 = (seed: number) => () => {
  seed |= 0
  seed = (seed + 0x6d2b79f5) | 0
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed)
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296
}

const SEED_SPOTS = [
  { id: 1, name: '迎客松' },
  { id: 2, name: '西海大峡谷' },
  { id: 3, name: '光明顶' },
  { id: 4, name: '宏村' },
  { id: 5, name: '莲花峰' }
]

const SEED_USERS = ['traveler01', 'hiker_pro', 'mountain_fan', 'yunhai', 'photo_lee', 'wanderer']
const GOOD_CONTENTS = ['风景绝美，云海震撼，不虚此行！', '体验很好，索道排队时间不长。', '日出太美了，强烈推荐！', '服务很贴心，下次还来。']
const MID_CONTENTS = ['景色不错但人太多了。', '整体还行，山上物价偏高。']
const LOW_CONTENTS = ['排队两小时体验很差。', '天气不好啥也看不到，餐饮又贵又难吃。']
const SENSITIVE_CONTENTS = ['黄牛说有内部票，别买贵了。', '有人电话诈骗说退票，大家小心。']

/**
 * 演示种子：仅在 all_reviews 为空时生成（多景点、多状态、带标签/举报/敏感词命中），
 * 返回是否执行了种子生成。
 */
export const seedDemoData = (): boolean => {
  if (getStorage<any[]>('all_reviews', []).length > 0) return false

  const rand = mulberry32(42)
  const pick = <T>(arr: T[]): T => arr[Math.floor(rand() * arr.length)]
  const now = Date.now()
  const reviews: Review[] = []

  for (let i = 0; i < 60; i++) {
    const spot = pick(SEED_SPOTS)
    const createdAt = now - Math.floor(rand() * 45) * DAY_MS - Math.floor(rand() * 12) * 3600000
    const bucket = rand()
    const review: Review = {
      id: now - i * 1000,
      attractionId: spot.id,
      spotName: spot.name,
      username: pick(SEED_USERS),
      rating: 5,
      content: '',
      createdAt,
      status: 'approved',
      tags: []
    }

    if (bucket < 0.62) {
      review.rating = 4 + Math.floor(rand() * 2)
      review.content = pick(GOOD_CONTENTS)
    } else if (bucket < 0.74) {
      review.rating = 3
      review.content = pick(MID_CONTENTS)
    } else if (bucket < 0.86) {
      review.rating = 1 + Math.floor(rand() * 2)
      review.content = pick(LOW_CONTENTS)
    } else if (bucket < 0.94) {
      review.rating = 2 + Math.floor(rand() * 3)
      review.content = pick(SENSITIVE_CONTENTS)
      review.status = 'pending'
      review.sensitiveHit = review.content.includes('黄牛') ? ['黄牛'] : ['诈骗']
    } else {
      review.rating = 1 + Math.floor(rand() * 2)
      review.content = pick(LOW_CONTENTS)
      review.status = 'hidden'
    }

    // 已通过评价随机打标签
    if (review.status === 'approved') {
      review.tags = REVIEW_TAGS.filter(() => rand() < 0.3)
      // 部分好评带官方回复
      if (review.rating >= 4 && rand() < 0.4) {
        review.officialReply = '尊敬的游客，感谢您的认可与好评！黄山风景区期待您的再次光临！'
        review.replyTime = createdAt + 5 * 3600000
      }
    }

    // 部分差评带治理记录
    if (review.rating <= 2 && rand() < 0.6) {
      review.handler = '运营-小李'
      review.handleNote = '已电话联系游客致歉并赠送索道券，游客表示认可。'
      review.handleStatus = rand() < 0.5 ? 'done' : 'doing'
      review.handleTime = createdAt + DAY_MS
    }

    reviews.push(review)
  }
  localStorage.setItem('all_reviews', JSON.stringify(reviews))

  // 举报种子
  const approved = reviews.filter(r => r.status === 'approved')
  const reports = []
  for (let i = 0; i < Math.min(5, approved.length); i++) {
    const target = approved[i * 3]
    reports.push({
      id: now - i * 2000,
      reviewId: target.id,
      reporter: SEED_USERS[(i + 1) % SEED_USERS.length],
      reason: i % 2 === 0 ? '垃圾广告' : '不实信息',
      detail: '疑似违规内容，请核实。',
      status: i < 3 ? 'pending' : 'rejected',
      createdAt: now - Math.floor(rand() * 30) * DAY_MS
    })
  }
  localStorage.setItem('review_reports', JSON.stringify(reports))

  window.dispatchEvent(new Event('reviews-updated'))
  return true
}

export function useReviewAnalytics() {
  return {
    getOverview,
    getRanking,
    getNegativeReviews,
    updateHandling,
    getWeeklyReports,
    exportWeeklyMarkdown,
    seedDemoData
  }
}
