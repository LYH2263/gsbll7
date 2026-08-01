<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <el-tabs v-model="activeTab">
      <!-- ================= 运营总览 ================= -->
      <el-tab-pane label="运营总览" name="overview">
        <div class="flex justify-between items-center mb-6">
          <el-radio-group v-model="overviewDays" @change="loadOverview">
            <el-radio-button :value="7">近 7 日</el-radio-button>
            <el-radio-button :value="30">近 30 日</el-radio-button>
          </el-radio-group>
          <el-button v-if="isEmpty" type="primary" plain @click="handleSeed">生成演示数据</el-button>
        </div>

        <div class="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4 mb-6">
          <div v-for="card in statCards" :key="card.label" class="bg-gray-50 rounded-xl p-4 border border-gray-100">
            <div class="text-xs text-gray-400 mb-1">{{ card.label }}</div>
            <div class="text-2xl font-bold" :class="card.color">{{ card.value }}</div>
          </div>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div class="lg:col-span-2 bg-gray-50 rounded-xl p-4 border border-gray-100">
            <h3 class="text-sm font-bold text-gray-700 mb-2">评价量与平均分趋势</h3>
            <div ref="trendChartRef" style="width: 100%; height: 320px;"></div>
          </div>
          <div class="bg-gray-50 rounded-xl p-4 border border-gray-100">
            <h3 class="text-sm font-bold text-gray-700 mb-2">各标签评价占比（已通过）</h3>
            <div ref="tagChartRef" style="width: 100%; height: 320px;"></div>
          </div>
        </div>
      </el-tab-pane>

      <!-- ================= 景点口碑排行 ================= -->
      <el-tab-pane label="口碑排行" name="ranking">
        <div class="flex flex-wrap items-center gap-3 mb-4">
          <el-date-picker
            v-model="rankTimeRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="x"
            class="w-64"
            @change="loadRanking"
          />
          <el-radio-group v-model="rankDimension" @change="loadRanking">
            <el-radio-button value="avg">平均分</el-radio-button>
            <el-radio-button value="count">评价量</el-radio-button>
            <el-radio-button value="positive">好评率</el-radio-button>
          </el-radio-group>
          <el-radio-group v-model="rankOrder" @change="loadRanking">
            <el-radio-button value="top">Top 10</el-radio-button>
            <el-radio-button value="bottom">Bottom 10</el-radio-button>
          </el-radio-group>
        </div>

        <el-table :data="ranking" style="width: 100%">
          <el-table-column label="排名" width="70" align="center">
            <template #default="{ $index }">
              <el-tag :type="$index < 3 ? (rankOrder === 'top' ? 'success' : 'danger') : 'info'" effect="plain" size="small">
                {{ $index + 1 }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="spotName" label="景点" width="140" />
          <el-table-column prop="count" label="评价量" width="100" align="center" />
          <el-table-column prop="avg" label="平均分" width="100" align="center">
            <template #default="{ row }">
              <span class="font-bold text-orange-500">{{ row.avg.toFixed(1) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="好评率（≥4 分）" min-width="180">
            <template #default="{ row }">
              <el-progress :percentage="row.positiveRate" :stroke-width="10" />
            </template>
          </el-table-column>
          <el-table-column prop="lowCount" label="差评数" width="90" align="center" />
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="drillDown(row)">评价明细</el-button>
              <el-button v-if="rankOrder === 'bottom'" link type="warning" size="small" @click="openTaskDialog(row)">创建改善任务</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ================= 差评治理 ================= -->
      <el-tab-pane label="差评治理" name="negative">
        <div class="flex items-center gap-3 mb-4">
          <el-select v-model="handleStatusFilter" placeholder="全部治理状态" clearable class="w-36" @change="loadNegative">
            <el-option v-for="(meta, key) in HANDLE_STATUS_META" :key="key" :label="meta.label" :value="key" />
          </el-select>
          <span class="text-xs text-gray-400">筛选评分 ≤ 2 的差评，支持分配处理人、记录备注与闭环状态</span>
        </div>

        <el-table :data="negativeReviews" style="width: 100%">
          <el-table-column prop="spotName" label="景点" width="110" />
          <el-table-column prop="username" label="用户" width="110" />
          <el-table-column label="评分" width="130">
            <template #default="{ row }">
              <el-rate :model-value="row.rating" disabled size="small" />
            </template>
          </el-table-column>
          <el-table-column prop="content" label="评价内容" min-width="200" show-overflow-tooltip />
          <el-table-column label="审核状态" width="90">
            <template #default="{ row }">
              <el-tag :type="reviewStatusMeta(row.status).type" size="small">{{ reviewStatusMeta(row.status).label }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="治理状态" width="90">
            <template #default="{ row }">
              <el-tag :type="handleMeta(row.handleStatus).type" size="small">{{ handleMeta(row.handleStatus).label }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="handler" label="处理人" width="100">
            <template #default="{ row }">{{ row.handler || '-' }}</template>
          </el-table-column>
          <el-table-column prop="handleNote" label="处理备注" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ row.handleNote || '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openHandle(row)">处理</el-button>
              <el-button v-if="row.status === 'approved'" link type="primary" size="small" @click="openReply(row)">回复</el-button>
              <el-button v-if="row.status !== 'hidden'" link type="warning" size="small" @click="hideReview(row)">隐藏</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ================= 自动周报 ================= -->
      <el-tab-pane label="自动周报" name="weekly">
        <div class="flex justify-between items-center mb-4">
          <span class="text-xs text-gray-400">按自然周（周一至周日）自动汇总最近 8 周运营数据</span>
          <el-button size="small" @click="loadWeekly">刷新</el-button>
        </div>
        <el-table :data="weeklyReports" style="width: 100%">
          <el-table-column prop="label" label="统计周期" width="200" />
          <el-table-column prop="reviewCount" label="评价量" width="90" align="center" />
          <el-table-column label="平均分" width="120" align="center">
            <template #default="{ row }">
              <span class="font-bold">{{ row.avgRating.toFixed(1) }}</span>
              <span v-if="row.avgChange !== null" :class="row.avgChange >= 0 ? 'text-green-500' : 'text-red-500'" class="text-xs ml-1">
                {{ row.avgChange >= 0 ? '↑' : '↓' }}{{ Math.abs(row.avgChange) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="newReports" label="新增举报" width="90" align="center" />
          <el-table-column prop="sensitiveHits" label="敏感词进审" width="100" align="center" />
          <el-table-column label="差评闭环率" width="140">
            <template #default="{ row }">
              <el-progress v-if="row.closedRate !== null" :percentage="row.closedRate" :stroke-width="10" />
              <span v-else class="text-xs text-gray-300">无差评</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="viewReport(row)">详情</el-button>
              <el-button link type="success" size="small" @click="exportReport(row)">导出</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 排行下钻抽屉 -->
    <el-drawer v-model="drawerVisible" :title="`${drillSpot?.spotName || ''} · 评价明细`" size="520px">
      <div v-if="drillReviews.length > 0" class="space-y-4">
        <div v-for="review in drillReviews" :key="review.id" class="border-b border-gray-100 pb-3">
          <div class="flex items-center justify-between mb-1">
            <div class="flex items-center gap-2">
              <span class="font-semibold text-sm">{{ review.username }}</span>
              <el-rate :model-value="review.rating" disabled size="small" />
            </div>
            <el-tag :type="reviewStatusMeta(review.status).type" size="small">{{ reviewStatusMeta(review.status).label }}</el-tag>
          </div>
          <p class="text-sm text-gray-600">{{ review.content }}</p>
          <div class="text-xs text-gray-400 mt-1">{{ formatTime(review.createdAt) }}</div>
        </div>
      </div>
      <el-empty v-else description="该景点暂无评价" :image-size="80" />
    </el-drawer>

    <!-- 差评处理对话框 -->
    <el-dialog v-model="handleDialogVisible" title="差评处理" width="500px" destroy-on-close>
      <div v-if="handleTarget" class="mb-4 bg-gray-50 rounded-lg p-3 text-sm text-gray-600 border border-gray-100">
        <span class="font-semibold text-gray-800">{{ handleTarget.username }}</span>：{{ handleTarget.content }}
      </div>
      <el-form label-position="top">
        <el-form-item label="处理人">
          <el-input v-model="handleForm.assignee" placeholder="分配处理人，如：运营-小李" />
        </el-form-item>
        <el-form-item label="处理备注">
          <el-input v-model="handleForm.note" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="记录处理过程与结果" />
        </el-form-item>
        <el-form-item label="治理状态">
          <el-radio-group v-model="handleForm.handleStatus">
            <el-radio v-for="(meta, key) in HANDLE_STATUS_META" :key="key" :value="key">{{ meta.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="handleForm.handleStatus === 'done' && handleTarget?.status === 'approved'">
          <el-checkbox v-model="handleForm.alsoHide">同时隐藏该评价（闭环后不再公开展示）</el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="handleDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveHandling">保存</el-button>
      </template>
    </el-dialog>

    <!-- 官方回复对话框（复用第 2 轮能力） -->
    <el-dialog v-model="replyDialogVisible" title="官方回复" width="600px" destroy-on-close>
      <div v-if="replyTarget" class="mb-4 bg-gray-50 rounded-lg p-3 text-sm text-gray-600 border border-gray-100">
        <span class="font-semibold text-gray-800">{{ replyTarget.username }}</span>：{{ replyTarget.content }}
      </div>
      <el-form label-position="top">
        <el-form-item label="选择回复模板（可选，选择后可二次编辑）">
          <el-select v-model="selectedTemplateId" placeholder="不使用模板" clearable class="w-full" @change="applyTemplate">
            <el-option v-for="tpl in templates" :key="tpl.id" :label="tpl.title" :value="tpl.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="回复内容">
          <el-input v-model="replyContent" type="textarea" :rows="4" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSendReply">发送回复</el-button>
      </template>
    </el-dialog>

    <!-- 改善任务对话框 -->
    <el-dialog v-model="taskDialogVisible" title="创建口碑改善任务" width="480px" destroy-on-close>
      <div v-if="taskTarget" class="mb-4 bg-gray-50 rounded-lg p-3 text-sm text-gray-600 border border-gray-100">
        「{{ taskTarget.spotName }}」当前均分 {{ taskTarget.avg.toFixed(1) }}，好评率 {{ taskTarget.positiveRate }}%
      </div>
      <el-form label-width="100px">
        <el-form-item label="目标均分">
          <el-input-number v-model="taskForm.targetAvg" :min="1" :max="5" :step="0.1" />
        </el-form-item>
        <el-form-item label="目标好评率">
          <el-input-number v-model="taskForm.targetPositiveRate" :min="1" :max="100" />
          <span class="text-xs text-gray-400 ml-2">%</span>
        </el-form-item>
        <el-form-item label="截止日">
          <el-date-picker v-model="taskForm.deadline" type="date" value-format="x" class="w-full" :disabled-date="(d: Date) => d.getTime() < Date.now() - 86400000" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="taskForm.owner" placeholder="如：运营-小李" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="taskForm.note" type="textarea" :rows="2" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="taskDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveTask">创建</el-button>
      </template>
    </el-dialog>

    <!-- 周报详情对话框 -->
    <el-dialog v-model="reportDialogVisible" title="周报详情" width="480px" destroy-on-close>
      <div v-if="currentReport" class="space-y-3">
        <h3 class="font-bold text-gray-800 border-b border-gray-100 pb-2">{{ currentReport.label }}</h3>
        <div class="grid grid-cols-2 gap-3 text-sm">
          <div class="bg-gray-50 rounded-lg p-3">评价量<div class="text-lg font-bold">{{ currentReport.reviewCount }}</div></div>
          <div class="bg-gray-50 rounded-lg p-3">平均评分<div class="text-lg font-bold">{{ currentReport.avgRating.toFixed(1) }}</div></div>
          <div class="bg-gray-50 rounded-lg p-3">均分环比<div class="text-lg font-bold">{{ currentReport.avgChange === null ? '—' : (currentReport.avgChange >= 0 ? '+' : '') + currentReport.avgChange }}</div></div>
          <div class="bg-gray-50 rounded-lg p-3">新增举报<div class="text-lg font-bold">{{ currentReport.newReports }}</div></div>
          <div class="bg-gray-50 rounded-lg p-3">敏感词进审<div class="text-lg font-bold">{{ currentReport.sensitiveHits }}</div></div>
          <div class="bg-gray-50 rounded-lg p-3">差评闭环率<div class="text-lg font-bold">{{ currentReport.closedRate === null ? '—' : currentReport.closedRate + '%' }}</div></div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import {
  useReviewAnalytics,
  type OverviewStats,
  type RankingItem,
  type RankingDimension,
  type WeeklyReport
} from '@/composables/useReviewAnalytics'
import { useReviewAdmin, type AdminReviewItem, type ReplyTemplate } from '@/composables/useReviewAdmin'
import { useDistribution } from '@/composables/useDistribution'
import {
  REVIEW_STATUS_META,
  HANDLE_STATUS_META,
  type Review,
  type ReviewStatus,
  type HandleStatus
} from '@/composables/useReviews'

const {
  getOverview,
  getRanking,
  getNegativeReviews,
  updateHandling,
  getWeeklyReports,
  exportWeeklyMarkdown,
  seedDemoData
} = useReviewAnalytics()
const { queryReviews, setReviewStatus, replyToReview, getTemplates } = useReviewAdmin()
const { createTask } = useDistribution()

const activeTab = ref('overview')
const formatTime = (ts: number) => new Date(ts).toLocaleString()
const reviewStatusMeta = (s: ReviewStatus) => REVIEW_STATUS_META[s]
const handleMeta = (s?: HandleStatus) => HANDLE_STATUS_META[s || 'todo']
const isEmpty = computed(() => overview.value.totalCount === 0)

// ---------------- 总览 ----------------

const overviewDays = ref<7 | 30>(7)
const overview = ref<OverviewStats>(getOverview(7))
const trendChartRef = ref<HTMLElement | null>(null)
const tagChartRef = ref<HTMLElement | null>(null)
let trendChart: echarts.ECharts | null = null
let tagChart: echarts.ECharts | null = null

const statCards = computed(() => [
  { label: `近 ${overviewDays.value} 日评价量`, value: overview.value.totalCount, color: 'text-gray-800' },
  { label: '平均评分', value: overview.value.avgRating.toFixed(1), color: 'text-orange-500' },
  { label: '好评率', value: overview.value.positiveRate + '%', color: 'text-green-600' },
  { label: '待审核积压', value: overview.value.pendingBacklog, color: 'text-yellow-600' },
  { label: '举报待处理', value: overview.value.reportPending, color: 'text-red-500' },
  { label: '敏感词进审', value: overview.value.sensitiveHits, color: 'text-purple-600' }
])

const renderCharts = () => {
  if (!trendChartRef.value || !tagChartRef.value) return
  trendChart = trendChart || echarts.init(trendChartRef.value)
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['评价量', '平均分'] },
    grid: { left: '3%', right: '6%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: overview.value.trend.map(d => d.date.slice(5))
    },
    yAxis: [
      { type: 'value', name: '评价量', minInterval: 1 },
      { type: 'value', name: '平均分', min: 0, max: 5 }
    ],
    series: [
      {
        name: '评价量',
        type: 'bar',
        data: overview.value.trend.map(d => d.count),
        itemStyle: { color: '#10B981', borderRadius: [4, 4, 0, 0] }
      },
      {
        name: '平均分',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        data: overview.value.trend.map(d => d.avg),
        lineStyle: { color: '#F59E0B', width: 3 },
        itemStyle: { color: '#F59E0B' }
      }
    ]
  })
  tagChart = tagChart || echarts.init(tagChartRef.value)
  tagChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [
      {
        type: 'pie',
        radius: ['40%', '65%'],
        center: ['50%', '45%'],
        label: { formatter: '{b}: {c}' },
        data: overview.value.tagDistribution.map(t => ({ name: t.tag, value: t.count }))
      }
    ]
  })
}

const loadOverview = async () => {
  overview.value = getOverview(overviewDays.value)
  await nextTick()
  renderCharts()
}

// ---------------- 口碑排行 ----------------

const rankTimeRange = ref<[string, string] | null>(null)
const rankDimension = ref<RankingDimension>('avg')
const rankOrder = ref<'top' | 'bottom'>('top')
const ranking = ref<RankingItem[]>([])

const loadRanking = () => {
  ranking.value = getRanking({
    startTime: rankTimeRange.value?.[0] ? Number(rankTimeRange.value[0]) : null,
    endTime: rankTimeRange.value?.[1] ? Number(rankTimeRange.value[1]) + 86399999 : null,
    dimension: rankDimension.value,
    order: rankOrder.value,
    limit: 10
  })
}

const drawerVisible = ref(false)
const drillSpot = ref<RankingItem | null>(null)
const drillReviews = ref<AdminReviewItem[]>([])

const drillDown = (row: RankingItem) => {
  drillSpot.value = row
  drillReviews.value = queryReviews({ attractionId: row.attractionId }, 1, 100).list
  drawerVisible.value = true
}

// 从 Bottom 榜创建口碑改善任务
const taskDialogVisible = ref(false)
const taskTarget = ref<RankingItem | null>(null)
const taskForm = ref({ targetAvg: 4.5, targetPositiveRate: 90, deadline: '' as string | number, owner: '', note: '' })

const openTaskDialog = (row: RankingItem) => {
  taskTarget.value = row
  taskForm.value = {
    targetAvg: 4.5,
    targetPositiveRate: 90,
    deadline: Date.now() + 14 * 86400000,
    owner: '',
    note: ''
  }
  taskDialogVisible.value = true
}

const saveTask = () => {
  if (!taskTarget.value) return
  const error = createTask({
    attractionId: taskTarget.value.attractionId,
    spotName: taskTarget.value.spotName,
    targetAvg: taskForm.value.targetAvg,
    targetPositiveRate: taskForm.value.targetPositiveRate,
    deadline: Number(taskForm.value.deadline) + 86399999,
    owner: taskForm.value.owner,
    note: taskForm.value.note
  })
  if (error) {
    ElMessage.warning({ message: error, duration: 1500 })
    return
  }
  taskDialogVisible.value = false
  ElMessage.success({ message: '任务已创建，可在「口碑分发-口碑改善任务」中跟踪', duration: 2500 })
}

// ---------------- 差评治理 ----------------

const handleStatusFilter = ref<HandleStatus | ''>('')
const negativeReviews = ref<Review[]>([])

const loadNegative = () => {
  negativeReviews.value = getNegativeReviews(handleStatusFilter.value)
}

const handleDialogVisible = ref(false)
const handleTarget = ref<Review | null>(null)
const handleForm = ref<{ assignee: string; note: string; handleStatus: HandleStatus; alsoHide: boolean }>({
  assignee: '',
  note: '',
  handleStatus: 'todo',
  alsoHide: false
})

const openHandle = (row: Review) => {
  handleTarget.value = row
  handleForm.value = {
    assignee: row.handler || '',
    note: row.handleNote || '',
    handleStatus: row.handleStatus || 'todo',
    alsoHide: false
  }
  handleDialogVisible.value = true
}

const saveHandling = () => {
  if (!handleTarget.value) return
  const error = updateHandling(handleTarget.value.id, handleForm.value)
  if (error) {
    ElMessage.warning({ message: error, duration: 1500 })
    return
  }
  handleDialogVisible.value = false
  loadNegative()
  ElMessage.success({ message: '处理记录已保存', duration: 1500 })
}

const hideReview = (row: Review) => {
  ElMessageBox.confirm('确定隐藏该差评吗？隐藏后用户端不再展示。', '警告', { type: 'warning' })
    .then(() => {
      setReviewStatus([row.id], 'hidden')
      loadNegative()
      ElMessage.success({ message: '已隐藏', duration: 1500 })
    }).catch(() => {})
}

// ---------------- 官方回复（复用第 2 轮能力） ----------------

const templates = ref<ReplyTemplate[]>([])
const replyDialogVisible = ref(false)
const replyTarget = ref<Review | null>(null)
const replyContent = ref('')
const selectedTemplateId = ref<number | ''>('')

const openReply = (row: Review) => {
  replyTarget.value = row
  replyContent.value = row.officialReply || ''
  selectedTemplateId.value = ''
  replyDialogVisible.value = true
}

const applyTemplate = (id: number | '') => {
  const tpl = templates.value.find(t => t.id === id)
  if (tpl) replyContent.value = tpl.content
}

const handleSendReply = () => {
  if (!replyTarget.value) return
  const error = replyToReview(replyTarget.value.id, replyContent.value)
  if (error) {
    ElMessage.warning({ message: error, duration: 1500 })
    return
  }
  replyDialogVisible.value = false
  loadNegative()
  ElMessage.success({ message: '回复成功', duration: 1500 })
}

// ---------------- 自动周报 ----------------

const weeklyReports = ref<WeeklyReport[]>([])
const reportDialogVisible = ref(false)
const currentReport = ref<WeeklyReport | null>(null)

const loadWeekly = () => {
  weeklyReports.value = getWeeklyReports(8)
}

const viewReport = (row: WeeklyReport) => {
  currentReport.value = row
  reportDialogVisible.value = true
}

const exportReport = (row: WeeklyReport) => {
  const markdown = exportWeeklyMarkdown(row)
  const blob = new Blob([markdown], { type: 'text/markdown;charset=utf-8' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = `weekly-report-${new Date(row.weekStart).toISOString().slice(0, 10)}.md`
  link.click()
  URL.revokeObjectURL(link.href)
  ElMessage.success({ message: '周报已导出', duration: 1500 })
}

// ---------------- 种子与生命周期 ----------------

const handleSeed = () => {
  if (seedDemoData()) {
    ElMessage.success({ message: '演示数据已生成', duration: 1500 })
  }
}

const loadAll = () => {
  loadOverview()
  loadRanking()
  loadNegative()
  loadWeekly()
  templates.value = getTemplates()
}

const onReviewsUpdated = () => loadAll()

watch(activeTab, async tab => {
  if (tab === 'overview') {
    await nextTick()
    renderCharts()
  }
})

onMounted(() => {
  seedDemoData() // 仅在无评价数据时生成，保证看板与排行不为空图
  loadAll()
  window.addEventListener('reviews-updated', onReviewsUpdated)
})

onUnmounted(() => {
  window.removeEventListener('reviews-updated', onReviewsUpdated)
  trendChart?.dispose()
  tagChart?.dispose()
  trendChart = null
  tagChart = null
})
</script>
