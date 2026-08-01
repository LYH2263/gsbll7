import type { Review } from './useReviews'

/**
 * 质量分规则（0~100，用于精选候选排序）：
 *   评分基础分 = rating × 10（10~50）
 *   正文长度：≥50 字 +20；≥20 字 +10；其余 +5
 *   含运营标签 +10
 *   有用数加成 = min(有用数 × 2, 20)
 *   已被官方回复 +5
 *   已隐藏评价不参与（返回 0）；结果 100 封顶
 */
export const computeQualityScore = (review: Review, usefulCount: number): number => {
  if (review.status === 'hidden') return 0
  let score = review.rating * 10
  const length = review.content?.length || 0
  score += length >= 50 ? 20 : length >= 20 ? 10 : 5
  if (review.tags.length > 0) score += 10
  score += Math.min(usefulCount * 2, 20)
  if (review.officialReply) score += 5
  return Math.min(score, 100)
}

export function useQualityScore() {
  return { computeQualityScore }
}
