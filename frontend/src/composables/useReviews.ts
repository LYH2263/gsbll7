import { ref } from 'vue'
import { getStorage } from '@/utils/storage'
import { reviewApi, type ReviewDTO } from '@/api/review'
import {
  type Review,
  validateReview,
  calculateAverageRating,
  isValidRating
} from '@/services/reviewService'

const STORAGE_KEY = 'attraction_reviews'

const localReviews = ref<Review[]>(getStorage<Review[]>(STORAGE_KEY, []))

const toLocalReview = (r: ReviewDTO): Review => ({
  id: r.id,
  attractionId: r.attractionId,
  attractionName: r.attractionName,
  attractionImage: r.attractionImage,
  username: r.username,
  userAvatar: r.userAvatar,
  orderNo: r.orderNo,
  rating: r.rating,
  content: r.content,
  tags: r.tags,
  status: r.status,
  hiddenReason: r.hiddenReason,
  reply: r.reply,
  createdAt: r.createdAt
})

export const useReviews = () => {
  const fetchByAttraction = async (attractionId: number) => {
    try {
      const data = await reviewApi.getByAttraction(attractionId)
      return {
        average: data.average as number,
        count: data.count as number,
        distribution: data.distribution as Record<number, number>,
        list: (data.list as ReviewDTO[]).map(toLocalReview)
      }
    } catch (e) {
      const list = localReviews.value
        .filter((r) => r.attractionId === attractionId && r.status === 'APPROVED')
        .sort((a, b) => Number(b.createdAt) - Number(a.createdAt))
      return {
        average: calculateAverageRating(list),
        count: list.length,
        distribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 },
        list
      }
    }
  }

  const fetchByUser = async (username: string): Promise<Review[]> => {
    try {
      const data = await reviewApi.getByUser(username)
      return (data as ReviewDTO[]).map(toLocalReview)
    } catch (e) {
      return localReviews.value.filter((r) => r.username === username)
    }
  }

  const submitReview = async (input: {
    attractionId: number
    attractionName: string
    attractionImage?: string
    username: string
    userAvatar?: string
    orderNo?: string
    rating: unknown
    content: string
    tags?: string[]
  }): Promise<{ success: boolean; message: string; status?: string }> => {
    const check = validateReview({ rating: input.rating, content: input.content })
    if (!check.valid) {
      return { success: false, message: check.message || '评价信息不合法' }
    }
    if (!input.attractionId || !input.username) {
      return { success: false, message: '评价信息不完整' }
    }
    const rating = Number(input.rating)
    if (!isValidRating(rating)) {
      return { success: false, message: '评分不合法' }
    }

    try {
      const res = await reviewApi.submit({
        attractionId: input.attractionId,
        attractionName: input.attractionName,
        attractionImage: input.attractionImage,
        username: input.username,
        userAvatar: input.userAvatar,
        orderNo: input.orderNo,
        rating,
        content: input.content.trim(),
        tags: input.tags || []
      })
      window.dispatchEvent(new Event('reviews-updated'))
      return { success: true, message: res.message, status: res.status }
    } catch (e: any) {
      const message =
        e?.response?.data?.message ||
        (typeof e?.response?.data === 'string' ? e.response.data : '网络异常，请稍后重试')
      return { success: false, message }
    }
  }

  const reportReview = async (
    reviewId: number | string,
    data: { reporter?: string; reason?: string }
  ) => {
    return reviewApi.report(Number(reviewId), data)
  }

  const deleteOwnReview = async (
    reviewId: number | string,
    username: string
  ): Promise<{ success: boolean; message: string }> => {
    try {
      await reviewApi.deleteOwn(Number(reviewId), username)
      window.dispatchEvent(new Event('reviews-updated'))
      return { success: true, message: '评价已删除' }
    } catch (e: any) {
      return {
        success: false,
        message: e?.response?.data?.message || '删除失败，请稍后重试'
      }
    }
  }

  const refresh = () => {
    localReviews.value = getStorage<Review[]>(STORAGE_KEY, [])
  }

  return {
    fetchByAttraction,
    fetchByUser,
    submitReview,
    reportReview,
    deleteOwnReview,
    refresh
  }
}
