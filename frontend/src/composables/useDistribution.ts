import { ref, computed } from 'vue'
import { getStorage } from '@/utils/storage'
import { REVIEW_TAGS, type Review } from './useReviews'

/**
 * Word-of-mouth Distribution & User Incentive logic (round 4). All computation —
 * quality scoring, featured selection, useful votes, improvement tasks, notifications
 * and the points ledger — lives here so page components only call and display.
 *
 * Conventions carried over (obeyed strictly):
 *  - Featured / public streams show APPROVED reviews only.
 *  - Good review = rating >= 4; low = rating <= 2 (round 3 governance).
 *  - Tags canonical set 风景/交通/餐饮/服务.
 *  - Shared storage keys keep this in sync with useReviews / useReviewAdmin / useReviewAnalytics.
 */

const REVIEWS_KEY = 'attraction_reviews'
const NOTIFY_KEY = 'review_notifications'
const POINTS_KEY = 'review_points'
const TASKS_KEY = 'review_improvement_tasks'

export type FeaturedSlot = 'detail' | 'home' | 'both' | ''

export interface Notification {
  id: number
  recipient: string
  role: 'user' | 'admin'
  type: 'reply' | 'featured' | 'report' | 'task'
  title: string
  content: string
  relatedId: number | null
  read: boolean
  createdAt: number
}

export interface PointRecord {
  id: number
  username: string
  points: number
  reason: string
  reviewId: number | null
  createdAt: number
}

export interface ImprovementTask {
  id: number
  attractionId: number
  attractionName: string
  targetAvg: number
  targetGoodRate: number
  owner: string
  deadline: string
  status: 'open' | 'doing' | 'done'
  note: string
  createdAt: number
}

const DAY = 24 * 60 * 60 * 1000

/**
 * Quality score (0-100) — the single source of truth for the formula.
 *   base                = rating * 10                 (max 50)
 *   + content length    = min(len / 10, 20)           (max 20 at >=200 chars)
 *   + has tags          = +10 when tags non-empty
 *   + useful votes      = min(usefulCount * 2, 15)     (max 15)
 *   + has official reply= +5
 * Hidden reviews score 0. Result clamped to [0,100].
 */
export const calcQualityScore = (r: Review): number => {
  if (r.status === 'hidden') return 0
  let score = (r.rating || 0) * 10
  score += Math.min((r.content?.length || 0) / 10, 20)
  if (r.tags && r.tags.length > 0) score += 10
  score += Math.min((r.usefulCount || 0) * 2, 15)
  if (r.officialReply) score += 5
  return Math.max(0, Math.min(100, Math.round(score * 10) / 10))
}

const readReviews = (): Review[] => {
  const list = getStorage<Review[]>(REVIEWS_KEY, [])
  if (!Array.isArray(list)) return []
  return list.map(r => ({
    ...r,
    status: r.status ?? 'approved',
    tags: r.tags ?? [],
    featured: r.featured ?? false,
    featuredWeight: r.featuredWeight ?? 0,
    featuredSlot: r.featuredSlot ?? '',
    usefulCount: r.usefulCount ?? 0,
    qualityScore: r.qualityScore ?? 0
  }))
}

const writeReviews = (reviews: Review[]) => {
  localStorage.setItem(REVIEWS_KEY, JSON.stringify(reviews))
  window.dispatchEvent(new Event('reviews-updated'))
}

export function useDistribution() {
  const reviews = ref<Review[]>(readReviews())
  const notifications = ref<Notification[]>(getStorage<Notification[]>(NOTIFY_KEY, []))
  const points = ref<PointRecord[]>(getStorage<PointRecord[]>(POINTS_KEY, []))
  const tasks = ref<ImprovementTask[]>(getStorage<ImprovementTask[]>(TASKS_KEY, []))

  const refresh = () => {
    reviews.value = readReviews()
    notifications.value = getStorage<Notification[]>(NOTIFY_KEY, [])
    points.value = getStorage<PointRecord[]>(POINTS_KEY, [])
    tasks.value = getStorage<ImprovementTask[]>(TASKS_KEY, [])
  }

  // ---------- Notifications ----------
  const saveNotifications = () => {
    localStorage.setItem(NOTIFY_KEY, JSON.stringify(notifications.value))
    window.dispatchEvent(new Event('notifications-updated'))
  }
  const pushNotification = (
    recipient: string,
    role: Notification['role'],
    type: Notification['type'],
    title: string,
    content: string,
    relatedId: number | null,
    opts?: { dedupe?: boolean }
  ) => {
    if (opts?.dedupe) {
      const dup = notifications.value.some(
        n => n.recipient === recipient && n.type === type && n.relatedId === relatedId
      )
      if (dup) return
    }
    notifications.value.unshift({
      id: Date.now() + Math.floor(Math.random() * 1000),
      recipient, role, type, title, content, relatedId,
      read: false, createdAt: Date.now()
    })
    saveNotifications()
  }
  const notificationsFor = (recipient: string) =>
    computed(() => notifications.value.filter(n => n.recipient === recipient).sort((a, b) => b.createdAt - a.createdAt))
  const unreadCountFor = (recipient: string) =>
    computed(() => notifications.value.filter(n => n.recipient === recipient && !n.read).length)
  const markRead = (id: number) => {
    const n = notifications.value.find(x => x.id === id)
    if (n) { n.read = true; saveNotifications() }
  }
  const markAllRead = (recipient: string) => {
    notifications.value.forEach(n => { if (n.recipient === recipient) n.read = true })
    saveNotifications()
  }

  // ---------- Points (ledger) ----------
  const savePoints = () => {
    localStorage.setItem(POINTS_KEY, JSON.stringify(points.value))
    window.dispatchEvent(new Event('points-updated'))
  }
  /**
   * Awards points idempotently: same reviewId+reason is never granted twice.
   * Rules: 评价通过 +10 (review_approved)；被设为精选额外 +20 (review_featured)。
   */
  const awardPoints = (username: string, pts: number, reason: string, reviewId: number | null) => {
    if (!username) return
    const exists = points.value.some(p => p.reviewId === reviewId && p.reason === reason)
    if (exists) return
    points.value.unshift({
      id: Date.now() + Math.floor(Math.random() * 1000),
      username, points: pts, reason, reviewId, createdAt: Date.now()
    })
    savePoints()
  }
  const pointsFor = (username: string) =>
    computed(() => points.value.filter(p => p.username === username).sort((a, b) => b.createdAt - a.createdAt))
  const totalPointsFor = (username: string) =>
    computed(() => points.value.filter(p => p.username === username).reduce((s, p) => s + p.points, 0))

  // ---------- Featured management ----------
  const setFeatured = (id: number, featured: boolean, weight: number, slot: FeaturedSlot) => {
    const all = readReviews()
    const target = all.find(r => r.id === id)
    if (!target) return { ok: false, message: '评价不存在' }
    if (target.status !== 'approved') return { ok: false, message: '只能精选已通过的评价' }
    target.featured = featured
    target.featuredWeight = weight
    target.featuredSlot = slot
    target.qualityScore = calcQualityScore(target)
    writeReviews(all)
    reviews.value = all
    if (featured) {
      pushNotification(target.username, 'user', 'featured', '您的评价被设为精选',
        `您对「${target.attractionName}」的评价已被官方设为精选展示。`, id, { dedupe: true })
      awardPoints(target.username, 20, 'review_featured', id)
    }
    return { ok: true, message: '已更新精选设置' }
  }

  const voteUseful = (id: number) => {
    const all = readReviews()
    const target = all.find(r => r.id === id)
    if (!target) return
    target.usefulCount = (target.usefulCount || 0) + 1
    target.qualityScore = calcQualityScore(target)
    writeReviews(all)
    reviews.value = all
  }

  // Featured streams (approved + featured), slot & tag aware
  const featuredStream = (slot: 'detail' | 'home', tag?: string) =>
    computed(() =>
      reviews.value
        .filter(r => r.status === 'approved' && r.featured)
        .filter(r => {
          const s = r.featuredSlot || ''
          return s === 'both' || s === slot
        })
        .filter(r => !tag || (r.tags || []).includes(tag))
        .sort((a, b) => (b.featuredWeight || 0) - (a.featuredWeight || 0) || (b.qualityScore || 0) - (a.qualityScore || 0))
    )

  // Candidate list for admin (approved, by quality score)
  const featuredCandidates = computed(() =>
    reviews.value
      .filter(r => r.status === 'approved')
      .map(r => ({ ...r, qualityScore: calcQualityScore(r) }))
      .sort((a, b) => (b.qualityScore || 0) - (a.qualityScore || 0))
  )

  // ---------- Approval reward (idempotent) ----------
  const rewardApproval = (review: Review) => {
    awardPoints(review.username, 10, 'review_approved', review.id)
    pushNotification(review.username, 'user', 'reply', '评价已通过',
      `您对「${review.attractionName}」的评价已通过审核，获得 10 积分。`, review.id, { dedupe: true })
  }

  // ---------- Improvement tasks ----------
  const saveTasks = () => {
    localStorage.setItem(TASKS_KEY, JSON.stringify(tasks.value))
  }
  const createTask = (t: Omit<ImprovementTask, 'id' | 'status' | 'createdAt'>) => {
    tasks.value.unshift({ ...t, id: Date.now(), status: 'open', createdAt: Date.now() })
    saveTasks()
  }
  const updateTask = (id: number, status: ImprovementTask['status'], note: string) => {
    const t = tasks.value.find(x => x.id === id)
    if (t) { t.status = status; t.note = note; saveTasks() }
  }
  /**
   * Task progress: current approved avg / goodRate for the attraction, plus governance
   * closure ratio for its low reviews. Drives the tracking display.
   */
  const taskProgress = (task: ImprovementTask) =>
    computed(() => {
      const items = reviews.value.filter(r => r.attractionId === task.attractionId && r.status === 'approved')
      const count = items.length
      const currentAvg = count ? Math.round((items.reduce((s, r) => s + r.rating, 0) / count) * 10) / 10 : 0
      const good = items.filter(r => r.rating >= 4).length
      const currentGoodRate = count ? Math.round((good / count) * 1000) / 10 : 0
      const lows = reviews.value.filter(r => r.attractionId === task.attractionId && r.rating <= 2)
      const closed = lows.filter(r => r.handleStatus === 'closed').length
      const reached = currentAvg >= task.targetAvg && currentGoodRate >= task.targetGoodRate
      return {
        currentAvg, currentGoodRate,
        targetAvg: task.targetAvg, targetGoodRate: task.targetGoodRate,
        reached,
        governanceTotal: lows.length, governanceClosed: closed
      }
    })
  const checkDueSoon = () => {
    const now = Date.now()
    let pushed = 0
    tasks.value.forEach(t => {
      if (t.status !== 'done' && t.deadline) {
        const dl = new Date(t.deadline).getTime()
        if (dl - now <= 3 * DAY && dl >= now - DAY) {
          pushNotification('admin', 'admin', 'task', '改善任务即将到期',
            `景点「${t.attractionName}」的改善任务将于 ${t.deadline} 到期，请跟进。`, t.id, { dedupe: true })
          pushed++
        }
      }
    })
    return pushed
  }

  // ---------- Seed ----------
  const seedDistributionDemo = () => {
    const all = readReviews()
    if (all.length === 0) return false
    let changed = false

    // Feature top-quality approved reviews if none featured yet
    if (!all.some(r => r.featured)) {
      const candidates = all
        .filter(r => r.status === 'approved' && r.rating >= 4)
        .map(r => ({ r, q: calcQualityScore(r) }))
        .sort((a, b) => b.q - a.q)
        .slice(0, 5)
      const slots: FeaturedSlot[] = ['both', 'home', 'detail', 'home', 'detail']
      candidates.forEach((c, i) => {
        c.r.usefulCount = (c.r.usefulCount || 0) + (10 - i * 2)
        c.r.featured = true
        c.r.featuredWeight = 100 - i * 10
        c.r.featuredSlot = slots[i]
        c.r.qualityScore = calcQualityScore(c.r)
        awardPoints(c.r.username, 20, 'review_featured', c.r.id)
        changed = true
      })
      if (changed) { writeReviews(all); reviews.value = all }
    }

    // Points for a few approved reviews
    if (points.value.filter(p => p.reason === 'review_approved').length === 0) {
      all.filter(r => r.status === 'approved').slice(0, 8).forEach(r => {
        awardPoints(r.username, 10, 'review_approved', r.id)
      })
    }

    // Improvement tasks for two lowest-rated attractions
    if (tasks.value.length === 0) {
      const byAttr = new Map<number, { name: string; sum: number; n: number }>()
      all.filter(r => r.status === 'approved').forEach(r => {
        const e = byAttr.get(r.attractionId) || { name: r.attractionName, sum: 0, n: 0 }
        e.sum += r.rating; e.n++
        byAttr.set(r.attractionId, e)
      })
      const ranked = Array.from(byAttr.entries())
        .map(([id, e]) => ({ id, name: e.name, avg: e.sum / e.n }))
        .sort((a, b) => a.avg - b.avg)
        .slice(0, 2)
      ranked.forEach((a, i) => {
        createTask({
          attractionId: a.id,
          attractionName: a.name,
          targetAvg: 4.5,
          targetGoodRate: 80,
          owner: i === 0 ? '运营小李' : '运营小王',
          deadline: new Date(Date.now() + (i === 0 ? 2 : 10) * DAY).toISOString().slice(0, 10),
          note: '针对差评集中问题制定改善计划'
        })
      })
    }

    // A few notifications (mix roles / read states)
    if (notifications.value.length === 0) {
      pushNotification('admin', 'admin', 'report', '有新的举报待处理', '评价举报队列有待处理项，请及时查看。', null)
      pushNotification('admin', 'admin', 'task', '改善任务跟进提醒', '有改善任务临近截止日期。', null)
      const firstUser = all[0]?.username
      if (firstUser) {
        pushNotification(firstUser, 'user', 'reply', '收到官方回复', '您的评价收到了官方回复，快去看看吧。', all[0].id)
      }
      // mark one as read for demo
      if (notifications.value.length) notifications.value[notifications.value.length - 1].read = true
      saveNotifications()
    }

    checkDueSoon()
    return true
  }

  return {
    reviews,
    notifications,
    points,
    tasks,
    refresh,
    calcQualityScore,
    // notifications
    pushNotification,
    notificationsFor,
    unreadCountFor,
    markRead,
    markAllRead,
    // points
    awardPoints,
    pointsFor,
    totalPointsFor,
    rewardApproval,
    // featured
    setFeatured,
    voteUseful,
    featuredStream,
    featuredCandidates,
    // tasks
    createTask,
    updateTask,
    taskProgress,
    checkDueSoon,
    // seed
    seedDistributionDemo,
    REVIEW_TAGS
  }
}
