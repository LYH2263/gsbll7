<template>
  <div class="space-y-6">
    <!-- Tabs + seed -->
    <div class="bg-white rounded-xl shadow-sm p-2 flex gap-2 items-center">
      <button
        v-for="t in tabs"
        :key="t.value"
        @click="activeTab = t.value"
        :class="['px-5 py-2.5 rounded-lg font-medium transition-all',
          activeTab === t.value ? 'bg-blue-600 text-white shadow' : 'text-gray-600 hover:bg-gray-100']"
      >
        {{ t.label }}
      </button>
      <div class="flex-grow"></div>
      <el-button v-if="!hasData" type="primary" plain @click="doSeed">生成演示数据</el-button>
    </div>

    <!-- ================= Overview ================= -->
    <div v-show="activeTab === 'overview'" class="space-y-6">
      <div class="flex items-center gap-3">
        <el-radio-group v-model="overviewDays" @change="renderCharts">
          <el-radio-button :label="7">近 7 日</el-radio-button>
          <el-radio-button :label="30">近 30 日</el-radio-button>
        </el-radio-group>
      </div>

      <div class="grid grid-cols-2 lg:grid-cols-5 gap-4">
        <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
          <p class="text-sm text-gray-500">评价量</p>
          <h3 class="text-2xl font-bold text-gray-800">{{ ov.totalVolume }}</h3>
        </div>
        <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
          <p class="text-sm text-gray-500">平均分(已通过)</p>
          <h3 class="text-2xl font-bold text-orange-500">{{ ov.approvedAvg.toFixed(1) }}</h3>
        </div>
        <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
          <p class="text-sm text-gray-500">待审核积压</p>
          <h3 class="text-2xl font-bold text-yellow-600">{{ ov.pendingBacklog }}</h3>
        </div>
        <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
          <p class="text-sm text-gray-500">举报待处理</p>
          <h3 class="text-2xl font-bold text-red-500">{{ ov.reportPending }}</h3>
        </div>
        <div class="bg-white p-5 rounded-xl shadow-sm border border-gray-100">
          <p class="text-sm text-gray-500">敏感词进审</p>
          <h3 class="text-2xl font-bold text-purple-500">{{ ov.sensitivePending }}</h3>
        </div>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
          <h3 class="text-lg font-bold text-gray-800 mb-4">评价量与平均分趋势</h3>
          <div ref="trendRef" class="h-72 w-full"></div>
        </div>
        <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
          <h3 class="text-lg font-bold text-gray-800 mb-4">各标签评价占比</h3>
          <div ref="tagRef" class="h-72 w-full"></div>
        </div>
      </div>
    </div>

    <!-- ================= Ranking ================= -->
    <div v-show="activeTab === 'ranking'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 space-y-5">
      <div class="flex flex-wrap items-center gap-3">
        <el-date-picker
          v-model="rankRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          class="!w-64"
        />
        <el-select v-model="rankSort" class="w-36">
          <el-option label="按平均分" value="avg" />
          <el-option label="按评价量" value="count" />
          <el-option label="按好评率" value="goodRate" />
        </el-select>
        <el-button @click="rankRange = null">重置</el-button>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div>
          <h4 class="font-bold text-green-600 mb-3">Top 榜（口碑最佳）</h4>
          <el-table :data="topList" size="small" @row-click="drillDown">
            <el-table-column type="index" width="50" />
            <el-table-column prop="attractionName" label="景点" />
            <el-table-column prop="avg" label="平均分" width="90" />
            <el-table-column prop="count" label="评价量" width="90" />
            <el-table-column label="好评率" width="90">
              <template #default="{ row }">{{ row.goodRate }}%</template>
            </el-table-column>
          </el-table>
        </div>
        <div>
          <h4 class="font-bold text-red-500 mb-3">Bottom 榜（待改进）</h4>
          <el-table :data="bottomList" size="small" @row-click="drillDown">
            <el-table-column type="index" width="50" />
            <el-table-column prop="attractionName" label="景点" />
            <el-table-column prop="avg" label="平均分" width="90" />
            <el-table-column prop="count" label="评价量" width="90" />
            <el-table-column label="好评率" width="90">
              <template #default="{ row }">{{ row.goodRate }}%</template>
            </el-table-column>
          </el-table>
        </div>
      </div>

      <el-dialog v-model="drillVisible" :title="`${drillName} · 评价明细`" width="90%" :max-width="640">
        <div class="space-y-3 max-h-96 overflow-y-auto">
          <div v-for="rv in drillReviews" :key="rv.id" class="border border-gray-100 rounded-lg p-3">
            <div class="flex items-center justify-between mb-1">
              <span class="font-medium text-gray-700">{{ rv.username }}</span>
              <div class="flex items-center gap-2">
                <el-rate :model-value="rv.rating" disabled size="small" />
                <el-tag :type="statusType(rv.status)" size="small">{{ statusText(rv.status) }}</el-tag>
              </div>
            </div>
            <p class="text-sm text-gray-600">{{ rv.content }}</p>
          </div>
          <div v-if="!drillReviews.length" class="text-center text-gray-400 py-6">暂无评价</div>
        </div>
      </el-dialog>
    </div>

    <!-- ================= Negative governance ================= -->
    <div v-show="activeTab === 'negative'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 space-y-4">
      <div class="flex items-center gap-3">
        <span class="text-sm text-gray-500">差评（评分 ≤ 2）治理闭环</span>
        <el-select v-model="negFilter" class="w-36">
          <el-option label="全部" value="all" />
          <el-option label="待处理" value="pending" />
          <el-option label="处理中" value="processing" />
          <el-option label="已闭环" value="closed" />
        </el-select>
      </div>
      <el-table :data="negRows" size="small">
        <el-table-column prop="attractionName" label="景点" width="120" />
        <el-table-column prop="username" label="用户" width="90" />
        <el-table-column label="评分" width="80">
          <template #default="{ row }"><el-rate :model-value="row.rating" disabled size="small" /></template>
        </el-table-column>
        <el-table-column prop="content" label="内容" min-width="180" show-overflow-tooltip />
        <el-table-column label="处理人" width="100">
          <template #default="{ row }">{{ row.handler || '—' }}</template>
        </el-table-column>
        <el-table-column label="处理状态" width="100">
          <template #default="{ row }">
            <el-tag :type="handleType(row.handleStatus)" size="small">{{ handleText(row.handleStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openGovern(row)">处理</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="governVisible" title="差评处理" width="90%" :max-width="560">
        <div v-if="governTarget" class="bg-gray-50 rounded-lg p-3 mb-4 text-sm text-gray-600">
          {{ governTarget.attractionName }} · {{ governTarget.username }}：{{ governTarget.content }}
        </div>
        <el-form label-width="82px">
          <el-form-item label="处理人">
            <el-input v-model="governForm.handler" placeholder="分配处理人" />
          </el-form-item>
          <el-form-item label="处理状态">
            <el-select v-model="governForm.status" class="w-full">
              <el-option label="待处理" value="pending" />
              <el-option label="处理中" value="processing" />
              <el-option label="已闭环" value="closed" />
            </el-select>
          </el-form-item>
          <el-form-item label="处理备注">
            <el-input v-model="governForm.note" type="textarea" :rows="3" placeholder="记录处理过程/结果" />
          </el-form-item>
          <el-form-item label="联动操作">
            <el-checkbox v-model="governForm.hide">同时隐藏该评价</el-checkbox>
          </el-form-item>
          <el-form-item label="官方回复">
            <el-input v-model="governForm.reply" type="textarea" :rows="2" placeholder="选填：闭环时同步官方回复" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="governVisible = false">取消</el-button>
          <el-button type="primary" @click="submitGovern">保存</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- ================= Weekly reports ================= -->
    <div v-show="activeTab === 'weekly'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 space-y-4">
      <div class="flex items-center justify-between">
        <h3 class="text-lg font-bold text-gray-800">自动周报</h3>
        <el-button type="primary" @click="regenWeekly">重新生成周报</el-button>
      </div>
      <el-table :data="weeklyReports" size="small">
        <el-table-column prop="weekLabel" label="周次" width="110" />
        <el-table-column label="周期" width="200">
          <template #default="{ row }">{{ fmtDay(row.weekStart) }} ~ {{ fmtDay(row.weekEnd) }}</template>
        </el-table-column>
        <el-table-column prop="reviewCount" label="评价量" width="80" />
        <el-table-column label="均分" width="90">
          <template #default="{ row }">{{ row.avgRating }} <span :class="row.avgDelta >= 0 ? 'text-green-500' : 'text-red-500'" class="text-xs">({{ row.avgDelta >= 0 ? '+' : '' }}{{ row.avgDelta }})</span></template>
        </el-table-column>
        <el-table-column prop="newReports" label="新增举报" width="90" />
        <el-table-column prop="sensitiveHits" label="敏感命中" width="90" />
        <el-table-column label="差评闭环率" width="110">
          <template #default="{ row }">{{ row.closeRate }}%</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="viewWeekly(row)">详情</el-button>
            <el-button link type="success" size="small" @click="exportWeeklyMarkdown(row)">导出MD</el-button>
            <el-button link type="warning" size="small" @click="exportWeeklyCsv(row)">导出CSV</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="weeklyVisible" :title="weeklyTarget?.weekLabel + ' 周报详情'" width="90%" :max-width="560">
        <div v-if="weeklyTarget" class="space-y-2 text-sm text-gray-700">
          <p>统计周期：{{ fmtDay(weeklyTarget.weekStart) }} ~ {{ fmtDay(weeklyTarget.weekEnd) }}</p>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="评价量">{{ weeklyTarget.reviewCount }}</el-descriptions-item>
            <el-descriptions-item label="已通过均分">{{ weeklyTarget.avgRating }}</el-descriptions-item>
            <el-descriptions-item label="均分环比">{{ weeklyTarget.avgDelta >= 0 ? '+' : '' }}{{ weeklyTarget.avgDelta }}</el-descriptions-item>
            <el-descriptions-item label="新增举报">{{ weeklyTarget.newReports }}</el-descriptions-item>
            <el-descriptions-item label="敏感词进审">{{ weeklyTarget.sensitiveHits }}</el-descriptions-item>
            <el-descriptions-item label="差评总数">{{ weeklyTarget.negativeTotal }}</el-descriptions-item>
            <el-descriptions-item label="差评闭环">{{ weeklyTarget.negativeClosed }}</el-descriptions-item>
            <el-descriptions-item label="闭环率">{{ weeklyTarget.closeRate }}%</el-descriptions-item>
          </el-descriptions>
          <p class="bg-gray-50 rounded-lg p-3 text-gray-600 mt-2">{{ weeklyTarget.summary }}</p>
        </div>
      </el-dialog>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, reactive, onMounted, watch, nextTick, onUnmounted } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { useReviewAnalytics, type RankingRow, type WeeklyReport } from '@/composables/useReviewAnalytics'
import type { Review, HandleStatus } from '@/composables/useReviews'

const {
  hasData,
  refresh,
  overview,
  ranking,
  detailOf,
  negativeList,
  handleNegative,
  generateWeekly,
  exportWeeklyCsv,
  exportWeeklyMarkdown,
  seedDemoData,
  weeklyReports
} = useReviewAnalytics()

refresh()

const tabs = [
  { label: '运营总览', value: 'overview' },
  { label: '口碑排行', value: 'ranking' },
  { label: '差评治理', value: 'negative' },
  { label: '自动周报', value: 'weekly' }
]
const activeTab = ref('overview')

// ---------- Overview ----------
const overviewDays = ref(7)
const ovComputed = computed(() => overview(overviewDays.value).value)
const ov = ovComputed
const trendRef = ref<HTMLElement | null>(null)
const tagRef = ref<HTMLElement | null>(null)
let trendChart: echarts.ECharts | null = null
let tagChart: echarts.ECharts | null = null

const renderCharts = async () => {
  await nextTick()
  const data = ovComputed.value
  if (trendRef.value) {
    trendChart = trendChart || echarts.init(trendRef.value)
    trendChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['评价量', '平均分'] },
      grid: { top: 40, right: 40, bottom: 30, left: 40, containLabel: true },
      xAxis: { type: 'category', data: data.dates },
      yAxis: [
        { type: 'value', name: '评价量' },
        { type: 'value', name: '平均分', min: 0, max: 5, position: 'right' }
      ],
      series: [
        { name: '评价量', type: 'bar', data: data.volumeTrend, itemStyle: { color: '#3b82f6' } },
        { name: '平均分', type: 'line', yAxisIndex: 1, smooth: true, data: data.avgTrend, itemStyle: { color: '#f59e0b' } }
      ]
    })
  }
  if (tagRef.value) {
    tagChart = tagChart || echarts.init(tagRef.value)
    tagChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      legend: { bottom: 0 },
      series: [
        {
          name: '标签占比',
          type: 'pie',
          radius: ['40%', '65%'],
          data: data.tagRatio,
          emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(0,0,0,0.2)' } }
        }
      ]
    })
  }
}

watch(ovComputed, () => renderCharts())

// ---------- Ranking ----------
const rankRange = ref<[string, string] | null>(null)
const rankSort = ref<'avg' | 'count' | 'goodRate'>('avg')

const rankRows = computed<RankingRow[]>(() => {
  const start = rankRange.value ? new Date(rankRange.value[0]).setHours(0, 0, 0, 0) : null
  const end = rankRange.value ? new Date(rankRange.value[1]).setHours(23, 59, 59, 999) : null
  const rows = [...ranking(start, end).value]
  rows.sort((a, b) => (b[rankSort.value] as number) - (a[rankSort.value] as number))
  return rows
})
const topList = computed(() => rankRows.value.slice(0, 5))
const bottomList = computed(() => [...rankRows.value].reverse().slice(0, 5))

const drillVisible = ref(false)
const drillName = ref('')
const drillReviews = ref<Review[]>([])
const drillDown = (row: RankingRow) => {
  drillName.value = row.attractionName
  drillReviews.value = detailOf(row.attractionId).value
  drillVisible.value = true
}

// ---------- Negative governance ----------
const negFilter = ref<HandleStatus | 'all'>('all')
const negRows = computed(() => negativeList(negFilter.value).value)
const governVisible = ref(false)
const governTarget = ref<Review | null>(null)
const governForm = reactive<{ handler: string; note: string; status: HandleStatus; hide: boolean; reply: string }>({
  handler: '', note: '', status: 'pending', hide: false, reply: ''
})
const openGovern = (row: Review) => {
  governTarget.value = row
  governForm.handler = row.handler || ''
  governForm.note = row.handleNote || ''
  governForm.status = (row.handleStatus || 'pending') as HandleStatus
  governForm.hide = row.status === 'hidden'
  governForm.reply = row.officialReply || ''
  governVisible.value = true
}
const submitGovern = () => {
  if (!governTarget.value) return
  handleNegative(governTarget.value.id, governForm.handler.trim(), governForm.note.trim(), governForm.status, {
    hide: governForm.hide,
    reply: governForm.reply.trim() || undefined
  })
  ElMessage.success({ message: '处理已保存', duration: 1500 })
  governVisible.value = false
}

// ---------- Weekly ----------
const weeklyVisible = ref(false)
const weeklyTarget = ref<WeeklyReport | null>(null)
const viewWeekly = (row: WeeklyReport) => {
  weeklyTarget.value = row
  weeklyVisible.value = true
}
const regenWeekly = () => {
  generateWeekly()
  ElMessage.success({ message: '周报已重新生成', duration: 1500 })
}

// ---------- Seed ----------
const doSeed = () => {
  if (seedDemoData()) {
    ElMessage.success({ message: '演示数据已生成', duration: 1500 })
    renderCharts()
  } else {
    ElMessage.info({ message: '已存在评价数据，无需重复生成', duration: 1500 })
  }
}

// ---------- Display helpers ----------
const statusType = (s: string) => (({ approved: 'success', pending: 'warning', hidden: 'info' } as Record<string, string>)[s] || 'info')
const statusText = (s: string) => (({ approved: '已通过', pending: '待审核', hidden: '已隐藏' } as Record<string, string>)[s] || s)
const handleType = (s?: string) => (({ pending: 'warning', processing: 'primary', closed: 'success' } as Record<string, string>)[s || 'pending'] || 'warning')
const handleText = (s?: string) => (({ pending: '待处理', processing: '处理中', closed: '已闭环' } as Record<string, string>)[s || 'pending'] || '待处理')
const fmtDay = (ts: number) => new Date(ts).toLocaleDateString()

const onResize = () => {
  trendChart?.resize()
  tagChart?.resize()
}

onMounted(() => {
  renderCharts()
  window.addEventListener('resize', onResize)
})
onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  trendChart?.dispose()
  tagChart?.dispose()
})
</script>
