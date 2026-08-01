<template>
  <div class="min-h-screen bg-gray-50 pt-24 pb-12 px-4 md:px-8">
    <div class="container mx-auto max-w-4xl" v-if="spot">
      <!-- Attraction Info -->
      <div class="bg-white rounded-2xl shadow-sm overflow-hidden border border-gray-100 mb-8">
        <div class="relative h-72 md:h-96">
          <img :src="spot.mainImage" :alt="spot.name" class="w-full h-full object-cover">
          <div class="absolute top-4 right-4 bg-white/90 backdrop-blur-sm px-3 py-1 rounded-full text-sm font-bold text-orange-500 shadow-sm">
            ¥{{ spot.price }}起
          </div>
          <div class="absolute bottom-0 left-0 right-0 bg-gradient-to-t from-black/70 to-transparent p-6 pt-16">
            <h1 class="text-3xl font-bold text-white mb-1">{{ spot.name }}</h1>
            <div class="flex items-center text-white/90 text-sm">
              <el-icon class="mr-1"><Location /></el-icon> {{ spot.region }}
              <span class="w-px h-3 bg-white/40 mx-3"></span>
              <el-icon class="mr-1"><Timer /></el-icon> {{ spot.openTime }}
            </div>
          </div>
        </div>
        <div class="p-6">
          <p class="text-gray-600 leading-relaxed text-sm">{{ spot.description }}</p>
        </div>
      </div>

      <!-- Featured Reviews Section -->
      <div v-if="featuredReviews.length > 0" class="bg-white rounded-2xl shadow-sm border border-yellow-100 p-6 md:p-8 mb-8">
        <div class="flex flex-col md:flex-row md:items-center justify-between gap-3 mb-4">
          <h2 class="text-xl font-bold text-gray-800 border-l-4 border-yellow-400 pl-4">精华评价</h2>
          <div class="flex items-center gap-2 flex-wrap">
            <el-check-tag
              :checked="featuredTag === ''"
              @change="featuredTag = ''; refreshFeatured()"
              class="cursor-pointer"
            >全部</el-check-tag>
            <el-check-tag
              v-for="tag in REVIEW_TAGS"
              :key="tag"
              :checked="featuredTag === tag"
              @change="featuredTag = tag; refreshFeatured()"
              class="cursor-pointer"
            >{{ tag }}</el-check-tag>
          </div>
        </div>
        <div class="space-y-4">
          <div v-for="review in featuredReviews" :key="review.id" class="bg-yellow-50/60 rounded-xl p-4 border border-yellow-100">
            <div class="flex items-center justify-between mb-2">
              <div class="flex items-center gap-3 flex-wrap">
                <span class="font-semibold text-gray-800">{{ review.username }}</span>
                <el-rate :model-value="review.rating" disabled size="small" />
                <el-tag v-for="tag in review.tags" :key="tag" size="small" effect="plain" type="warning">{{ tag }}</el-tag>
              </div>
              <span class="text-xs text-gray-400">有用 {{ review.usefulCount }}</span>
            </div>
            <p class="text-gray-600 text-sm leading-relaxed">{{ review.content }}</p>
            <div v-if="review.officialReply" class="mt-2 bg-green-50 border border-green-100 rounded-lg p-3">
              <div class="text-xs font-semibold text-green-600 mb-1">官方回复</div>
              <p class="text-sm text-gray-600 leading-relaxed">{{ review.officialReply }}</p>
            </div>
          </div>
        </div>
      </div>

      <!-- Reviews Section -->
      <div class="bg-white rounded-2xl shadow-sm border border-gray-100 p-6 md:p-8">
        <div class="flex flex-col md:flex-row md:items-center justify-between gap-4 mb-6">
          <h2 class="text-2xl font-bold text-gray-800 border-l-4 border-yellow-500 pl-4">游客评价</h2>
          <div class="flex items-center gap-3">
            <span class="text-3xl font-bold text-orange-500">{{ average > 0 ? average.toFixed(1) : '暂无' }}</span>
            <div>
              <el-rate :model-value="average" disabled allow-half />
              <div class="text-xs text-gray-400 mt-1">共 {{ reviews.length }} 条评价</div>
            </div>
          </div>
        </div>

        <!-- Submit Form -->
        <div v-if="!currentUser" class="bg-gray-50 rounded-xl p-4 mb-6 text-center text-gray-500 text-sm border border-gray-100">
          登录后可对已购票/已游览的景点发表评价，
          <router-link to="/login" class="text-green-600 hover:underline">去登录</router-link>
        </div>
        <div v-else-if="!eligible" class="bg-gray-50 rounded-xl p-4 mb-6 text-center text-gray-500 text-sm border border-gray-100">
          您还未购票或游览该景点，购票游览后即可发表评价
        </div>
        <el-form v-else class="bg-gray-50 rounded-xl p-5 mb-6 border border-gray-100" label-position="top">
          <el-form-item label="我的评分（1~5 分整数）">
            <el-rate v-model="reviewForm.rating" :max="5" />
          </el-form-item>
          <el-form-item label="评价内容">
            <el-input
              v-model="reviewForm.content"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="分享您的游览体验..."
            />
          </el-form-item>
          <el-button
            type="primary"
            class="bg-gradient-to-r from-green-500 to-teal-500 border-none px-8"
            :loading="submitting"
            @click="handleSubmit"
            round
          >
            提交评价
          </el-button>
          <div class="text-xs text-gray-400 mt-2">提示：评价内容如命中敏感词，将自动进入待审核，审核通过后公开展示</div>
        </el-form>

        <!-- Review List -->
        <div v-if="reviews.length > 0" class="space-y-4">
          <div
            v-for="review in reviews"
            :key="review.id"
            class="border-b border-gray-100 last:border-none pb-4 last:pb-0"
          >
            <div class="flex items-center justify-between mb-2">
              <div class="flex items-center gap-3 flex-wrap">
                <span class="font-semibold text-gray-800">{{ review.username }}</span>
                <el-rate :model-value="review.rating" disabled size="small" />
                <el-tag v-for="tag in review.tags" :key="tag" size="small" effect="plain" type="success">{{ tag }}</el-tag>
              </div>
              <div class="flex items-center gap-2">
                <el-button
                  v-if="currentUser && review.username !== currentUser"
                  link
                  :type="usefulState[review.id]?.voted ? 'primary' : 'info'"
                  size="small"
                  @click="handleToggleUseful(review)"
                >有用({{ usefulState[review.id]?.count || 0 }})</el-button>
                <span v-else class="text-xs text-gray-400">有用 {{ usefulState[review.id]?.count || 0 }}</span>
                <span class="text-xs text-gray-400">{{ formatTime(review.createdAt) }}</span>
                <el-button
                  v-if="currentUser && review.username !== currentUser"
                  link
                  type="danger"
                  size="small"
                  @click="openReport(review)"
                >举报</el-button>
              </div>
            </div>
            <p class="text-gray-600 text-sm leading-relaxed">{{ review.content }}</p>
            <!-- 官方回复 -->
            <div v-if="review.officialReply" class="mt-2 bg-green-50 border border-green-100 rounded-lg p-3">
              <div class="text-xs font-semibold text-green-600 mb-1">
                官方回复<template v-if="review.replyTime"> · {{ formatTime(review.replyTime) }}</template>
              </div>
              <p class="text-sm text-gray-600 leading-relaxed">{{ review.officialReply }}</p>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无评价，快来抢沙发" :image-size="80" />
      </div>

      <div class="mt-6 text-center">
        <el-button plain @click="router.back()">返回</el-button>
      </div>

      <!-- Report Dialog -->
      <el-dialog v-model="reportDialogVisible" title="举报评价" width="90%" :max-width="480" center destroy-on-close class="rounded-2xl">
        <div v-if="reportTarget" class="mb-4 bg-gray-50 rounded-lg p-3 text-sm text-gray-600 border border-gray-100">
          <span class="font-semibold text-gray-800">{{ reportTarget.username }}</span>：{{ reportTarget.content }}
        </div>
        <el-form label-position="top">
          <el-form-item label="举报原因">
            <el-radio-group v-model="reportForm.reason">
              <el-radio v-for="reason in REPORT_REASONS" :key="reason" :value="reason">{{ reason }}</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="补充说明（可选）">
            <el-input v-model="reportForm.detail" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="补充描述问题..." />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="reportDialogVisible = false">取消</el-button>
          <el-button type="danger" :loading="reporting" @click="handleSubmitReport">提交举报</el-button>
        </template>
      </el-dialog>
    </div>

    <el-empty v-else description="景点不存在" class="pt-24">
      <router-link to="/attractions">
        <el-button type="primary">返回景点列表</el-button>
      </router-link>
    </el-empty>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Location, Timer } from '@element-plus/icons-vue'
import { useAttractions } from '@/composables/useAttractions'
import { useReviews, REVIEW_TAGS, REPORT_REASONS, type Review } from '@/composables/useReviews'
import { useDistribution, type FeaturedItem } from '@/composables/useDistribution'
import { getStorage } from '@/utils/storage'

const route = useRoute()
const router = useRouter()

const { getAttractionById } = useAttractions()
const { canReview, submitReview, getAttractionReviews, getAverageRating, reportReview } = useReviews()
const { getFeaturedList, toggleUseful, usefulCount, hasVoted, ensureDistributionSeed } = useDistribution()

const spotId = Number(route.params.id)
const spot = ref(getAttractionById(spotId))

const currentUser = computed(() => getStorage<any>('user', {}).username || '')
const eligible = computed(() => spot.value ? canReview(spot.value.name, currentUser.value) : false)

const reviews = ref<Review[]>([])
const average = ref(0)

const refreshReviews = () => {
  if (spot.value) {
    reviews.value = getAttractionReviews(spot.value.id)
    average.value = getAverageRating(spot.value.id)
    refreshUsefulState()
  }
}

// Featured reviews (精华区：仅精选且已通过，支持标签筛选)
const featuredTag = ref('')
const featuredReviews = ref<FeaturedItem[]>([])
const refreshFeatured = () => {
  if (spot.value) {
    featuredReviews.value = getFeaturedList({
      attractionId: spot.value.id,
      slot: 'detail',
      tag: featuredTag.value || undefined
    })
  }
}

// Useful votes state
const usefulState = ref<Record<number, { count: number; voted: boolean }>>({})
const refreshUsefulState = () => {
  const map: Record<number, { count: number; voted: boolean }> = {}
  reviews.value.forEach(r => {
    map[r.id] = { count: usefulCount(r.id), voted: hasVoted(r.id, currentUser.value) }
  })
  usefulState.value = map
}

const handleToggleUseful = (review: Review) => {
  try {
    const result = toggleUseful(review.id, currentUser.value)
    usefulState.value = {
      ...usefulState.value,
      [review.id]: result
    }
    refreshFeatured()
  } catch (e: any) {
    ElMessage.warning({ message: e.message, duration: 1500 })
  }
}

const onReviewsUpdated = () => {
  refreshReviews()
  refreshFeatured()
}

onMounted(() => {
  ensureDistributionSeed() // 幂等：仅在无精选数据时生成
  refreshReviews()
  refreshFeatured()
  window.addEventListener('reviews-updated', onReviewsUpdated)
})

onUnmounted(() => {
  window.removeEventListener('reviews-updated', onReviewsUpdated)
})

const reviewForm = ref({
  rating: 0,
  content: ''
})
const submitting = ref(false)

const handleSubmit = () => {
  if (!spot.value) return
  submitting.value = true
  try {
    const review = submitReview({
      attractionId: spot.value.id,
      spotName: spot.value.name,
      username: currentUser.value,
      rating: reviewForm.value.rating,
      content: reviewForm.value.content
    })
    reviewForm.value = { rating: 0, content: '' }
    refreshReviews()
    if (review.status === 'pending') {
      ElMessage.warning({ message: '评价已提交，因包含需审核内容，将在审核通过后展示', duration: 2500 })
    } else {
      ElMessage.success({ message: '评价提交成功', duration: 1500 })
    }
  } catch (e: any) {
    ElMessage.warning({ message: e.message, duration: 2000 })
  } finally {
    submitting.value = false
  }
}

// Report
const reportDialogVisible = ref(false)
const reportTarget = ref<Review | null>(null)
const reportForm = ref({ reason: '', detail: '' })
const reporting = ref(false)

const openReport = (review: Review) => {
  reportTarget.value = review
  reportForm.value = { reason: '', detail: '' }
  reportDialogVisible.value = true
}

const handleSubmitReport = () => {
  if (!reportTarget.value) return
  reporting.value = true
  try {
    reportReview({
      reviewId: reportTarget.value.id,
      reporter: currentUser.value,
      reason: reportForm.value.reason,
      detail: reportForm.value.detail
    })
    reportDialogVisible.value = false
    ElMessage.success({ message: '举报已提交，我们将在核实后处理', duration: 2000 })
  } catch (e: any) {
    ElMessage.warning({ message: e.message, duration: 2000 })
  } finally {
    reporting.value = false
  }
}

const formatTime = (ts: number) => new Date(ts).toLocaleString()
</script>
