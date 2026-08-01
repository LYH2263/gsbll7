<template>
  <div class="min-h-screen bg-gray-50 pt-24 pb-12 px-4 md:px-8">
    <div class="container mx-auto max-w-5xl">
      <div v-if="!attraction" class="bg-white rounded-2xl p-12 text-center shadow-sm">
        <el-empty description="未找到该景点" />
        <el-button type="primary" class="mt-4" @click="$router.push('/attractions')">返回景点列表</el-button>
      </div>

      <template v-else>
        <!-- Breadcrumb & Back -->
        <div class="flex items-center justify-between mb-6">
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/attractions' }">景点推荐</el-breadcrumb-item>
            <el-breadcrumb-item>{{ attraction.name }}</el-breadcrumb-item>
          </el-breadcrumb>
          <el-button plain @click="$router.back()">返回</el-button>
        </div>

        <!-- Hero -->
        <div class="bg-white rounded-2xl shadow-sm overflow-hidden mb-8">
          <div class="relative h-72 md:h-96">
            <img :src="attraction.mainImage" :alt="attraction.name" class="w-full h-full object-cover" />
            <div class="absolute inset-0 bg-gradient-to-t from-black/60 to-transparent"></div>
            <div class="absolute bottom-0 left-0 right-0 p-6 md:p-8 text-white">
              <div class="flex flex-wrap items-center gap-3 mb-2">
                <h1 class="text-3xl md:text-4xl font-bold">{{ attraction.name }}</h1>
                <el-tag type="warning" effect="dark" round>{{ attraction.region }}</el-tag>
              </div>
              <div class="flex flex-wrap items-center gap-4 text-sm text-white/90">
                <span class="flex items-center gap-1"><el-icon><Timer /></el-icon> {{ attraction.openTime }}</span>
                <span class="text-orange-300 font-bold text-lg" v-if="attraction.price > 0">¥{{ attraction.price }}/人</span>
                <span v-else class="text-green-300 font-semibold">免费开放</span>
              </div>
            </div>
          </div>

          <div class="p-6 md:p-8">
            <h2 class="text-xl font-bold text-gray-800 mb-3 border-l-4 border-green-500 pl-3">景点介绍</h2>
            <p class="text-gray-600 leading-relaxed">{{ attraction.description }}</p>

            <div class="mt-6 flex flex-wrap gap-4">
              <el-button type="primary" size="large" class="bg-gradient-to-r from-orange-500 to-red-500 border-none" @click="openBooking">
                <el-icon class="mr-1"><Tickets /></el-icon> 立即预订
              </el-button>
              <el-button size="large" plain @click="scrollToReviews">
                <el-icon class="mr-1"><ChatDotRound /></el-icon> 查看评价 ({{ reviewCount }})
              </el-button>
            </div>
          </div>
        </div>

        <!-- Reviews Section -->
        <div ref="reviewsRef" class="bg-white rounded-2xl shadow-sm p-6 md:p-8">
          <!-- Rating Summary -->
          <div class="flex flex-col md:flex-row gap-8 mb-8 pb-8 border-b border-gray-100">
            <div class="text-center md:border-r md:border-gray-100 md:pr-8 min-w-[160px]">
              <div class="text-5xl font-bold text-orange-500">{{ averageRating.toFixed(1) }}</div>
              <el-rate
                :model-value="averageRating"
                disabled
                show-score
                text-color="#ff9900"
                score-template="{value}"
                class="mt-2"
              />
              <div class="text-gray-500 text-sm mt-2">共 {{ reviewCount }} 条评价</div>
            </div>
            <div class="flex-1 space-y-2">
              <div v-for="star in [5,4,3,2,1]" :key="star" class="flex items-center gap-3 text-sm">
                <span class="text-gray-600 w-8">{{ star }}星</span>
                <div class="flex-1 bg-gray-100 rounded-full h-2 overflow-hidden">
                  <div
                    class="h-full bg-gradient-to-r from-orange-400 to-yellow-400 rounded-full"
                    :style="{ width: distributionPercent(star) + '%' }"
                  ></div>
                </div>
                <span class="text-gray-400 w-10 text-right">{{ ratingDistribution[star] }}</span>
              </div>
            </div>
          </div>

          <!-- Submit Review -->
          <div class="mb-8 p-5 bg-gray-50 rounded-xl border border-gray-100">
            <h3 class="text-lg font-bold text-gray-800 mb-4 flex items-center gap-2">
              <el-icon class="text-green-500"><EditPen /></el-icon>
              发表我的评价
            </h3>
            <div v-if="!user" class="text-center py-4">
              <p class="text-gray-500 mb-3">登录后即可对已游览的景点发表评价</p>
              <el-button type="primary" @click="$router.push({ path: '/login', query: { redirect: $route.fullPath } })">去登录</el-button>
            </div>
            <div v-else-if="alreadyReviewed" class="text-center py-4 text-green-600">
              <el-icon class="mr-1"><CircleCheckFilled /></el-icon> 您已对该景点发表过评价，感谢您的分享！
            </div>
            <el-form v-else label-position="top" @submit.prevent>
              <el-form-item label="您的评分">
                <el-rate
                  v-model="reviewForm.rating"
                  :max="5"
                  show-text
                  :texts="['非常差', '较差', '一般', '满意', '非常满意']"
                />
              </el-form-item>
              <el-form-item label="评价标签（可多选）">
                <el-checkbox-group v-model="reviewForm.tags">
                  <el-checkbox v-for="t in REVIEW_TAGS" :key="t" :label="t" border size="small" class="mr-2 mb-2" />
                </el-checkbox-group>
              </el-form-item>
              <el-form-item label="评价内容">
                <el-input
                  v-model="reviewForm.content"
                  type="textarea"
                  :rows="4"
                  maxlength="500"
                  show-word-limit
                  placeholder="分享您的游览体验、风景、服务等（1～500字）"
                />
              </el-form-item>
              <el-button
                type="primary"
                :loading="submitting"
                class="bg-gradient-to-r from-green-500 to-teal-500 border-none"
                @click="submitReview"
              >
                提交评价
              </el-button>
              <p class="text-xs text-gray-400 mt-2">
                提示：评价提交后需通过审核方可公开展示；命中敏感词将自动进入待审核状态。
              </p>
            </el-form>
          </div>

          <!-- Featured / 精华评价 -->
          <div v-if="featuredReviews.length > 0" class="mb-10">
            <h3 class="text-lg font-bold text-gray-800 mb-4 flex items-center gap-2">
              <el-icon class="text-orange-500"><StarFilled /></el-icon> 精华评价
            </h3>
            <div class="space-y-4">
              <div v-for="review in featuredReviews" :key="'f-'+review.id"
                   class="p-5 rounded-xl border-2 border-orange-100 bg-orange-50/40">
                <div class="flex items-start gap-4">
                  <el-avatar :size="44" :src="review.userAvatar">{{ review.username.charAt(0).toUpperCase() }}</el-avatar>
                  <div class="flex-1 min-w-0">
                    <div class="flex flex-wrap items-center justify-between gap-2">
                      <div class="font-semibold text-gray-800 flex items-center gap-2">
                        {{ review.username }}
                        <el-tag type="warning" size="small" effect="dark">精选</el-tag>
                      </div>
                      <div class="text-xs text-gray-400">{{ formatDate(review.createdAt) }}</div>
                    </div>
                    <el-rate :model-value="review.rating" disabled size="small" class="mt-1" />
                    <div v-if="review.tags && review.tags.length" class="mt-2">
                      <el-tag v-for="t in review.tags" :key="t" size="small" type="info" effect="plain" class="mr-1">{{ t }}</el-tag>
                    </div>
                    <p class="text-gray-700 mt-3 leading-relaxed whitespace-pre-wrap">{{ review.content }}</p>
                    <div v-if="review.reply" class="mt-4 p-3 bg-green-50 border-l-4 border-green-400 rounded-r-lg">
                      <div class="text-green-700 font-semibold text-sm mb-1">官方回复 · {{ review.reply.admin }}</div>
                      <p class="text-gray-700 text-sm whitespace-pre-wrap">{{ review.reply.content }}</p>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- Review List -->
          <h3 class="text-lg font-bold text-gray-800 mb-4">全部评价 ({{ reviewCount }})</h3>
          <div v-if="attractionReviews.length === 0" class="py-10">
            <el-empty description="暂无已通过评价，快来抢沙发吧～" />
          </div>
          <div v-else class="space-y-5">
            <div
              v-for="review in attractionReviews"
              :key="review.id"
              class="p-5 rounded-xl border border-gray-100 hover:shadow-md transition-shadow"
            >
              <div class="flex items-start gap-4">
                <el-avatar :size="44" :src="review.userAvatar">{{ review.username.charAt(0).toUpperCase() }}</el-avatar>
                <div class="flex-1 min-w-0">
                  <div class="flex flex-wrap items-center justify-between gap-2">
                    <div class="font-semibold text-gray-800">{{ review.username }}</div>
                    <div class="text-xs text-gray-400">{{ formatDate(review.createdAt) }}</div>
                  </div>
                  <el-rate :model-value="review.rating" disabled size="small" class="mt-1" />
                  <div v-if="review.tags && review.tags.length" class="mt-2">
                    <el-tag v-for="t in review.tags" :key="t" size="small" type="info" effect="plain" class="mr-1">{{ t }}</el-tag>
                  </div>
                  <p class="text-gray-600 mt-3 leading-relaxed whitespace-pre-wrap">{{ review.content }}</p>

                  <!-- Official Reply -->
                  <div v-if="review.reply" class="mt-4 p-3 bg-green-50 border-l-4 border-green-400 rounded-r-lg">
                    <div class="flex items-center gap-2 text-green-700 font-semibold text-sm mb-1">
                      <el-icon><Service /></el-icon> 官方回复
                      <span class="text-gray-400 font-normal text-xs">{{ review.reply.admin }} · {{ review.reply.createdAt }}</span>
                    </div>
                    <p class="text-gray-700 text-sm whitespace-pre-wrap">{{ review.reply.content }}</p>
                  </div>

                  <div class="mt-3 flex items-center justify-end gap-2">
                    <el-button
                      size="small"
                      :type="votedMap[review.id] ? 'primary' : 'default'"
                      :icon="Pointer"
                      @click="toggleHelpful(review)"
                    >
                      有用 {{ (review as any).helpfulCount || 0 }}
                    </el-button>
                    <el-button link type="danger" size="small" @click="reportReview(review)">
                      <el-icon class="mr-1"><WarningFilled /></el-icon> 举报
                    </el-button>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </template>
    </div>

    <!-- Booking Dialog (reuse pattern from AttractionsView) -->
    <el-dialog v-model="bookingDialogVisible" title="预订门票" width="90%" :max-width="500" center destroy-on-close>
      <div v-if="attraction" class="text-center mb-6">
        <h3 class="text-xl font-bold text-gray-800 mb-2">{{ attraction.name }}</h3>
        <p class="text-gray-500 text-sm">
          <el-icon class="mr-1"><Timer /></el-icon>{{ attraction.openTime }}
          <span class="ml-3 text-orange-500 font-bold">¥{{ attraction.price }}/人</span>
        </p>
      </div>
      <el-form :model="bookingForm" label-width="80px" size="large">
        <el-form-item label="预订日期">
          <el-date-picker v-model="bookingForm.date" type="date" placeholder="选择游玩日期" class="w-full" />
        </el-form-item>
        <el-form-item label="购票数量">
          <el-input-number v-model="bookingForm.count" :min="1" :max="10" class="w-full" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="bookingForm.name" placeholder="请输入取票人姓名" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="bookingForm.phone" placeholder="请接收短信手机号" />
        </el-form-item>
        <div class="bg-gray-50 p-4 rounded-xl mt-4 flex justify-between items-center">
          <span class="text-gray-600">支付总额</span>
          <span class="text-3xl font-bold text-orange-500">¥{{ (attraction?.price || 0) * bookingForm.count }}</span>
        </div>
      </el-form>
      <template #footer>
        <el-button size="large" @click="bookingDialogVisible = false">取消</el-button>
        <el-button type="primary" size="large" :loading="submitting" @click="submitBooking" class="bg-gradient-to-r from-orange-500 to-red-500 border-none">确认支付</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Timer, Tickets, ChatDotRound, EditPen, CircleCheckFilled, Service, WarningFilled, StarFilled, Pointer } from '@element-plus/icons-vue'
import { useReviews } from '@/composables/useReviews'
import { contentApi, type FeaturedReview } from '@/api/content'
import { getStorage } from '@/utils/storage'
import { REVIEW_TAGS, type Review } from '@/services/reviewService'

interface Attraction {
  id: number
  name: string
  region: string
  description: string
  price: number
  openTime: string
  rating: number
  mainImage: string
  images: string[]
}

const defaultAttractions: Attraction[] = [
  {
    id: 1, name: '迎客松', region: '玉屏景区',
    description: '位于玉屏楼左侧，倚青狮石破石而生，高10米，胸径0.64米，树龄至少已有800年，一侧枝桠伸出，如人伸出一只臂膀欢迎远道而来的客人。',
    price: 190, openTime: '06:00 - 17:30', rating: 5.0,
    mainImage: 'https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: []
  },
  {
    id: 2, name: '西海大峡谷', region: '西海景区',
    description: '因谷中有白云溪，又称"白云谷"。由近旁的石柱峰、石床峰等奇峰怪石所围成的空间。',
    price: 0, openTime: '08:00 - 16:30', rating: 4.9,
    mainImage: 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: []
  },
  {
    id: 3, name: '光明顶', region: '天海景区',
    description: '黄山第二高峰，海拔1860米。高旷开阔，日光照射久长，故名。',
    price: 0, openTime: '全天开放', rating: 4.8,
    mainImage: 'https://images.unsplash.com/photo-1506748686214-e9df14d4d9d0?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: []
  },
  {
    id: 4, name: '宏村', region: '周边景点',
    description: '宏村有"画里乡村"之称，全镇完好保存明清民居140余幢。',
    price: 104, openTime: '07:30 - 17:30', rating: 4.7,
    mainImage: 'https://images.unsplash.com/photo-1599571234909-29ed5d1321d6?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: []
  },
  {
    id: 5, name: '莲花峰', region: '玉屏景区',
    description: '黄山最高峰，海拔1864.8米。峻峭高耸，气势雄伟，俨若新莲初开。',
    price: 0, openTime: '07:00 - 16:00', rating: 4.9,
    mainImage: 'https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80',
    images: []
  }
]

const route = useRoute()
const {
  fetchByAttraction,
  fetchByUser,
  submitReview: apiSubmitReview,
  reportReview: apiReportReview
} = useReviews()

const attraction = ref<Attraction | null>(null)
const reviewsRef = ref<HTMLElement | null>(null)

const loadAttraction = () => {
  const id = Number(route.params.id)
  const stored = getStorage<any[]>('attractions_data', [])
  const fromStored = stored.find((a) => a.id === id)
  if (fromStored) {
    const fallback = defaultAttractions.find((a) => a.id === id)
    attraction.value = {
      id: fromStored.id,
      name: fromStored.name,
      region: fromStored.region || fromStored.category || '黄山景区',
      description: fromStored.description || '',
      price: Number(fromStored.price) || 0,
      openTime: fromStored.openingHours || fromStored.openTime || '全天开放',
      rating: fallback?.rating || 5.0,
      mainImage: fromStored.imageUrl || fromStored.mainImage || fallback?.mainImage || '',
      images: fromStored.images || (fromStored.mainImage ? [fromStored.mainImage] : [])
    }
  } else {
    attraction.value = defaultAttractions.find((a) => a.id === id) || null
  }
}

const user = ref<any>(getStorage('user', null))
const loadUser = () => {
  user.value = getStorage('user', null)
}

const attractionReviews = ref<Review[]>([])
const featuredReviews = ref<FeaturedReview[]>([])
const votedMap = ref<Record<string, boolean>>({})
const averageRating = ref(0)
const reviewCount = ref(0)
const ratingDistribution = ref<Record<number, number>>({ 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 })

const loadReviews = async () => {
  if (!attraction.value) return
  const data = await fetchByAttraction(attraction.value.id)
  attractionReviews.value = data.list
  averageRating.value = data.average
  reviewCount.value = data.count
  ratingDistribution.value = data.distribution
  await loadVotedState()
}

const loadFeatured = async () => {
  if (!attraction.value) return
  try {
    featuredReviews.value = await contentApi.featuredByAttraction(attraction.value.id)
  } catch {
    featuredReviews.value = []
  }
}

const loadVotedState = async () => {
  if (!user.value) return
  const map: Record<string, boolean> = {}
  await Promise.all(
    attractionReviews.value.map(async (r) => {
      try {
        const res = await contentApi.hasVoted(Number(r.id), user.value.username)
        map[String(r.id)] = res.voted
      } catch {
        map[String(r.id)] = false
      }
    })
  )
  votedMap.value = map
}

const toggleHelpful = async (review: Review) => {
  if (!user.value) {
    ElMessage.warning('请先登录')
    return
  }
  if (review.username === user.value.username) {
    ElMessage.warning('不能为自己的评价点有用')
    return
  }
  try {
    const res = await contentApi.helpful(Number(review.id), user.value.username)
    ;(review as any).helpfulCount = res.helpfulCount
    votedMap.value[String(review.id)] = res.voted
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  }
}

const alreadyReviewed = ref(false)
const checkAlreadyReviewed = async () => {
  if (!user.value || !attraction.value) {
    alreadyReviewed.value = false
    return
  }
  const mine = await fetchByUser(user.value.username)
  alreadyReviewed.value = mine.some(
    (r) => r.attractionId === attraction.value!.id && r.status !== 'HIDDEN'
  )
}

const distributionPercent = (star: number) => {
  if (reviewCount.value === 0) return 0
  return Math.round((ratingDistribution.value[star] / reviewCount.value) * 100)
}

const reviewForm = ref<{ rating: number; content: string; tags: string[] }>({
  rating: 5,
  content: '',
  tags: []
})
const submitting = ref(false)

const submitReview = async () => {
  if (!attraction.value || !user.value) return
  submitting.value = true
  const res = await apiSubmitReview({
    attractionId: attraction.value.id,
    attractionName: attraction.value.name,
    attractionImage: attraction.value.mainImage,
    username: user.value.username,
    userAvatar: user.value.avatar,
    rating: reviewForm.value.rating,
    content: reviewForm.value.content,
    tags: reviewForm.value.tags
  })
  submitting.value = false
  if (res.success) {
    ElMessage.success(res.message)
    reviewForm.value = { rating: 5, content: '', tags: [] }
    loadReviews()
    checkAlreadyReviewed()
  } else {
    ElMessage.warning(res.message)
  }
}

const reportReview = async (review: Review) => {
  if (!user.value) {
    ElMessage.warning('请先登录后再举报')
    return
  }
  try {
    const { value } = await ElMessageBox.prompt('请填写举报原因', '举报评价', {
      confirmButtonText: '提交举报',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputValidator: (v: string) => (v && v.trim() ? true : '请填写举报原因')
    })
    await apiReportReview(review.id, { reporter: user.value.username, reason: value })
    ElMessage.success('举报已提交，我们将尽快处理')
  } catch { /* cancelled */ }
}

const bookingDialogVisible = ref(false)
const bookingForm = ref({ date: '', count: 1, name: '', phone: '' })

const openBooking = () => {
  if (!user.value) {
    ElMessage.warning('请先登录后预订')
    return
  }
  bookingForm.value = {
    date: '',
    count: 1,
    name: user.value.username || '',
    phone: ''
  }
  bookingDialogVisible.value = true
}

const submitBooking = () => {
  if (!bookingForm.value.date || !bookingForm.value.name || !bookingForm.value.phone) {
    ElMessage.warning('请填写完整预订信息')
    return
  }
  submitting.value = true
  setTimeout(() => {
    const newOrder = {
      orderId: `ORD-${Date.now()}`,
      user: user.value.username || bookingForm.value.name,
      spot: attraction.value!.name,
      date: new Date(bookingForm.value.date).toLocaleDateString(),
      quantity: bookingForm.value.count,
      price: attraction.value!.price || 0,
      total: (attraction.value!.price || 0) * bookingForm.value.count,
      status: 'paid',
      createdAt: Date.now()
    }
    const allOrders = getStorage<any[]>('all_orders', [])
    allOrders.unshift(newOrder)
    localStorage.setItem('all_orders', JSON.stringify(allOrders))
    window.dispatchEvent(new Event('orders-updated'))
    submitting.value = false
    bookingDialogVisible.value = false
    ElMessage.success('预订成功！凭短信入园')
    bookingForm.value.date = ''
  }, 1000)
}

const scrollToReviews = () => {
  reviewsRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

const formatDate = (ts: number | string) => {
  const d = typeof ts === 'number' ? new Date(ts) : new Date(ts.replace(' ', 'T'))
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

const onReviewsUpdated = () => {
  loadReviews()
  checkAlreadyReviewed()
  loadUser()
}

onMounted(() => {
  loadAttraction()
  loadUser()
  loadReviews()
  loadFeatured()
  checkAlreadyReviewed()
  window.addEventListener('reviews-updated', onReviewsUpdated)
  window.addEventListener('user-updated', loadUser)
})

onUnmounted(() => {
  window.removeEventListener('reviews-updated', onReviewsUpdated)
  window.removeEventListener('user-updated', loadUser)
})
</script>
