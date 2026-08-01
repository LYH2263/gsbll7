<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between flex-wrap gap-3">
      <div>
        <h2 class="text-xl font-bold text-gray-800">评价运营总览</h2>
        <p class="text-sm text-gray-400 mt-1">实时掌握评价趋势、审核积压与敏感词命中情况</p>
      </div>
      <el-radio-group v-model="range" @change="loadData">
        <el-radio-button :label="7">近 7 日</el-radio-button>
        <el-radio-button :label="30">近 30 日</el-radio-button>
      </el-radio-group>
    </div>

    <!-- Stat cards -->
    <div class="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4" v-loading="loading">
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-sm text-gray-500 mb-1">评价总量</p>
        <h3 class="text-2xl font-bold text-gray-800">{{ data?.totalReviews ?? '-' }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-sm text-gray-500 mb-1">平均分</p>
        <h3 class="text-2xl font-bold text-orange-500">
          {{ data?.averageRating?.toFixed(1) ?? '-' }}
          <span class="text-xs ml-1" :class="(data?.averageChange ?? 0) >= 0 ? 'text-green-500' : 'text-red-500'">
            {{ data ? (data.averageChange >= 0 ? '+' : '') + data.averageChange : '' }}
          </span>
        </h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100 cursor-pointer hover:shadow-md transition-shadow" @click="$router.push('/admin/reviews')">
        <p class="text-sm text-gray-500 mb-1">待审核积压</p>
        <h3 class="text-2xl font-bold text-yellow-500">{{ data?.pendingCount ?? '-' }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100 cursor-pointer hover:shadow-md transition-shadow" @click="$router.push('/admin/review-reports')">
        <p class="text-sm text-gray-500 mb-1">举报待处理</p>
        <h3 class="text-2xl font-bold text-red-500">{{ data?.reportPendingCount ?? '-' }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100 cursor-pointer hover:shadow-md transition-shadow" @click="$router.push('/admin/sensitive-words')">
        <p class="text-sm text-gray-500 mb-1">敏感词命中</p>
        <h3 class="text-2xl font-bold text-purple-500">{{ data?.sensitiveHitCount ?? '-' }}</h3>
        <p class="text-xs text-gray-400 mt-1">其中进审 {{ data?.sensitiveIntoReviewCount ?? 0 }}</p>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-sm text-gray-500 mb-1">新增举报</p>
        <h3 class="text-2xl font-bold text-gray-700">{{ data?.newReportCount ?? '-' }}</h3>
      </div>
    </div>

    <!-- Charts -->
    <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 lg:col-span-2">
        <h3 class="text-base font-bold text-gray-800 mb-4">评价量与平均分趋势</h3>
        <div ref="trendRef" class="h-80 w-full"></div>
      </div>
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4">评分分布</h3>
        <div ref="ratingRef" class="h-80 w-full"></div>
      </div>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4">标签评价占比</h3>
        <div ref="tagRef" class="h-72 w-full"></div>
      </div>
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <div class="flex items-center justify-between mb-4">
          <h3 class="text-base font-bold text-gray-800">口碑排行榜</h3>
          <el-button link type="primary" @click="$router.push('/admin/review-ranking')">查看完整排行</el-button>
        </div>
        <div class="space-y-3">
          <div v-for="(item, i) in topRanking" :key="item.attractionId" class="flex items-center gap-3">
            <span class="w-6 h-6 rounded-full flex items-center justify-center text-xs font-bold"
              :class="i < 3 ? 'bg-orange-100 text-orange-600' : 'bg-gray-100 text-gray-500'">{{ i + 1 }}</span>
            <span class="flex-1 text-sm text-gray-700 truncate">{{ item.attractionName }}</span>
            <el-rate :model-value="item.averageRating" disabled size="small" />
            <span class="text-sm font-semibold text-orange-500 w-10 text-right">{{ item.averageRating.toFixed(1) }}</span>
            <span class="text-xs text-gray-400 w-14 text-right">{{ item.reviewCount }} 条</span>
          </div>
          <el-empty v-if="topRanking.length === 0" description="暂无数据" :image-size="60" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { analyticsApi, type OverviewData, type RankingRow } from '@/api/analytics'

const loading = ref(false)
const range = ref<7 | 30>(7)
const data = ref<OverviewData | null>(null)
const topRanking = ref<RankingRow[]>([])

const trendRef = ref<HTMLElement | null>(null)
const ratingRef = ref<HTMLElement | null>(null)
const tagRef = ref<HTMLElement | null>(null)
let trendChart: echarts.ECharts | null = null
let ratingChart: echarts.ECharts | null = null
let tagChart: echarts.ECharts | null = null

const loadData = async () => {
  loading.value = true
  try {
    const [ov, rank] = await Promise.all([
      analyticsApi.overview(range.value),
      analyticsApi.ranking({ sort: 'average' })
    ])
    data.value = ov
    topRanking.value = rank.slice(0, 5)
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

const renderCharts = () => {
  if (!data.value) return
  if (trendRef.value) {
    trendChart?.dispose()
    trendChart = echarts.init(trendRef.value)
    trendChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['评价量', '平均分'], top: 0 },
      grid: { top: 40, right: 50, bottom: 30, left: 40 },
      xAxis: { type: 'category', data: data.value.trendDates, axisLabel: { rotate: range.value === 30 ? 45 : 0 } },
      yAxis: [
        { type: 'value', name: '评价量', minInterval: 1 },
        { type: 'value', name: '平均分', min: 0, max: 5 }
      ],
      series: [
        {
          name: '评价量', type: 'bar', data: data.value.trendCounts,
          itemStyle: { color: '#10b981', borderRadius: [4, 4, 0, 0] }, barMaxWidth: 24
        },
        {
          name: '平均分', type: 'line', yAxisIndex: 1, smooth: true,
          data: data.value.trendAverages, itemStyle: { color: '#f59e0b' }, lineStyle: { width: 3 }
        }
      ]
    })
  }
  if (ratingRef.value) {
    ratingChart?.dispose()
    ratingChart = echarts.init(ratingRef.value)
    const dist = data.value.ratingDistribution
    ratingChart.setOption({
      tooltip: { trigger: 'item' },
      series: [{
        type: 'pie', radius: ['45%', '70%'],
        data: [5, 4, 3, 2, 1].map((s) => ({ name: s + '星', value: dist[s] || 0 })),
        label: { formatter: '{b}: {c}' },
        color: ['#10b981', '#34d399', '#fbbf24', '#fb923c', '#ef4444']
      }]
    })
  }
  if (tagRef.value) {
    tagChart?.dispose()
    tagChart = echarts.init(tagRef.value)
    const tags = data.value.tagDistribution
    tagChart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { top: 10, right: 30, bottom: 20, left: 50 },
      xAxis: { type: 'value' },
      yAxis: { type: 'category', data: tags.map((t) => t.tag).reverse() },
      series: [{
        type: 'bar',
        data: tags.map((t) => t.count).reverse(),
        itemStyle: { color: '#3b82f6', borderRadius: [0, 4, 4, 0] },
        label: { show: true, position: 'right', formatter: '{c}' }
      }]
    })
  }
}

const onResize = () => {
  trendChart?.resize()
  ratingChart?.resize()
  tagChart?.resize()
}

onMounted(loadData)
window.addEventListener('resize', onResize)
onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  trendChart?.dispose()
  ratingChart?.dispose()
  tagChart?.dispose()
})
</script>
