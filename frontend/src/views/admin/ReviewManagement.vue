<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <el-tabs v-model="activeTab">
      <!-- ================= 评价审核 ================= -->
      <el-tab-pane label="评价审核" name="audit">
        <div class="flex flex-wrap items-center gap-3 mb-4">
          <el-select v-model="filters.attractionId" placeholder="全部景点" clearable class="w-36">
            <el-option v-for="spot in attractions" :key="spot.id" :label="spot.name" :value="spot.id" />
          </el-select>
          <el-select v-model="filters.rating" placeholder="全部评分" clearable class="w-28">
            <el-option v-for="n in 5" :key="n" :label="`${n} 星`" :value="n" />
          </el-select>
          <el-select v-model="filters.status" placeholder="全部状态" clearable class="w-28">
            <el-option v-for="(meta, key) in REVIEW_STATUS_META" :key="key" :label="meta.label" :value="key" />
          </el-select>
          <el-select v-model="filters.tag" placeholder="全部标签" clearable class="w-28">
            <el-option v-for="tag in REVIEW_TAGS" :key="tag" :label="tag" :value="tag" />
          </el-select>
          <el-date-picker
            v-model="timeRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="x"
            class="w-64"
          />
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
          <el-button plain type="success" @click="handleExport">导出 CSV</el-button>
        </div>

        <div class="flex items-center gap-3 mb-4">
          <el-button type="success" plain size="small" :disabled="selection.length === 0" @click="batchSetStatus('approved')">
            批量通过（{{ selection.length }}）
          </el-button>
          <el-button type="warning" plain size="small" :disabled="selection.length === 0" @click="batchSetStatus('hidden')">
            批量隐藏（{{ selection.length }}）
          </el-button>
        </div>

        <el-table :data="tableData" style="width: 100%" @selection-change="selection = $event">
          <el-table-column type="selection" width="45" />
          <el-table-column prop="spotName" label="景点" width="110" show-overflow-tooltip />
          <el-table-column prop="username" label="用户" width="110" show-overflow-tooltip />
          <el-table-column label="评分" width="130">
            <template #default="{ row }">
              <el-rate :model-value="row.rating" disabled size="small" />
            </template>
          </el-table-column>
          <el-table-column prop="content" label="评价原文" min-width="220" show-overflow-tooltip />
          <el-table-column label="标签" width="140">
            <template #default="{ row }">
              <el-tag v-for="tag in row.tags" :key="tag" size="small" effect="plain" class="mr-1">{{ tag }}</el-tag>
              <span v-if="row.tags.length === 0" class="text-gray-300 text-xs">未标注</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="reviewStatusMeta(row.status).type" size="small">
                {{ reviewStatusMeta(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="关联订单" width="150" show-overflow-tooltip>
            <template #default="{ row }">
              <span v-if="row.orderId" class="text-xs text-gray-600">{{ row.orderId }}</span>
              <span v-else class="text-xs text-gray-300">无</span>
            </template>
          </el-table-column>
          <el-table-column label="评价时间" width="160">
            <template #default="{ row }">
              <span class="text-xs text-gray-500">{{ formatTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status !== 'approved'" link type="success" size="small" @click="setStatus(row, 'approved')">通过</el-button>
              <el-button v-if="row.status !== 'hidden'" link type="warning" size="small" @click="setStatus(row, 'hidden')">隐藏</el-button>
              <el-button v-if="row.status === 'approved'" link type="primary" size="small" @click="openReply(row)">回复</el-button>
              <el-button link type="primary" size="small" @click="openTags(row)">标签</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="flex justify-end mt-6">
          <el-pagination
            background
            layout="total, prev, pager, next"
            :total="total"
            :page-size="pageSize"
            :current-page="page"
            @current-change="onPageChange"
          />
        </div>
      </el-tab-pane>

      <!-- ================= 举报处理 ================= -->
      <el-tab-pane label="举报处理" name="reports">
        <div class="flex items-center gap-3 mb-4">
          <el-select v-model="reportStatus" placeholder="全部状态" clearable class="w-32" @change="loadReports">
            <el-option v-for="(meta, key) in REPORT_STATUS_META" :key="key" :label="meta.label" :value="key" />
          </el-select>
        </div>
        <el-table :data="reports" style="width: 100%">
          <el-table-column label="景点" width="110">
            <template #default="{ row }">{{ row.review?.spotName || '未知景点' }}</template>
          </el-table-column>
          <el-table-column label="被举报用户" width="110">
            <template #default="{ row }">{{ row.review?.username || '-' }}</template>
          </el-table-column>
          <el-table-column label="被举报评价" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.review?.content || '评价已删除' }}</template>
          </el-table-column>
          <el-table-column prop="reporter" label="举报人" width="100" />
          <el-table-column label="举报原因" width="140">
            <template #default="{ row }">
              <el-tag size="small" type="danger" effect="plain">{{ row.reason }}</el-tag>
              <div v-if="row.detail" class="text-xs text-gray-400 mt-1">{{ row.detail }}</div>
            </template>
          </el-table-column>
          <el-table-column label="举报时间" width="160">
            <template #default="{ row }">
              <span class="text-xs text-gray-500">{{ formatTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="reportStatusMeta(row.status).type" size="small">
                {{ reportStatusMeta(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 'pending'">
                <el-button link type="info" size="small" @click="handleRejectReport(row)">驳回</el-button>
                <el-button link type="danger" size="small" @click="handleHideByReport(row)">隐藏评价</el-button>
              </template>
              <span v-else class="text-xs text-gray-300">已处理</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ================= 回复模板 ================= -->
      <el-tab-pane label="回复模板" name="templates">
        <div class="flex justify-end mb-4">
          <el-button type="primary" @click="openTemplateDialog()">新增模板</el-button>
        </div>
        <el-table :data="templates" style="width: 100%">
          <el-table-column prop="title" label="模板名称" width="160" />
          <el-table-column prop="content" label="模板内容" show-overflow-tooltip />
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openTemplateDialog(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="handleDeleteTemplate(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ================= 敏感词库 ================= -->
      <el-tab-pane label="敏感词库" name="words">
        <el-alert type="info" :closable="false" class="mb-4"
          title="规则：用户提交评价时命中敏感词，评价将自动进入「待审核」，不公开展示；未命中则直接「已通过」展示。" />
        <div class="flex items-center gap-3 mb-4">
          <el-input v-model="newWord" placeholder="输入敏感词" class="w-64" @keyup.enter="handleAddWord" />
          <el-button type="primary" @click="handleAddWord">添加</el-button>
        </div>
        <el-table :data="words" style="width: 100%">
          <el-table-column prop="word" label="敏感词" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="danger" size="small" @click="handleDeleteWord(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 官方回复对话框 -->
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
          <el-input v-model="replyContent" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="输入官方回复内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSendReply">发送回复</el-button>
      </template>
    </el-dialog>

    <!-- 标签对话框 -->
    <el-dialog v-model="tagsDialogVisible" title="评价标签" width="400px" destroy-on-close>
      <el-checkbox-group v-model="editingTags">
        <el-checkbox v-for="tag in REVIEW_TAGS" :key="tag" :value="tag" class="mr-4">{{ tag }}</el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="tagsDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveTags">保存</el-button>
      </template>
    </el-dialog>

    <!-- 模板编辑对话框 -->
    <el-dialog v-model="templateDialogVisible" :title="templateForm.id === 0 ? '新增模板' : '编辑模板'" width="500px" destroy-on-close>
      <el-form label-width="80px">
        <el-form-item label="模板名称">
          <el-input v-model="templateForm.title" placeholder="如：感谢好评" />
        </el-form-item>
        <el-form-item label="模板内容">
          <el-input v-model="templateForm.content" type="textarea" :rows="4" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="templateDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveTemplate">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAttractions } from '@/composables/useAttractions'
import { useReviewAdmin, type AdminReviewItem, type AdminReportItem, type ReplyTemplate } from '@/composables/useReviewAdmin'
import {
  REVIEW_TAGS,
  REVIEW_STATUS_META,
  REPORT_STATUS_META,
  getSensitiveWords,
  addSensitiveWord,
  removeSensitiveWord,
  type ReviewStatus,
  type ReportStatus
} from '@/composables/useReviews'

const { attractions } = useAttractions()
const {
  queryReviews,
  setReviewStatus,
  replyToReview,
  updateReviewTags,
  queryReports,
  rejectReport,
  hideByReport,
  getTemplates,
  saveTemplate,
  deleteTemplate,
  exportReviewsCsv
} = useReviewAdmin()

const activeTab = ref('audit')
const formatTime = (ts: number) => new Date(ts).toLocaleString()

const reviewStatusMeta = (s: ReviewStatus) => REVIEW_STATUS_META[s]
const reportStatusMeta = (s: ReportStatus) => REPORT_STATUS_META[s]

// ---------------- 评价审核 ----------------

const emptyFilters = () => ({
  attractionId: '' as number | '',
  rating: '' as number | '',
  status: '' as ReviewStatus | '',
  tag: ''
})

const filters = ref(emptyFilters())
const timeRange = ref<[string, string] | null>(null)
const tableData = ref<AdminReviewItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const selection = ref<AdminReviewItem[]>([])

const buildQuery = () => ({
  ...filters.value,
  startTime: timeRange.value?.[0] ? Number(timeRange.value[0]) : null,
  // 结束日期取当天 23:59:59
  endTime: timeRange.value?.[1] ? Number(timeRange.value[1]) + 86399999 : null
})

const loadData = () => {
  const result = queryReviews(buildQuery(), page.value, pageSize)
  tableData.value = result.list
  total.value = result.total
}

const search = () => {
  page.value = 1
  loadData()
}

const resetFilters = () => {
  filters.value = emptyFilters()
  timeRange.value = null
  search()
}

const onPageChange = (p: number) => {
  page.value = p
  loadData()
}

const setStatus = (row: AdminReviewItem, status: ReviewStatus) => {
  setReviewStatus([row.id], status)
  loadData()
  ElMessage.success({ message: `已${REVIEW_STATUS_META[status].label}`, duration: 1500 })
}

const batchSetStatus = (status: ReviewStatus) => {
  const label = status === 'approved' ? '通过' : '隐藏'
  ElMessageBox.confirm(`确定批量${label}选中的 ${selection.value.length} 条评价吗？`, '提示', {
    type: 'warning'
  }).then(() => {
    const count = setReviewStatus(selection.value.map(r => r.id), status)
    loadData()
    ElMessage.success({ message: `已批量${label} ${count} 条评价`, duration: 1500 })
  }).catch(() => {})
}

const handleExport = () => {
  const csv = exportReviewsCsv(buildQuery())
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = `reviews_${Date.now()}.csv`
  link.click()
  URL.revokeObjectURL(link.href)
  ElMessage.success({ message: '导出成功', duration: 1500 })
}

// ---------------- 官方回复 ----------------

const replyDialogVisible = ref(false)
const replyTarget = ref<AdminReviewItem | null>(null)
const replyContent = ref('')
const selectedTemplateId = ref<number | ''>('')

const openReply = (row: AdminReviewItem) => {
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
  loadData()
  ElMessage.success({ message: '回复成功', duration: 1500 })
}

// ---------------- 标签 ----------------

const tagsDialogVisible = ref(false)
const tagsTarget = ref<AdminReviewItem | null>(null)
const editingTags = ref<string[]>([])

const openTags = (row: AdminReviewItem) => {
  tagsTarget.value = row
  editingTags.value = [...row.tags]
  tagsDialogVisible.value = true
}

const handleSaveTags = () => {
  if (!tagsTarget.value) return
  const error = updateReviewTags(tagsTarget.value.id, editingTags.value)
  if (error) {
    ElMessage.warning({ message: error, duration: 1500 })
    return
  }
  tagsDialogVisible.value = false
  loadData()
  ElMessage.success({ message: '标签已保存', duration: 1500 })
}

// ---------------- 举报处理 ----------------

const reports = ref<AdminReportItem[]>([])
const reportStatus = ref<ReportStatus | ''>('')

const loadReports = () => {
  reports.value = queryReports(reportStatus.value)
}

const handleRejectReport = (row: AdminReportItem) => {
  ElMessageBox.confirm('确定驳回该举报吗？被举报评价将保持展示。', '提示', { type: 'warning' })
    .then(() => {
      rejectReport(row.id)
      loadReports()
      ElMessage.success({ message: '已驳回举报', duration: 1500 })
    }).catch(() => {})
}

const handleHideByReport = (row: AdminReportItem) => {
  ElMessageBox.confirm('确定据此隐藏该评价吗？隐藏后用户端将不再展示。', '警告', { type: 'warning' })
    .then(() => {
      hideByReport(row.id)
      loadReports()
      loadData()
      ElMessage.success({ message: '已隐藏该评价', duration: 1500 })
    }).catch(() => {})
}

// ---------------- 回复模板 ----------------

const templates = ref<ReplyTemplate[]>([])
const templateDialogVisible = ref(false)
const templateForm = ref<ReplyTemplate>({ id: 0, title: '', content: '' })

const loadTemplates = () => {
  templates.value = getTemplates()
}

const openTemplateDialog = (row?: ReplyTemplate) => {
  templateForm.value = row ? { ...row } : { id: 0, title: '', content: '' }
  templateDialogVisible.value = true
}

const handleSaveTemplate = () => {
  const error = saveTemplate(templateForm.value)
  if (error) {
    ElMessage.warning({ message: error, duration: 1500 })
    return
  }
  templateDialogVisible.value = false
  loadTemplates()
  ElMessage.success({ message: '模板已保存', duration: 1500 })
}

const handleDeleteTemplate = (row: ReplyTemplate) => {
  ElMessageBox.confirm(`确定删除模板「${row.title}」吗？`, '提示', { type: 'warning' })
    .then(() => {
      deleteTemplate(row.id)
      loadTemplates()
      ElMessage.success({ message: '模板已删除', duration: 1500 })
    }).catch(() => {})
}

// ---------------- 敏感词库 ----------------

const words = ref<{ word: string }[]>([])
const newWord = ref('')

const loadWords = () => {
  words.value = getSensitiveWords().map(word => ({ word }))
}

const handleAddWord = () => {
  const error = addSensitiveWord(newWord.value)
  if (error) {
    ElMessage.warning({ message: error, duration: 1500 })
    return
  }
  newWord.value = ''
  loadWords()
  ElMessage.success({ message: '敏感词已添加', duration: 1500 })
}

const handleDeleteWord = (row: { word: string }) => {
  ElMessageBox.confirm(`确定删除敏感词「${row.word}」吗？`, '提示', { type: 'warning' })
    .then(() => {
      removeSensitiveWord(row.word)
      loadWords()
      ElMessage.success({ message: '敏感词已删除', duration: 1500 })
    }).catch(() => {})
}

// ---------------- 生命周期 ----------------

const loadAll = () => {
  loadData()
  loadReports()
  loadTemplates()
  loadWords()
}

onMounted(() => {
  loadAll()
  window.addEventListener('reviews-updated', loadAll)
})

onUnmounted(() => {
  window.removeEventListener('reviews-updated', loadAll)
})
</script>
