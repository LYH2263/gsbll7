import { ref, computed } from 'vue'
import { getStorage } from '@/utils/storage'
import { calculateAverage, REVIEW_TAGS, type Review, type HandleStatus } from './useReviews'
import type { ReviewReport } from './useReviewAdmin'

/**
 * Review Analytics & Operations Decision logic (round 3). All metric computation,
 * ranking, negative-governance closed loop, weekly-report aggregation, export and
 * demo seeding live here so page components only call and display.
 *
 * Data conventions carried over from rounds 1-2 (obeyed strictly):
 *  - Review volume counts ALL statuses (submissions).
 *  - Average / good-rate / tag ratios / rankings use APPROVED reviews only.
 *  - Backlog = pending reviews; sensitive-hit proxy = reviews currently pending.
 *  - Good review = rating >= 4; low/negative review = rating <= 2.
 */

const REVIEWS_KEY = 'attraction_reviews'
const REPORTS_KEY = 'review_reports'
const WEEKLY_KEY = 'review_weekly_reports'
const WORDS_KEY = 'review_sensitive_words'

const ATTRACTIONS = [
  { id: 1, name: '迎客松' },
  { id: 2, name: '西海大峡谷' },
  { id: 3, name: '光明顶' },
  { id: 4, name: '宏村' },
  { id: 5, name: '莲花峰' }
]

const DAY = 24 * 60 * 60 * 1000

export interface RankingRow {
  attractionId: number
  attractionName: string
  avg: number
  count: number
  goodRate: number
}

export interface WeeklyReport {
  weekLabel: string
  weekStart: number
  weekEnd: number
  reviewCount: number
  avgRating: number
  avgDelta: number
  newReports: number
  sensitiveHits: number
  negativeTotal: number
  negativeClosed: number
  closeRate: number
  summary: string
}

const readReviews = (): Review[] => {
  const list = getStorage<Review[]>(REVIEWS_KEY, [])
  if (!Array.isArray(list)) return []
  return list.map(r => ({
    ...r,
    status: r.status ?? 'approved',
    officialReply: r.officialReply ?? '',
    replyTime: r.replyTime ?? null,
    tags: r.tags ?? [],
    orderId: r.orderId ?? '',
    handleStatus: r.handleStatus ?? ''
  }))
}

const writeReviews = (reviews: Review[]) => {
  localStorage.setItem(REVIEWS_KEY, JSON.stringify(reviews))
  window.dispatchEvent(new Event('reviews-updated'))
}

const dayKey = (ts: number) => {
  const d = new Date(ts)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

// ---------- Deterministic pseudo-random for reproducible seeds ----------
const mulberry32 = (seed: number) => () => {
  seed |= 0
  seed = (seed + 0x6d2b79f5) | 0
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed)
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296
}

export function useReviewAnalytics() {
  const reviews = ref<Review[]>(readReviews())
  const reports = ref<ReviewReport[]>(getStorage<ReviewReport[]>(REPORTS_KEY, []))
  const weeklyReports = ref<WeeklyReport[]>(getStorage<WeeklyReport[]>(WEEKLY_KEY, []))

  const refresh = () => {
    reviews.value = readReviews()
    reports.value = getStorage<ReviewReport[]>(REPORTS_KEY, [])
    weeklyReports.value = getStorage<WeeklyReport[]>(WEEKLY_KEY, [])
  }

  const approved = (list: Review[]) => list.filter(r => r.status === 'approved')

  // ---------- Overview dashboard ----------
  const overview = (days: number) =>
    computed(() => {
      const todayStart = new Date().setHours(0, 0, 0, 0)
      const rangeStart = todayStart - (days - 1) * DAY
      const inRange = reviews.value.filter(r => r.createdAt >= rangeStart)

      const dates: string[] = []
      const volumeTrend: number[] = []
      const avgTrend: number[] = []
      for (let i = 0; i < days; i++) {
        const dStart = rangeStart + i * DAY
        const dEnd = dStart + DAY
        dates.push(dayKey(dStart))
        const dayReviews = reviews.value.filter(r => r.createdAt >= dStart && r.createdAt < dEnd)
        volumeTrend.push(dayReviews.length)
        avgTrend.push(calculateAverage(approved(dayReviews)))
      }

      const tagRatio = REVIEW_TAGS.map(tag => ({
        name: tag,
        value: approved(inRange).filter(r => (r.tags || []).includes(tag)).length
      }))

      return {
        dates,
        volumeTrend,
        avgTrend,
        pendingBacklog: reviews.value.filter(r => r.status === 'pending').length,
        reportPending: reports.value.filter(r => r.status === 'pending').length,
        sensitivePending: reviews.value.filter(r => r.status === 'pending').length,
        tagRatio,
        totalVolume: inRange.length,
        approvedAvg: calculateAverage(approved(inRange))
      }
    })

  // ---------- Ranking ----------
  const ranking = (startTs: number | null, endTs: number | null) =>
    computed<RankingRow[]>(() => {
      let list = approved(reviews.value)
      if (startTs !== null) list = list.filter(r => r.createdAt >= startTs)
      if (endTs !== null) list = list.filter(r => r.createdAt <= endTs)
      const groups = new Map<number, Review[]>()
      list.forEach(r => {
        if (!groups.has(r.attractionId)) groups.set(r.attractionId, [])
        groups.get(r.attractionId)!.push(r)
      })
      const rows: RankingRow[] = []
      groups.forEach((items, attractionId) => {
        const good = items.filter(r => r.rating >= 4).length
        rows.push({
          attractionId,
          attractionName: items[0].attractionName,
          avg: calculateAverage(items),
          count: items.length,
          goodRate: Math.round((good / items.length) * 1000) / 10
        })
      })
      return rows.sort((a, b) => b.avg - a.avg || b.count - a.count)
    })

  const detailOf = (attractionId: number) =>
    computed(() =>
      reviews.value
        .filter(r => r.attractionId === attractionId)
        .sort((a, b) => b.createdAt - a.createdAt)
    )

  // ---------- Negative governance ----------
  const negativeList = (handleStatus: HandleStatus | 'all') =>
    computed(() => {
      let list = reviews.value.filter(r => r.rating <= 2)
      if (handleStatus && handleStatus !== 'all') {
        list = list.filter(r => (r.handleStatus || 'pending') === handleStatus)
      }
      return list.sort((a, b) => b.createdAt - a.createdAt)
    })

  const handleNegative = (
    id: number,
    handler: string,
    note: string,
    status: HandleStatus,
    opts?: { hide?: boolean; reply?: string }
  ) => {
    const all = readReviews()
    const target = all.find(r => r.id === id)
    if (!target) return
    target.handler = handler
    target.handleNote = note
    target.handleStatus = status
    target.handleTime = Date.now()
    // Link with round-2 abilities: closing the loop may hide and/or add official reply
    if (opts?.hide) target.status = 'hidden'
    if (opts?.reply) {
      target.officialReply = opts.reply
      target.replyTime = Date.now()
    }
    writeReviews(all)
    reviews.value = all
  }

  // ---------- Weekly reports ----------
  const startOfWeek = (ts: number) => {
    const d = new Date(ts)
    d.setHours(0, 0, 0, 0)
    const day = (d.getDay() + 6) % 7 // Monday = 0
    return d.getTime() - day * DAY
  }

  const isoWeekLabel = (weekStart: number) => {
    const d = new Date(weekStart)
    const target = new Date(d.getTime())
    target.setDate(target.getDate() + 3) // Thursday of this week
    const firstThursday = new Date(target.getFullYear(), 0, 4)
    const week =
      1 +
      Math.round(
        ((target.getTime() - firstThursday.getTime()) / DAY - 3 + ((firstThursday.getDay() + 6) % 7)) / 7
      )
    return `${target.getFullYear()}-W${String(week).padStart(2, '0')}`
  }

  const generateWeekly = (): WeeklyReport[] => {
    const all = reviews.value
    if (all.length === 0) {
      weeklyReports.value = []
      localStorage.setItem(WEEKLY_KEY, JSON.stringify([]))
      return []
    }
    const weekMap = new Map<number, Review[]>()
    all.forEach(r => {
      const ws = startOfWeek(r.createdAt)
      if (!weekMap.has(ws)) weekMap.set(ws, [])
      weekMap.get(ws)!.push(r)
    })
    const weekStarts = Array.from(weekMap.keys()).sort((a, b) => a - b)
    const result: WeeklyReport[] = []
    let prevAvg = 0
    weekStarts.forEach(ws => {
      const weekEnd = ws + 7 * DAY - 1
      const items = weekMap.get(ws)!
      const avg = calculateAverage(approved(items))
      const negativeTotal = items.filter(r => r.rating <= 2).length
      const negativeClosed = items.filter(r => r.rating <= 2 && r.handleStatus === 'closed').length
      const newReports = reports.value.filter(rp => rp.createdAt >= ws && rp.createdAt <= weekEnd).length
      const sensitiveHits = items.filter(r => r.status === 'pending').length
      const avgDelta = prevAvg ? Math.round((avg - prevAvg) * 10) / 10 : 0
      const closeRate = negativeTotal ? Math.round((negativeClosed / negativeTotal) * 1000) / 10 : 0
      const label = isoWeekLabel(ws)
      result.push({
        weekLabel: label,
        weekStart: ws,
        weekEnd,
        reviewCount: items.length,
        avgRating: avg,
        avgDelta,
        newReports,
        sensitiveHits,
        negativeTotal,
        negativeClosed,
        closeRate,
        summary: `本周共收到评价 ${items.length} 条，已通过均分 ${avg}（环比 ${avgDelta >= 0 ? '+' : ''}${avgDelta}）；新增举报 ${newReports} 条，敏感词进审 ${sensitiveHits} 条；差评 ${negativeTotal} 条，闭环 ${negativeClosed} 条，闭环率 ${closeRate}%。`
      })
      prevAvg = avg
    })
    const sorted = result.sort((a, b) => b.weekStart - a.weekStart)
    weeklyReports.value = sorted
    localStorage.setItem(WEEKLY_KEY, JSON.stringify(sorted))
    return sorted
  }

  const exportWeeklyCsv = (report: WeeklyReport) => {
    const rows: [string, string | number][] = [
      ['周次', report.weekLabel],
      ['起始日', dayKey(report.weekStart)],
      ['结束日', dayKey(report.weekEnd)],
      ['评价量', report.reviewCount],
      ['已通过均分', report.avgRating],
      ['均分环比', report.avgDelta],
      ['新增举报', report.newReports],
      ['敏感词进审', report.sensitiveHits],
      ['差评总数', report.negativeTotal],
      ['差评闭环', report.negativeClosed],
      ['闭环率(%)', report.closeRate]
    ]
    const csv =
      '\uFEFF' +
      ['指标,数值', ...rows.map(([k, v]) => `"${k}","${v}"`)].join('\r\n')
    downloadBlob(csv, `weekly_${report.weekLabel}.csv`, 'text/csv;charset=utf-8;')
  }

  const exportWeeklyMarkdown = (report: WeeklyReport) => {
    const md = [
      `# 评价运营周报 ${report.weekLabel}`,
      '',
      `- 统计周期：${dayKey(report.weekStart)} ~ ${dayKey(report.weekEnd)}`,
      '',
      '| 指标 | 数值 |',
      '| --- | --- |',
      `| 评价量 | ${report.reviewCount} |`,
      `| 已通过均分 | ${report.avgRating} |`,
      `| 均分环比 | ${report.avgDelta >= 0 ? '+' : ''}${report.avgDelta} |`,
      `| 新增举报 | ${report.newReports} |`,
      `| 敏感词进审 | ${report.sensitiveHits} |`,
      `| 差评总数 | ${report.negativeTotal} |`,
      `| 差评闭环 | ${report.negativeClosed} |`,
      `| 闭环率 | ${report.closeRate}% |`,
      '',
      `> ${report.summary}`
    ].join('\n')
    downloadBlob(md, `weekly_${report.weekLabel}.md`, 'text/markdown;charset=utf-8;')
  }

  const downloadBlob = (content: string, filename: string, type: string) => {
    const blob = new Blob([content], { type })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = filename
    link.click()
    URL.revokeObjectURL(url)
  }

  // ---------- Demo seed (only when empty, deterministic) ----------
  const seedDemoData = (): boolean => {
    if (readReviews().length > 0) return false
    const rand = mulberry32(20260801)
    const pick = <T>(arr: T[]) => arr[Math.floor(rand() * arr.length)]
    const sensitiveContents = ['服务态度差，简直是垃圾', '门口全是广告太乱了']
    const goodContents = ['风景绝美，云海壮观，值得一来！', '交通便利，索道体验很棒', '餐饮价格合理，味道不错', '服务周到，讲解很专业', '一步一景，拍照超出片']
    const midContents = ['整体还行，人有点多', '性价比一般，看个人喜好', '景色可以，配套设施待改进']
    const lowContents = ['排队太久体验差', '性价比很低不推荐']
    const tagPool = [...REVIEW_TAGS]
    const seeded: Review[] = []
    let id = Date.now() - 100000

    for (let i = 0; i < 38; i++) {
      const attr = pick(ATTRACTIONS)
      const daysAgo = Math.floor(rand() * 34)
      const createdAt = new Date().setHours(9, 0, 0, 0) - daysAgo * DAY + Math.floor(rand() * 8) * 60 * 60 * 1000
      const roll = rand()
      let rating: number
      let content: string
      let status: Review['status'] = 'approved'
      let handleStatus: HandleStatus = ''
      let handler = ''
      let handleNote = ''

      if (roll < 0.15) {
        // low rating -> governance
        rating = pick([1, 2])
        content = pick(lowContents)
        const gs = pick(['pending', 'processing', 'closed']) as HandleStatus
        handleStatus = gs
        if (gs !== 'pending') {
          handler = pick(['运营小李', '运营小王', '客服中心'])
          handleNote = gs === 'closed' ? '已电话回访并致歉，问题闭环' : '已联系用户核实中'
        }
        if (gs === 'closed' && rand() < 0.5) status = 'hidden'
      } else if (roll < 0.28) {
        // sensitive-word hit -> pending
        rating = pick([2, 3])
        content = pick(sensitiveContents)
        status = 'pending'
      } else if (roll < 0.36) {
        rating = 3
        content = pick(midContents)
        if (rand() < 0.3) status = 'hidden'
      } else {
        rating = pick([4, 5, 5])
        content = pick(goodContents)
      }

      const tagCount = 1 + Math.floor(rand() * 2)
      const tags: string[] = []
      for (let t = 0; t < tagCount; t++) {
        const tg = pick(tagPool)
        if (!tags.includes(tg)) tags.push(tg)
      }

      const review: Review = {
        id: id++,
        userId: `demo_user_${i % 12}`,
        username: `游客${(i % 12) + 1}`,
        attractionId: attr.id,
        attractionName: attr.name,
        rating,
        content,
        status,
        officialReply: rating >= 4 && rand() < 0.3 ? '感谢您的支持与肯定，欢迎再次游览！' : '',
        replyTime: null,
        tags,
        orderId: `ORD-SEED-${1000 + i}`,
        createdAt,
        handler,
        handleNote,
        handleStatus,
        handleTime: handleStatus && handleStatus !== 'pending' ? createdAt + DAY : null
      }
      if (review.officialReply) review.replyTime = createdAt + 2 * 60 * 60 * 1000
      seeded.push(review)
    }
    writeReviews(seeded)
    reviews.value = seeded

    // Seed reports referencing some reviews
    const existingReports = getStorage<ReviewReport[]>(REPORTS_KEY, [])
    if (existingReports.length === 0) {
      const targets = seeded.slice(0, 6)
      const seedReports: ReviewReport[] = targets.map((rv, i) => ({
        id: Date.now() + i,
        reviewId: rv.id,
        reporterId: `游客${(i % 12) + 1}`,
        reason: pick(['疑似广告', '内容不实', '言语不当', '与事实不符']),
        status: i < 3 ? 'pending' : (pick(['rejected', 'hidden']) as ReviewReport['status']),
        createdAt: rv.createdAt + 3 * 60 * 60 * 1000,
        handleTime: i < 3 ? null : rv.createdAt + DAY
      }))
      localStorage.setItem(REPORTS_KEY, JSON.stringify(seedReports))
      reports.value = seedReports
      window.dispatchEvent(new Event('reports-updated'))
    }

    // Ensure sensitive words exist
    if (getStorage<string[]>(WORDS_KEY, []).length === 0) {
      localStorage.setItem(WORDS_KEY, JSON.stringify(['垃圾', '骗子', '广告']))
    }

    generateWeekly()
    return true
  }

  const hasData = computed(() => reviews.value.length > 0)

  return {
    reviews,
    reports,
    weeklyReports,
    hasData,
    refresh,
    overview,
    ranking,
    detailOf,
    negativeList,
    handleNegative,
    generateWeekly,
    exportWeeklyCsv,
    exportWeeklyMarkdown,
    seedDemoData
  }
}
