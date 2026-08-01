import { getStorage } from '@/utils/storage'
import { loadAllReviews, type Review } from './useReviews'
import { computeQualityScore } from './useQualityScore'
import { pushNotification } from './useNotifications'
import { grantPoints, POINTS_FOR_FEATURED_BONUS, POINTS_FOR_REVIEW_APPROVED } from './usePoints'
import { seedDemoData } from './useReviewAnalytics'

const USEFUL_KEY = 'useful_votes'
const TASK_KEY = 'improvement_tasks'

/** 精选展示位 */
export const FEATURED_SLOTS = [
  { value: 'detail', label: '景点详情精华区' },
  { value: 'home', label: '首页口碑轮播' }
]

// ---------------- 有用数 ----------------

export interface UsefulVote {
  reviewId: number
  username: string
}

export const loadAllVotes = (): UsefulVote[] => getStorage<UsefulVote[]>(USEFUL_KEY, [])

export const usefulCount = (reviewId: number): number =>
  loadAllVotes().filter(v => v.reviewId === reviewId).length

export const hasVoted = (reviewId: number, username: string): boolean =>
  loadAllVotes().some(v => v.reviewId === reviewId && v.username === username)

/** 点/取消「有用」（他人评价，每人一次）。校验失败抛出带提示信息的 Error。 */
export const toggleUseful = (reviewId: number, username: string): { count: number; voted: boolean } => {
  if (!username) throw new Error('请先登录')
  const review = loadAllReviews().find(r => r.id === reviewId)
  if (!review) throw new Error('评价不存在')
  if (review.username === username) throw new Error('不能对自己的评价点有用')

  const votes = loadAllVotes()
  const idx = votes.findIndex(v => v.reviewId === reviewId && v.username === username)
  let voted: boolean
  if (idx >= 0) {
    votes.splice(idx, 1)
    voted = false
  } else {
    votes.push({ reviewId, username })
    voted = true
  }
  localStorage.setItem(USEFUL_KEY, JSON.stringify(votes))
  window.dispatchEvent(new Event('reviews-updated'))
  return { count: votes.filter(v => v.reviewId === reviewId).length, voted }
}

// ---------------- 精选评价 ----------------

export interface FeaturedItem extends Review {
  usefulCount: number
  qualityScore: number
}

const withExtras = (r: Review): FeaturedItem => ({
  ...r,
  usefulCount: usefulCount(r.id),
  qualityScore: computeQualityScore(r, usefulCount(r.id))
})

const saveReviews = (reviews: Review[]) => {
  localStorage.setItem('all_reviews', JSON.stringify(reviews))
  window.dispatchEvent(new Event('reviews-updated'))
}

/** 设为/取消精选（仅已通过评价），配置权重与展示位；返回错误信息，成功为空字符串 */
export const setFeatured = (
  id: number,
  featured: boolean,
  weight: number,
  slots: string[]
): string => {
  const reviews = loadAllReviews()
  const target = reviews.find(r => r.id === id)
  if (!target) return '评价不存在'
  if (featured && target.status !== 'approved') return '仅审核通过的评价可设为精选'

  target.featured = featured
  if (featured) {
    target.featuredWeight = weight || 0
    target.featuredSlots = [...new Set(slots.filter(s => FEATURED_SLOTS.some(f => f.value === s)))]
    // 精选奖励积分 + 通知作者
    grantPoints(target.username, POINTS_FOR_FEATURED_BONUS, 'FEATURED_BONUS', target.id)
    pushNotification({
      recipient: target.username,
      type: 'FEATURED',
      title: '您的评价被设为精选',
      content: `您在「${target.spotName}」的评价被运营设为精选，将获得更多展示机会，并奖励 20 积分。`,
      relatedId: target.id
    })
  } else {
    target.featuredWeight = 0
    target.featuredSlots = []
  }
  saveReviews(reviews)
  return ''
}

/** 精选候选（已通过、未精选），按质量分降序 */
export const getFeaturedCandidates = (): FeaturedItem[] =>
  loadAllReviews()
    .filter(r => r.status === 'approved' && !r.featured)
    .map(withExtras)
    .sort((a, b) => b.qualityScore - a.qualityScore)

/** 精选流：仅精选且已通过，支持展示位/景点/标签筛选，权重降序 */
export const getFeaturedList = (filter?: {
  attractionId?: number
  slot?: string
  tag?: string
}): FeaturedItem[] =>
  loadAllReviews()
    .filter(r => r.featured && r.status === 'approved')
    .filter(r => !filter?.attractionId || r.attractionId === filter.attractionId)
    .filter(r => !filter?.slot || (r.featuredSlots || []).includes(filter.slot))
    .filter(r => !filter?.tag || r.tags.includes(filter.tag))
    .map(withExtras)
    .sort((a, b) => (b.featuredWeight || 0) - (a.featuredWeight || 0))

// ---------------- 口碑改善任务 ----------------

export type TaskStatus = 'doing' | 'achieved' | 'expired'

export interface ImprovementTask {
  id: number
  attractionId: number
  spotName: string
  targetAvg: number
  targetPositiveRate: number
  /** 截止日（时间戳，当天 23:59:59） */
  deadline: number
  owner: string
  note: string
  createdAt: number
}

export interface TaskView extends ImprovementTask {
  currentAvg: number
  currentPositiveRate: number
  /** 差评未闭环数（与第 3 轮差评治理联动） */
  negativeOpen: number
  status: TaskStatus
}

export const TASK_STATUS_META: Record<TaskStatus, { label: string; type: string }> = {
  doing: { label: '进行中', type: 'warning' },
  achieved: { label: '已达标', type: 'success' },
  expired: { label: '已到期', type: 'info' }
}

const round1 = (v: number) => Math.round(v * 10) / 10

const loadAllTasks = (): ImprovementTask[] => getStorage<ImprovementTask[]>(TASK_KEY, [])

const toTaskView = (task: ImprovementTask): TaskView => {
  const approved = loadAllReviews().filter(
    r => r.status === 'approved' && r.attractionId === task.attractionId
  )
  const currentAvg = round1(approved.reduce((s, r) => s + r.rating, 0) / (approved.length || 1))
  const currentPositiveRate = approved.length
    ? round1((approved.filter(r => r.rating >= 4).length * 100) / approved.length)
    : 0
  const negativeOpen = loadAllReviews().filter(
    r => r.attractionId === task.attractionId && r.rating <= 2 && r.handleStatus !== 'done'
  ).length

  const achieved = currentAvg >= task.targetAvg && currentPositiveRate >= task.targetPositiveRate
  const status: TaskStatus = achieved ? 'achieved' : Date.now() > task.deadline ? 'expired' : 'doing'
  return { ...task, currentAvg, currentPositiveRate, negativeOpen, status }
}

/** 任务列表（含进度与状态），并触发到期前提醒 */
export const listTasks = (): TaskView[] => {
  checkTaskDeadlineNotifications()
  return loadAllTasks()
    .map(toTaskView)
    .sort((a, b) => b.createdAt - a.createdAt)
}

export const createTask = (input: {
  attractionId: number
  spotName: string
  targetAvg: number
  targetPositiveRate: number
  deadline: number
  owner: string
  note: string
}): string => {
  if (!input.attractionId || !input.targetAvg || !input.targetPositiveRate || !input.deadline || !input.owner.trim()) {
    return '景点、目标均分、目标好评率、截止日与负责人均不能为空'
  }
  const tasks = loadAllTasks()
  tasks.unshift({ id: Date.now(), ...input, owner: input.owner.trim(), createdAt: Date.now() })
  localStorage.setItem(TASK_KEY, JSON.stringify(tasks))
  window.dispatchEvent(new Event('reviews-updated'))
  return ''
}

export const deleteTask = (id: number) => {
  const tasks = loadAllTasks().filter(t => t.id !== id)
  localStorage.setItem(TASK_KEY, JSON.stringify(tasks))
  window.dispatchEvent(new Event('reviews-updated'))
}

/** 改善任务到期前 3 天向管理员推送提醒（按任务去重） */
export const checkTaskDeadlineNotifications = () => {
  const threshold = Date.now() + 3 * 86400000
  loadAllTasks().forEach(task => {
    if (Date.now() <= task.deadline && task.deadline <= threshold) {
      pushNotification({
        recipient: 'admin',
        type: 'TASK',
        title: '改善任务即将到期',
        content: `「${task.spotName}」口碑改善任务将于 ${new Date(task.deadline).toLocaleDateString()} 到期，请关注进度。`,
        relatedId: task.id
      })
    }
  })
}

// ---------------- 种子数据 ----------------

/**
 * 分发种子：精选/有用/任务/积分补发（仅在无精选数据时生成）。
 * 若尚无评价基础数据，先触发第 3 轮评价种子。
 */
export const ensureDistributionSeed = (): boolean => {
  if (loadAllReviews().length === 0) {
    seedDemoData()
  }
  const reviews = loadAllReviews()
  if (reviews.length === 0 || reviews.some(r => r.featured)) return false

  const approved = reviews.filter(r => r.status === 'approved')
  const rand = (n: number) => Math.floor(Math.random() * n)
  const voters = ['traveler01', 'hiker_pro', 'mountain_fan', 'yunhai', 'photo_lee', 'wanderer']

  // 有用数：随机投票
  const votes = loadAllVotes()
  approved.forEach(r => {
    const count = rand(8)
    for (let i = 0; i < count; i++) {
      const voter = voters[rand(voters.length)]
      if (voter !== r.username && !votes.some(v => v.reviewId === r.id && v.username === voter)) {
        votes.push({ reviewId: r.id, username: voter })
      }
    }
  })
  localStorage.setItem(USEFUL_KEY, JSON.stringify(votes))

  // 精选：质量分最高的 6 条
  approved
    .map(r => ({ r, score: computeQualityScore(r, usefulCount(r.id)) }))
    .sort((a, b) => b.score - a.score)
    .slice(0, 6)
    .forEach(({ r }, index) => {
      setFeatured(r.id, true, 10 - index, index % 2 === 0 ? ['detail', 'home'] : ['detail'])
    })

  // 通过积分补发
  approved.forEach(r => grantPoints(r.username, POINTS_FOR_REVIEW_APPROVED, 'REVIEW_APPROVED', r.id))

  // 改善任务：给均分最低的景点建任务
  const spotStats = new Map<number, { name: string; sum: number; count: number }>()
  approved.forEach(r => {
    const s = spotStats.get(r.attractionId) || { name: r.spotName, sum: 0, count: 0 }
    s.sum += r.rating
    s.count++
    spotStats.set(r.attractionId, s)
  })
  let worst: { id: number; name: string; avg: number } | null = null
  spotStats.forEach((s, id) => {
    const avg = s.sum / s.count
    if (!worst || avg < worst.avg) worst = { id, name: s.name, avg }
  })
  if (worst) {
    const target: { id: number; name: string; avg: number } = worst
    createTask({
      attractionId: target.id,
      spotName: target.name,
      targetAvg: 4.5,
      targetPositiveRate: 90,
      deadline: Date.now() + 2 * 86400000,
      owner: '运营-小李',
      note: '重点跟进差评闭环与服务整改，提升口碑指标。'
    })
  }
  window.dispatchEvent(new Event('reviews-updated'))
  return true
}

export function useDistribution() {
  return {
    usefulCount,
    hasVoted,
    toggleUseful,
    setFeatured,
    getFeaturedCandidates,
    getFeaturedList,
    listTasks,
    createTask,
    deleteTask,
    ensureDistributionSeed
  }
}
