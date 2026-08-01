<template>
  <div class="min-h-screen bg-gray-50 pt-20 pb-12">
    <div v-if="attraction" class="container mx-auto px-4 md:px-8 max-w-5xl">
      <div class="bg-white rounded-2xl shadow-sm overflow-hidden mb-8">
        <div class="relative h-72 md:h-96 overflow-hidden">
          <img :src="attraction.mainImage" :alt="attraction.name" class="w-full h-full object-cover" />
          <div class="absolute inset-0 bg-gradient-to-t from-black/60 to-transparent"></div>
          <div class="absolute bottom-0 left-0 right-0 p-6 md:p-8">
            <div class="flex items-center gap-2 text-white/80 text-sm mb-2">
              <el-icon><Location /></el-icon>
              <span>{{ attraction.region }}</span>
            </div>
            <h1 class="text-3xl md:text-4xl font-bold text-white mb-3">{{ attraction.name }}</h1>
            <div class="flex flex-wrap items-center gap-4 text-white/90 text-sm">
              <span class="flex items-center gap-1">
                <el-icon><Timer /></el-icon> {{ attraction.openTime }}
              </span>
              <span class="text-orange-400 font-bold text-lg" v-if="attraction.price > 0">
                ¥{{ attraction.price }}/人
              </span>
              <span class="text-green-400 font-bold text-lg" v-else>免费</span>
            </div>
          </div>
        </div>

        <div class="p-6 md:p-8">
          <h2 class="text-xl font-bold text-gray-800 mb-3 flex items-center gap-2">
            <span class="w-1 h-5 bg-green-500 rounded-full"></span>
            景点介绍
          </h2>
          <p class="text-gray-600 leading-relaxed">{{ attraction.description }}</p>

          <div class="mt-6 flex gap-4">
            <el-button
              type="primary"
              size="large"
              class="px-8 bg-gradient-to-r from-orange-500 to-red-500 border-none"
              @click="openBooking"
              round
            >
              立即预订
            </el-button>
            <el-button size="large" @click="toggleFavorite" round>
              <el-icon class="mr-1"><Star /></el-icon>
              {{ isFav ? '已收藏' : '收藏' }}
            </el-button>
          </div>
        </div>
      </div>

      <div class="bg-white rounded-2xl shadow-sm p-6 md:p-8 mb-8">
        <h2 class="text-xl font-bold text-gray-800 mb-6 flex items-center gap-2">
          <span class="w-1 h-5 bg-orange-500 rounded-full"></span>
          用户评价
        </h2>

        <div class="flex flex-col md:flex-row gap-8 mb-8 pb-8 border-b border-gray-100">
          <div class="flex flex-col items-center justify-center min-w-[160px]">
            <div class="text-5xl font-bold text-orange-500">{{ stats.averageRating.toFixed(1) }}</div>
            <el-rate
              :model-value="stats.averageRating"
              disabled
              show-score
              text-color="#ff9900"
              score-template=""
              class="mt-2"
            />
            <div class="text-gray-400 text-sm mt-1">{{ stats.count }} 条评价</div>
          </div>

          <div class="flex-1 space-y-2">
            <div v-for="(count, star) in stats.distribution" :key="star" class="flex items-center gap-3">
              <span class="text-sm text-gray-500 w-12 text-right">{{ 5 - star }}星</span>
              <el-progress
                :percentage="stats.count > 0 ? Math.round((count / stats.count) * 100) : 0"
                :show-text="false"
                :stroke-width="8"
                color="#f97316"
                class="flex-1"
              />
              <span class="text-sm text-gray-400 w-8">{{ count }}</span>
            </div>
          </div>
        </div>

        <div v-if="!currentUser" class="bg-gray-50 rounded-xl p-6 text-center mb-6">
          <p class="text-gray-500 mb-3">登录后可发表您的评价</p>
          <el-button type="primary" @click="goLogin" round>去登录</el-button>
        </div>

        <div v-else-if="alreadyReviewed" class="bg-green-50 rounded-xl p-4 text-center mb-6 text-green-600 text-sm">
          <el-icon class="mr-1"><CircleCheckFilled /></el-icon>
          您已评价过该景点，感谢您的反馈！
        </div>

        <div v-else class="bg-gray-50 rounded-xl p-6 mb-8">
          <h3 class="font-semibold text-gray-700 mb-4">发表评价</h3>
          <div class="mb-4">
            <label class="block text-sm text-gray-500 mb-2">评分</label>
            <el-rate v-model="reviewForm.rating" :max="5" show-text />
          </div>
          <div class="mb-4">
            <label class="block text-sm text-gray-500 mb-2">评价标签（可多选）</label>
            <el-checkbox-group v-model="reviewForm.tags">
              <el-checkbox v-for="t in REVIEW_TAGS" :key="t" :label="t" border size="small" class="mr-2 mb-2" />
            </el-checkbox-group>
          </div>
          <div class="mb-4">
            <label class="block text-sm text-gray-500 mb-2">评价内容</label>
            <el-input
              v-model="reviewForm.content"
              type="textarea"
              :rows="4"
              maxlength="2000"
              show-word-limit
              placeholder="分享您的游览体验..."
            />
            <p class="text-xs text-gray-400 mt-1">提示：含违规词汇的评价将进入待审核状态，审核通过后公开展示。</p>
          </div>
          <div class="flex justify-end">
            <el-button
              type="primary"
              :loading="submitting"
              @click="submitReview"
              class="px-8 bg-green-500 border-none hover:bg-green-600"
            >
              提交评价
            </el-button>
          </div>
        </div>

        <div v-if="featuredReviews.length > 0" class="mb-8">
          <h3 class="font-semibold text-gray-700 mb-4 flex items-center gap-2">
            <el-icon color="#f59e0b"><StarFilled /></el-icon> 精华评价
          </h3>
          <div class="space-y-4">
            <div v-for="review in featuredReviews" :key="'f'+review.id" class="bg-gradient-to-r from-orange-50 to-yellow-50 rounded-xl p-5 border border-orange-100">
              <div class="flex items-center justify-between mb-2">
                <div class="flex items-center gap-3">
                  <el-avatar :size="40" class="bg-gradient-to-br from-orange-400 to-red-400 text-white">{{ review.username.charAt(0).toUpperCase() }}</el-avatar>
                  <div>
                    <span class="font-semibold text-gray-800">{{ review.username }}</span>
                    <el-rate :model-value="review.rating" disabled size="small" class="ml-2" />
                  </div>
                </div>
                <el-tag type="warning" size="small" effect="dark">精选</el-tag>
              </div>
              <div v-if="review.tags && review.tags.length" class="flex flex-wrap gap-1 mb-2">
                <el-tag v-for="t in review.tags" :key="t" size="small" type="success" effect="plain" round>{{ t }}</el-tag>
              </div>
              <p class="text-gray-700 leading-relaxed whitespace-pre-wrap">{{ review.content }}</p>
              <div v-if="review.officialReply" class="mt-3 bg-white rounded-lg p-3 border-l-4 border-green-400">
                <div class="text-green-700 text-sm font-semibold mb-1">官方回复</div>
                <p class="text-gray-600 text-sm">{{ review.officialReply }}</p>
              </div>
              <div class="mt-3 flex items-center justify-end">
                <el-button size="small" :type="helpfulClicked(review.id) ? 'primary' : 'default'" plain @click="markHelpful(review)">
                  <el-icon class="mr-1"><Pointer /></el-icon>
                  有用 {{ review.helpfulCount || 0 }}
                </el-button>
              </div>
            </div>
          </div>
        </div>

        <h3 v-if="attractionReviews.length > 0" class="font-semibold text-gray-700 mb-4">全部评价（{{ attractionReviews.length }}）</h3>

        <div v-if="attractionReviews.length === 0 && featuredReviews.length === 0" class="text-center py-12 text-gray-400">
          <el-icon :size="48" class="mb-3"><ChatDotRound /></el-icon>
          <p>暂无评价，快来发表第一条评价吧</p>
        </div>

        <div v-else class="space-y-6">
          <div v-for="review in attractionReviews" :key="review.id" class="pb-6 border-b border-gray-50 last:border-0 last:pb-0">
            <div class="flex items-start gap-4">
              <el-avatar :size="44" class="bg-gradient-to-br from-green-400 to-teal-500 text-white flex-shrink-0">
                {{ review.username.charAt(0).toUpperCase() }}
              </el-avatar>
              <div class="flex-1 min-w-0">
                <div class="flex items-center justify-between flex-wrap gap-2">
                  <span class="font-semibold text-gray-800">{{ review.username }}</span>
                  <span class="text-xs text-gray-400">{{ formatDate(review.createdAt) }}</span>
                </div>
                <el-rate :model-value="review.rating" disabled size="small" class="mt-1" />
                <div v-if="review.tags && review.tags.length" class="flex flex-wrap gap-1 mt-2">
                  <el-tag v-for="t in review.tags" :key="t" size="small" type="info" effect="plain" round>{{ t }}</el-tag>
                </div>
                <p class="text-gray-600 mt-2 leading-relaxed whitespace-pre-wrap">{{ review.content }}</p>

                <div v-if="review.officialReply" class="mt-3 bg-green-50 border-l-4 border-green-400 rounded-r-lg p-3">
                  <div class="flex items-center gap-2 text-green-700 text-sm font-semibold mb-1">
                    <el-icon><Service /></el-icon> 官方回复
                    <span class="text-xs text-gray-400 font-normal">{{ review.officialRepliedAt ? formatDate(review.officialRepliedAt) : '' }}</span>
                  </div>
                  <p class="text-gray-700 text-sm leading-relaxed whitespace-pre-wrap">{{ review.officialReply }}</p>
                </div>

                <div class="mt-2 flex items-center gap-4">
                  <el-button link type="info" size="small" @click="openReport(review)">
                    <el-icon class="mr-1"><Warning /></el-icon>举报
                  </el-button>
                  <el-button link size="small" :type="helpfulClicked(review.id) ? 'primary' : 'info'" @click="markHelpful(review)">
                    <el-icon class="mr-1"><Pointer /></el-icon>有用 {{ review.helpfulCount || 0 }}
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-else class="container mx-auto px-4 py-20 text-center">
      <p class="text-gray-400">景点不存在或已下架</p>
      <el-button type="primary" class="mt-4" @click="$router.push('/attractions')">返回景点列表</el-button>
    </div>

    <el-dialog v-model="reportDialogVisible" title="举报评价" width="440px">
      <div class="mb-3 text-sm text-gray-500">举报后将由管理员审核，恶意举报可能被限制。</div>
      <el-radio-group v-model="reportReason" class="flex flex-col gap-2">
        <el-radio label="广告/垃圾内容">广告或垃圾内容</el-radio>
        <el-radio label="违法违规">违法违规内容</el-radio>
        <el-radio label="人身攻击/辱骂">人身攻击或辱骂</el-radio>
        <el-radio label="虚假信息">虚假信息</el-radio>
        <el-radio label="其他">其他</el-radio>
      </el-radio-group>
      <template #footer>
        <el-button @click="reportDialogVisible = false">取消</el-button>
        <el-button type="warning" @click="submitReport">提交举报</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="bookingDialogVisible" title="预订门票" width="90%" :max-width="500" center destroy-on-close>
      <div v-if="attraction" class="text-center mb-6">
        <h3 class="text-xl font-bold text-gray-800 mb-2">{{ attraction.name }}</h3>
        <p class="text-gray-500 text-sm">
          <span class="text-orange-500 font-bold">¥{{ attraction.price }}/人</span>
        </p>
      </div>
      <el-form :model="bookingForm" label-width="80px" size="large" class="px-2">
        <el-form-item label="预订日期">
          <el-date-picker
            v-model="bookingForm.date"
            type="date"
            placeholder="选择游玩日期"
            class="w-full"
            :disabled-date="(time: Date) => time.getTime() < Date.now() - 8.64e7"
          />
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
        <div class="bg-gray-50 p-4 rounded-xl mt-6 flex justify-between items-center">
          <span class="text-gray-600">支付总额</span>
          <span class="text-3xl font-bold text-orange-500">¥{{ (attraction?.price || 0) * bookingForm.count }}</span>
        </div>
      </el-form>
      <template #footer>
        <span class="dialog-footer flex gap-4 justify-center mt-4">
          <el-button size="large" @click="bookingDialogVisible = false">取消</el-button>
          <el-button
            type="primary"
            size="large"
            :loading="booking"
            @click="submitBooking"
            class="px-8 bg-gradient-to-r from-orange-500 to-red-500 border-none"
          >确认支付</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Location, Timer, Star, CircleCheckFilled, ChatDotRound, Service, Warning, StarFilled, Pointer } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getAttractionById, type Attraction } from '@/utils/attractions'
import { useReview, REVIEW_TAGS } from '@/composables/useReview'
import { getStorage } from '@/utils/storage'

const route = useRoute()
const router = useRouter()

const attraction = ref<Attraction | undefined>(undefined)
const { getApprovedByAttraction, getAttractionStats, hasUserReviewed, addReview, addReport, getFeaturedReviews, incrementHelpful } = useReview()

const currentUser = ref<any>(null)
const reviewForm = ref({ rating: 5, content: '', tags: [] as string[] })
const submitting = ref(false)
const bookingDialogVisible = ref(false)
const booking = ref(false)
const bookingForm = ref({ date: '', count: 1, name: '', phone: '' })
const isFav = ref(false)

const reportDialogVisible = ref(false)
const reportTargetId = ref<number | null>(null)
const reportReason = ref('广告/垃圾内容')

const stableUserId = computed(() => {
  if (!currentUser.value) return 0
  if (currentUser.value.id) return Number(currentUser.value.id)
  const name = currentUser.value.username || ''
  let hash = 0
  for (let i = 0; i < name.length; i++) {
    hash = ((hash << 5) - hash) + name.charCodeAt(i)
    hash |= 0
  }
  return Math.abs(hash) + 10000
})

const attractionReviews = ref<ReturnType<typeof getApprovedByAttraction>>([])
const featuredReviews = ref<ReturnType<typeof getApprovedByAttraction>>([])
const stats = ref<ReturnType<typeof getAttractionStats>>({
  averageRating: 0,
  count: 0,
  distribution: [0, 0, 0, 0, 0]
})

const alreadyReviewed = computed(() => {
  if (!currentUser.value || !attraction.value) return false
  return hasUserReviewed(stableUserId.value, attraction.value.id)
})

const loadData = () => {
  const id = Number(route.params.id)
  attraction.value = getAttractionById(id)
  if (attraction.value) {
    attractionReviews.value = getApprovedByAttraction(attraction.value.id)
    featuredReviews.value = getFeaturedReviews('DETAIL').filter((r) => r.attractionId === attraction.value!.id)
    stats.value = getAttractionStats(attraction.value.id)
  }

  try {
    currentUser.value = JSON.parse(localStorage.getItem('user') || 'null')
  } catch {
    currentUser.value = null
  }

  if (currentUser.value) {
    const favs = getStorage<any[]>('user_favorites', [])
    isFav.value = favs.some((f) => f.id === attraction.value?.id)
  }
}

const submitReview = () => {
  if (!currentUser.value || !attraction.value) return
  submitting.value = true

  const result = addReview({
    userId: stableUserId.value,
    username: currentUser.value.username || '游客',
    attractionId: attraction.value.id,
    attractionName: attraction.value.name,
    rating: reviewForm.value.rating,
    content: reviewForm.value.content,
    tags: reviewForm.value.tags
  })

  submitting.value = false

  if (result.success) {
    if (result.blocked) {
      ElMessage.warning(result.message)
    } else {
      ElMessage.success(result.message)
    }
    reviewForm.value = { rating: 5, content: '', tags: [] }
    loadData()
  } else {
    ElMessage.warning(result.message)
  }
}

const openReport = (review: any) => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后再举报')
    router.push('/login')
    return
  }
  reportTargetId.value = review.id
  reportReason.value = '广告/垃圾内容'
  reportDialogVisible.value = true
}

const submitReport = () => {
  if (reportTargetId.value === null) return
  const r = addReport({
    reviewId: reportTargetId.value,
    reporterId: stableUserId.value,
    reporterName: currentUser.value.username || '游客',
    reason: reportReason.value
  })
  if (r.success) {
    ElMessage.success(r.message)
    reportDialogVisible.value = false
  } else {
    ElMessage.warning(r.message)
  }
}

const helpfulClicked = (reviewId: number) => {
  return !!localStorage.getItem(`helpful_${stableUserId.value}_${reviewId}`)
}

const markHelpful = (review: any) => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }
  const r = incrementHelpful(review.id, stableUserId.value)
  if (r.success) {
    ElMessage.success(r.message)
    loadData()
  } else {
    ElMessage.info(r.message)
  }
}

const toggleFavorite = () => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后收藏')
    router.push('/login')
    return
  }
  const stored = getStorage<any[]>('user_favorites', [])
  if (isFav.value) {
    const updated = stored.filter((f) => f.id !== attraction.value?.id)
    localStorage.setItem('user_favorites', JSON.stringify(updated))
    isFav.value = false
    ElMessage.success('已取消收藏')
  } else {
    stored.push({
      id: attraction.value!.id,
      name: attraction.value!.name,
      desc: attraction.value!.description,
      image: attraction.value!.mainImage
    })
    localStorage.setItem('user_favorites', JSON.stringify(stored))
    isFav.value = true
    ElMessage.success('收藏成功')
  }
}

const openBooking = () => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后预订')
    router.push('/login')
    return
  }
  bookingForm.value = {
    date: '',
    count: 1,
    name: currentUser.value.username || '',
    phone: ''
  }
  bookingDialogVisible.value = true
}

const submitBooking = () => {
  if (!bookingForm.value.date || !bookingForm.value.name || !bookingForm.value.phone) {
    ElMessage.warning('请填写完整预订信息')
    return
  }
  booking.value = true
  setTimeout(() => {
    const newOrder = {
      orderId: `ORD-${Date.now()}`,
      user: currentUser.value.username || bookingForm.value.name,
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

    booking.value = false
    bookingDialogVisible.value = false
    ElMessage.success('预订成功！凭短信入园')
  }, 1000)
}

const formatDate = (iso: string) => {
  try {
    const d = new Date(iso)
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
  } catch {
    return iso
  }
}

const goLogin = () => {
  router.push({ path: '/login', query: { redirect: route.fullPath } })
}

onMounted(loadData)
</script>
