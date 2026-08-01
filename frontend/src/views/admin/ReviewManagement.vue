<template>
  <div class="space-y-6">
    <!-- Tabs -->
    <div class="bg-white rounded-xl shadow-sm p-2 flex gap-2">
      <button
        v-for="t in consoleTabs"
        :key="t.value"
        @click="activeTab = t.value"
        :class="['px-5 py-2.5 rounded-lg font-medium transition-all flex items-center gap-2',
          activeTab === t.value ? 'bg-blue-600 text-white shadow' : 'text-gray-600 hover:bg-gray-100']"
      >
        {{ t.label }}
        <el-badge v-if="t.value === 'reports' && pendingReports.length" :value="pendingReports.length" class="ml-1" />
      </button>
    </div>

    <!-- ================= Workbench ================= -->
    <div v-show="activeTab === 'workbench'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <!-- Filters -->
      <div class="flex flex-wrap items-center gap-3 mb-5">
        <el-select v-model="filter.attractionId" placeholder="景点" clearable class="w-40" @change="page = 1">
          <el-option v-for="a in attractionOptions" :key="a.id" :label="a.name" :value="a.id" />
        </el-select>
        <el-select v-model="filter.rating" placeholder="评分" clearable class="w-28" @change="page = 1">
          <el-option v-for="n in [5,4,3,2,1]" :key="n" :label="`${n} 星`" :value="n" />
        </el-select>
        <el-select v-model="filter.status" placeholder="状态" clearable class="w-32" @change="page = 1">
          <el-option label="待审核" value="pending" />
          <el-option label="已通过" value="approved" />
          <el-option label="已隐藏" value="hidden" />
        </el-select>
        <el-select v-model="filter.tag" placeholder="标签" clearable class="w-28" @change="page = 1">
          <el-option v-for="tag in REVIEW_TAGS" :key="tag" :label="tag" :value="tag" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          class="!w-64"
          @change="onDateChange"
        />
        <el-button @click="resetFilter">重置</el-button>
        <div class="flex-grow"></div>
        <el-button type="success" plain @click="exportCsv">导出 CSV</el-button>
      </div>

      <!-- Batch actions -->
      <div class="flex items-center gap-3 mb-3">
        <span class="text-sm text-gray-500">已选 {{ selection.length }} 条</span>
        <el-button size="small" type="success" :disabled="!selection.length" @click="batchApprove">批量通过</el-button>
        <el-button size="small" type="warning" :disabled="!selection.length" @click="batchHide">批量隐藏</el-button>
      </div>

      <el-table :data="pagedReviews" style="width: 100%" @selection-change="onSelectionChange" row-key="id">
        <el-table-column type="selection" width="45" reserve-selection />
        <el-table-column prop="attractionName" label="景点" width="120" show-overflow-tooltip />
        <el-table-column prop="username" label="用户" width="100" />
        <el-table-column label="评分" width="90">
          <template #default="{ row }"><el-rate :model-value="row.rating" disabled size="small" /></template>
        </el-table-column>
        <el-table-column label="评价原文" min-width="220">
          <template #default="{ row }">
            <div class="text-gray-700">{{ row.content || '（无内容）' }}</div>
            <div v-if="row.tags?.length" class="mt-1 flex gap-1 flex-wrap">
              <el-tag v-for="tag in row.tags" :key="tag" size="small" type="info" effect="plain">{{ tag }}</el-tag>
            </div>
            <div v-if="row.officialReply" class="mt-1 text-xs text-blue-600 bg-blue-50 rounded p-1.5">
              官方回复：{{ row.officialReply }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="关联订单" width="130">
          <template #default="{ row }"><span class="text-xs text-gray-400">{{ row.orderId || '—' }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="160">
          <template #default="{ row }"><span class="text-xs text-gray-500">{{ formatTime(row.createdAt) }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status !== 'approved'" link type="success" size="small" @click="approveOne(row)">通过</el-button>
            <el-button v-if="row.status !== 'hidden'" link type="warning" size="small" @click="hideOne(row)">隐藏</el-button>
            <el-button v-if="row.status === 'approved'" link type="primary" size="small" @click="openReply(row)">官方回复</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="flex justify-end mt-5">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="totalCount"
          :page-size="pageSize"
          :current-page="page"
          @current-change="(p: number) => (page = p)"
        />
      </div>
    </div>

    <!-- ================= Reply Templates ================= -->
    <div v-show="activeTab === 'templates'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <div class="flex justify-between items-center mb-5">
        <h3 class="text-lg font-bold text-gray-800">回复模板</h3>
        <el-button type="primary" @click="openTemplate()">新增模板</el-button>
      </div>
      <el-table :data="templates" style="width: 100%">
        <el-table-column prop="title" label="标题" width="200" />
        <el-table-column prop="content" label="内容" show-overflow-tooltip />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openTemplate(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="deleteTemplate(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- ================= Sensitive Words ================= -->
    <div v-show="activeTab === 'words'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <div class="mb-5">
        <h3 class="text-lg font-bold text-gray-800 mb-1">敏感词库</h3>
        <p class="text-sm text-gray-400">规则：用户提交评价时命中敏感词则自动进入「待审核」，需管理员通过后才会展示。</p>
      </div>
      <div class="flex gap-3 mb-5 max-w-md">
        <el-input v-model="newWord" placeholder="输入敏感词" @keyup.enter="submitWord" />
        <el-button type="primary" @click="submitWord">添加</el-button>
      </div>
      <div class="flex flex-wrap gap-2">
        <el-tag
          v-for="w in words"
          :key="w.id"
          closable
          type="danger"
          effect="light"
          size="large"
          @close="removeWord(w.id)"
        >
          {{ w.word }}
        </el-tag>
        <span v-if="!words.length" class="text-gray-400">暂无敏感词</span>
      </div>
    </div>

    <!-- ================= Reports ================= -->
    <div v-show="activeTab === 'reports'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <h3 class="text-lg font-bold text-gray-800 mb-5">举报处理</h3>
      <el-table :data="reports" style="width: 100%" empty-text="暂无举报">
        <el-table-column label="被举报评价" min-width="220">
          <template #default="{ row }">
            <div v-if="reviewById(row.reviewId)">
              <div class="font-medium text-gray-700">{{ reviewById(row.reviewId)?.attractionName }} · {{ reviewById(row.reviewId)?.username }}</div>
              <div class="text-sm text-gray-500">{{ reviewById(row.reviewId)?.content }}</div>
            </div>
            <span v-else class="text-gray-400">评价已删除</span>
          </template>
        </el-table-column>
        <el-table-column prop="reporterId" label="举报人" width="120" />
        <el-table-column prop="reason" label="举报理由" min-width="150" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="reportStatusType(row.status)" size="small">{{ reportStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'pending'">
              <el-button link type="info" size="small" @click="handleReportAction(row, 'reject')">驳回</el-button>
              <el-button link type="danger" size="small" @click="handleReportAction(row, 'hide')">隐藏评价</el-button>
            </template>
            <span v-else class="text-xs text-gray-400">已处理</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Reply dialog -->
    <el-dialog v-model="replyDialog" title="官方回复" width="90%" :max-width="560">
      <div v-if="replyTarget" class="bg-gray-50 rounded-lg p-3 mb-4 text-sm text-gray-600">
        {{ replyTarget.username }}：{{ replyTarget.content }}
      </div>
      <el-form label-width="72px">
        <el-form-item label="选择模板">
          <el-select v-model="selectedTemplate" placeholder="可选择模板后二次编辑" clearable class="w-full" @change="applyTemplate">
            <el-option v-for="t in templates" :key="t.id" :label="t.title" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="回复内容">
          <el-input v-model="replyContent" type="textarea" :rows="4" maxlength="300" show-word-limit placeholder="请输入官方回复内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialog = false">取消</el-button>
        <el-button type="primary" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>

    <!-- Template dialog -->
    <el-dialog v-model="templateDialog" :title="templateForm.id ? '编辑模板' : '新增模板'" width="90%" :max-width="520">
      <el-form label-width="72px">
        <el-form-item label="标题">
          <el-input v-model="templateForm.title" placeholder="模板标题" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="templateForm.content" type="textarea" :rows="4" placeholder="模板内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="templateDialog = false">取消</el-button>
        <el-button type="primary" @click="submitTemplate">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getStorage } from '@/utils/storage'
import { REVIEW_TAGS, type Review, type ReviewStatus } from '@/composables/useReviews'
import { useReviewAdmin, type ReviewReport } from '@/composables/useReviewAdmin'
import { useDistribution } from '@/composables/useDistribution'

const {
  templates,
  words,
  reports,
  pendingReports,
  refresh,
  filteredCount,
  paged,
  approve,
  hide,
  batchSetStatus,
  reply,
  addTemplate,
  updateTemplate,
  removeTemplate,
  addWord,
  removeWord: removeWordById,
  handleReport,
  reviewById,
  exportCsv
} = useReviewAdmin()

refresh()

// Round 4: award points + notify on approval; notify on official reply
const { rewardApproval, pushNotification } = useDistribution()

const consoleTabs = [
  { label: '审核工作台', value: 'workbench' },
  { label: '回复模板', value: 'templates' },
  { label: '敏感词库', value: 'words' },
  { label: '举报处理', value: 'reports' }
]
const activeTab = ref('workbench')

// ---------- Attraction options (for filter) ----------
const attractionOptions = computed(() => {
  const stored = getStorage<any[]>('attractions_data', [])
  if (Array.isArray(stored) && stored.length) {
    return stored.map(a => ({ id: a.id, name: a.name }))
  }
  // Fall back to attractions referenced by existing reviews
  const seen = new Map<number, string>()
  getStorage<Review[]>('attraction_reviews', []).forEach(r => seen.set(r.attractionId, r.attractionName))
  return Array.from(seen.entries()).map(([id, name]) => ({ id, name }))
})

// ---------- Filters + pagination ----------
const filter = reactive<{ attractionId: number | ''; rating: number | ''; status: ReviewStatus | ''; tag: string; start: string; end: string }>({
  attractionId: '', rating: '', status: '', tag: '', start: '', end: ''
})
const dateRange = ref<[string, string] | null>(null)
const page = ref(1)
const pageSize = 10

const onDateChange = (val: [string, string] | null) => {
  filter.start = val ? val[0] : ''
  filter.end = val ? val[1] : ''
  page.value = 1
}

const resetFilter = () => {
  filter.attractionId = ''
  filter.rating = ''
  filter.status = ''
  filter.tag = ''
  filter.start = ''
  filter.end = ''
  dateRange.value = null
  page.value = 1
}

const totalCount = computed(() => filteredCount(filter).value)
const pagedReviews = computed(() => paged(filter, page.value, pageSize).value)

// ---------- Selection & batch ----------
const selection = ref<Review[]>([])
const onSelectionChange = (rows: Review[]) => { selection.value = rows }

const batchApprove = () => {
  const rows = [...selection.value]
  batchSetStatus(rows.map(r => r.id), 'approved')
  rows.forEach(r => rewardApproval({ ...r, status: 'approved' }))
  ElMessage.success({ message: `已通过 ${rows.length} 条评价`, duration: 1500 })
  selection.value = []
}
const batchHide = () => {
  batchSetStatus(selection.value.map(r => r.id), 'hidden')
  ElMessage.success({ message: `已隐藏 ${selection.value.length} 条评价`, duration: 1500 })
  selection.value = []
}

const approveOne = (row: Review) => {
  approve(row.id)
  rewardApproval({ ...row, status: 'approved' })
  ElMessage.success({ message: '已通过，作者 +10 积分', duration: 1500 })
}
const hideOne = (row: Review) => {
  hide(row.id)
  ElMessage.success({ message: '已隐藏', duration: 1200 })
}

// ---------- Reply ----------
const replyDialog = ref(false)
const replyTarget = ref<Review | null>(null)
const replyContent = ref('')
const selectedTemplate = ref<number | ''>('')

const openReply = (row: Review) => {
  replyTarget.value = row
  replyContent.value = row.officialReply || ''
  selectedTemplate.value = ''
  replyDialog.value = true
}
const applyTemplate = (id: number | '') => {
  const t = templates.value.find(x => x.id === id)
  if (t) replyContent.value = t.content
}
const submitReply = () => {
  if (!replyContent.value.trim()) {
    ElMessage.warning({ message: '回复内容不能为空', duration: 1500 })
    return
  }
  if (replyTarget.value) {
    reply(replyTarget.value.id, replyContent.value.trim())
    pushNotification(
      replyTarget.value.username, 'user', 'reply', '您的评价收到官方回复',
      `您对「${replyTarget.value.attractionName}」的评价收到了官方回复。`,
      replyTarget.value.id, { dedupe: false }
    )
    ElMessage.success({ message: '官方回复已发送', duration: 1500 })
    replyDialog.value = false
  }
}

// ---------- Template CRUD ----------
const templateDialog = ref(false)
const templateForm = reactive<{ id: number | null; title: string; content: string }>({ id: null, title: '', content: '' })
const openTemplate = (row?: any) => {
  if (row) {
    templateForm.id = row.id
    templateForm.title = row.title
    templateForm.content = row.content
  } else {
    templateForm.id = null
    templateForm.title = ''
    templateForm.content = ''
  }
  templateDialog.value = true
}
const submitTemplate = () => {
  if (!templateForm.title.trim() || !templateForm.content.trim()) {
    ElMessage.warning({ message: '标题和内容不能为空', duration: 1500 })
    return
  }
  if (templateForm.id) {
    updateTemplate(templateForm.id, templateForm.title.trim(), templateForm.content.trim())
    ElMessage.success({ message: '模板已更新', duration: 1500 })
  } else {
    addTemplate(templateForm.title.trim(), templateForm.content.trim())
    ElMessage.success({ message: '模板已新增', duration: 1500 })
  }
  templateDialog.value = false
}
const deleteTemplate = (row: any) => {
  ElMessageBox.confirm(`确定删除模板「${row.title}」吗？`, '提示', { type: 'warning' })
    .then(() => {
      removeTemplate(row.id)
      ElMessage.success({ message: '模板已删除', duration: 1500 })
    })
    .catch(() => {})
}

// ---------- Sensitive words ----------
const newWord = ref('')
const submitWord = () => {
  const w = newWord.value.trim()
  if (!w) return
  if (addWord(w)) {
    ElMessage.success({ message: '敏感词已添加', duration: 1200 })
    newWord.value = ''
  } else {
    ElMessage.warning({ message: '该敏感词已存在', duration: 1200 })
  }
}
const removeWord = (id: number) => {
  removeWordById(id)
  ElMessage.success({ message: '已移除', duration: 1200 })
}

// ---------- Reports ----------
const handleReportAction = (row: ReviewReport, action: 'reject' | 'hide') => {
  const msg = action === 'reject' ? '确定驳回该举报吗？' : '确定隐藏该评价吗？隐藏后普通用户将不可见。'
  ElMessageBox.confirm(msg, '提示', { type: 'warning' })
    .then(() => {
      handleReport(row.id, action)
      ElMessage.success({ message: action === 'reject' ? '举报已驳回' : '评价已隐藏', duration: 1500 })
    })
    .catch(() => {})
}

// ---------- Display helpers ----------
const statusType = (s: string) => (({ approved: 'success', pending: 'warning', hidden: 'info' } as Record<string, string>)[s] || 'info')
const statusText = (s: string) => (({ approved: '已通过', pending: '待审核', hidden: '已隐藏' } as Record<string, string>)[s] || s)
const reportStatusType = (s: string) => (({ pending: 'warning', rejected: 'info', hidden: 'danger' } as Record<string, string>)[s] || 'info')
const reportStatusText = (s: string) => (({ pending: '待处理', rejected: '已驳回', hidden: '已隐藏评价' } as Record<string, string>)[s] || s)
const formatTime = (t: number) => new Date(t).toLocaleString()
</script>
