<template>
  <div class="space-y-6">
    <div class="bg-white p-4 rounded-xl shadow-sm border border-gray-100 flex items-center justify-between">
      <h3 class="text-lg font-bold text-gray-800">评价运营总览</h3>
      <el-radio-group v-model="range" @change="loadData">
        <el-radio-button label="7">近 7 日</el-radio-button>
        <el-radio-button label="30">近 30 日</el-radio-button>
      </el-radio-group>
    </div>

    <div class="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4">
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-xs text-gray-500 mb-1">区间评价量</p>
        <h3 class="text-2xl font-bold text-gray-800">{{ data.totalInRange }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-xs text-gray-500 mb-1">待审核积压</p>
        <h3 class="text-2xl font-bold text-orange-500">{{ data.pendingCount }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-xs text-gray-500 mb-1">举报待处理</p>
        <h3 class="text-2xl font-bold text-red-500">{{ data.reportPending }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-xs text-gray-500 mb-1">敏感词命中</p>
        <h3 class="text-2xl font-bold text-purple-500">{{ data.sensitiveHits }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-xs text-gray-500 mb-1">差评待闭环</p>
        <h3 class="text-2xl font-bold text-rose-500">{{ data.negativePending }}</h3>
      </div>
      <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
        <p class="text-xs text-gray-500 mb-1">已隐藏评价</p>
        <h3 class="text-2xl font-bold text-gray-500">{{ data.hiddenCount }}</h3>
      </div>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4">评价量趋势</h3>
        <div ref="countChartRef" class="h-72"></div>
      </div>
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4">平均分趋势</h3>
        <div ref="avgChartRef" class="h-72"></div>
      </div>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4">各标签评价占比</h3>
        <div ref="tagChartRef" class="h-72"></div>
      </div>
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4">运营指标说明</h3>
        <div class="space-y-3 text-sm text-gray-600 leading-relaxed">
          <div class="flex items-start gap-2">
            <el-tag type="warning" size="small">待审核</el-tag>
            <span>含敏感词或待人工审核的评价，需前往「评价审核」处理。</span>
          </div>
          <div class="flex items-start gap-2">
            <el-tag type="danger" size="small">举报</el-tag>
            <span>用户举报待处理条目，前往「举报处理」驳回或据此隐藏。</span>
          </div>
          <div class="flex items-start gap-2">
            <el-tag type="success" size="small">标签</el-tag>
            <span>风景/交通/餐饮/服务/性价比/体验，反映评价维度分布。</span>
          </div>
          <div class="flex items-start gap-2">
            <el-tag type="info" size="small">差评</el-tag>
            <span>评分≤2 的评价纳入差评治理，需在「差评治理」中分配处理人并闭环。</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { useReview } from '@/composables/useReview'

const { getDashboard } = useReview()
const range = ref<number>(7)
const countChartRef = ref<HTMLElement | null>(null)
const avgChartRef = ref<HTMLElement | null>(null)
const tagChartRef = ref<HTMLElement | null>(null)
let countChart: echarts.ECharts | null = null
let avgChart: echarts.ECharts | null = null
let tagChart: echarts.ECharts | null = null

const data = ref(getDashboard(7))

const loadData = async () => {
  data.value = getDashboard(range.value)
  await nextTick()
  renderCharts()
}

const renderCharts = () => {
  if (countChartRef.value) {
    countChart?.dispose()
    countChart = echarts.init(countChartRef.value)
    countChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { top: 20, right: 20, bottom: 30, left: 40, containLabel: true },
      xAxis: { type: 'category', data: data.value.dates, axisLabel: { fontSize: 11 } },
      yAxis: { type: 'value', minInterval: 1 },
      series: [{
        data: data.value.counts,
        type: 'bar',
        itemStyle: { color: '#10b981', borderRadius: [4, 4, 0, 0] },
        barMaxWidth: 28
      }]
    })
  }
  if (avgChartRef.value) {
    avgChart?.dispose()
    avgChart = echarts.init(avgChartRef.value)
    avgChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { top: 20, right: 20, bottom: 30, left: 40, containLabel: true },
      xAxis: { type: 'category', data: data.value.dates, axisLabel: { fontSize: 11 } },
      yAxis: { type: 'value', min: 0, max: 5 },
      series: [{
        data: data.value.averages,
        type: 'line',
        smooth: true,
        itemStyle: { color: '#f59e0b' },
        areaStyle: { color: 'rgba(245,158,11,0.15)' }
      }]
    })
  }
  if (tagChartRef.value) {
    tagChart?.dispose()
    tagChart = echarts.init(tagChartRef.value)
    const tagData = Object.entries(data.value.tagDistribution).map(([name, value]) => ({ name, value }))
    tagChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      legend: { bottom: 0, textStyle: { fontSize: 11 } },
      series: [{
        type: 'pie',
        radius: ['40%', '65%'],
        center: ['50%', '45%'],
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        data: tagData,
        color: ['#10b981', '#3b82f6', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899']
      }]
    })
  }
}

const onResize = () => {
  countChart?.resize()
  avgChart?.resize()
  tagChart?.resize()
}

onMounted(async () => {
  await nextTick()
  renderCharts()
  window.addEventListener('resize', onResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  countChart?.dispose()
  avgChart?.dispose()
  tagChart?.dispose()
})
</script>
