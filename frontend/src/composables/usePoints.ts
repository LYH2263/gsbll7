import { getStorage } from '@/utils/storage'

export type PointsReason = 'REVIEW_APPROVED' | 'FEATURED_BONUS'

export interface PointsRecord {
  id: number
  username: string
  points: number
  /** REVIEW_APPROVED 评价通过 / FEATURED_BONUS 精选奖励 */
  reason: PointsReason
  reviewId: number
  createdAt: number
}

const POINTS_KEY = 'user_points'

/**
 * 积分规则（落库可查，user_points）：
 *   评价「通过」（提交直过或审核通过）→ +10（REVIEW_APPROVED）
 *   评价被设为「精选」→ +20（FEATURED_BONUS）
 *   同一评价同一原因仅发放一次（按 reviewId + reason 幂等）。
 */
export const POINTS_FOR_REVIEW_APPROVED = 10
export const POINTS_FOR_FEATURED_BONUS = 20

export const POINTS_REASON_META: Record<PointsReason, string> = {
  REVIEW_APPROVED: '评价通过',
  FEATURED_BONUS: '精选奖励'
}

const notify = () => window.dispatchEvent(new Event('points-updated'))

export const loadAllPoints = (): PointsRecord[] => getStorage<PointsRecord[]>(POINTS_KEY, [])

/** 发放积分（幂等：同一评价同一原因仅发放一次），返回是否实际发放 */
export const grantPoints = (username: string, points: number, reason: PointsReason, reviewId: number): boolean => {
  if (!username || !reviewId) return false
  const all = loadAllPoints()
  if (all.some(p => p.reviewId === reviewId && p.reason === reason)) return false
  all.unshift({ id: Date.now() + Math.floor(Math.random() * 1000), username, points, reason, reviewId, createdAt: Date.now() })
  localStorage.setItem(POINTS_KEY, JSON.stringify(all))
  notify()
  return true
}

/** 积分明细（新→旧） */
export const getPointsLedger = (username: string): PointsRecord[] =>
  loadAllPoints().filter(p => p.username === username)

export const getPointsTotal = (username: string): number =>
  getPointsLedger(username).reduce((sum, p) => sum + p.points, 0)

export function usePoints() {
  return {
    grantPoints,
    getPointsLedger,
    getPointsTotal
  }
}
