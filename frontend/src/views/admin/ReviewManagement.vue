<template>
  <div class="space-y-4">
    <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <div class="flex flex-wrap gap-4 items-end">
        <div class="flex flex-col">
          <label class="text-xs text-gray-500 mb-1">景点</label>
          <el-select v-model="filters.attractionId" placeholder="全部景点" clearable class="w-48">
            <el-option v-for="a in attractions" :key="a.id" :label="a.name" :value="a.id" />
          </el-select>
        </div>
        <div class="flex flex-col">
          <label class="text-xs text-gray-500 mb-1">评分</label>
          <el-select v-model="filters.rating" placeholder="全部评分" clearable class="w-28">
            <el-option v-for="n in 5" :key="n" :label="n + '星'" :value="n" />
          </el-select>
        </div>
        <div class="flex flex-col">
          <label class="text-xs text-gray-500 mb-1">状态</label>
          <el-select v-model="filters.status" placeholder="全部状态" clearable class="w-32">
            <el-option label="待审核" value="PENDING" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已隐藏" value="HIDDEN" />
          </el-select>
        </div>
        <div class="flex flex-col">
          <label class="text-xs text-gray-500 mb-1">标签</label>
          <el-select v-model="filters.tag" placeholder="全部标签" clearable class="w-32">
            <el-option v-for="t in REVIEW_TAGS" :key="t" :label="t" :value="t" />
          </el-select>
        </div>
        <div class="flex flex-col">
          <label class="text-xs text-gray-500 mb-1">时间范围</label>
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始"
            end-placeholder="结束"
            value-format="YYYY-MM-DD"
            class="w-64"
          />
        </div>
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
        <div class="flex-grow"></div>
        <el-button type="success" plain @click="onExport">
          <el-icon class="mr-1"><Download /></el-icon>导出 CSV
        </el-button>
      </div>
    </div>

    <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <div class="flex justify-between items-center mb-4">
        <div class="flex gap-2">
          <el-button type="success" size="small" :disabled="selectedIds.length === 0" @click="onBatchApprove">
            批量通过
          </el-button>
          <el-button type="warning" size="small" :disabled="selectedIds.length === 0" @click="onBatchHide">
            批量隐藏
          </el-button>
        </div>
        <div class="text-sm text-gray-500">共 {{ total }} 条，已选 {{ selectedIds.length }} 条</div>
      </div>

      <el-table
        :data="pagedList"
        style="width: 100%"
        @selection-change="onSelectionChange"
        row-key="id"
        border
      >
        <el-table-column type="selection" width="48" reserve-selection />
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="用户" width="110">
          <template #default="{ row }">
            <span class="font-medium">{{ row.username }}</span>
          </template>
        </el-table-column>
        <el-table-column label="景点" width="110">
          <template #default="{ row }">{{ row.attractionName }}</template>
        </el-table-column>
        <el-table-column label="评分" width="130">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="标签" width="160">
          <template #default="{ row }">
            <el-select
              v-model="row.tags"
              multiple
              placeholder="打标签"
              size="small"
              collapse-tags
              collapse-tags-tooltip
              @change="(val: string[]) => onTagsChange(row, val)"
            >
              <el-option v-for="t in REVIEW_TAGS" :key="t" :label="t" :value="t" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="评价原文" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="whitespace-pre-wrap leading-relaxed">{{ row.content }}</div>
          </template>
        </el-table-column>
        <el-table-column label="官方回复" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.officialReply" class="text-green-600">{{ row.officialReply }}</span>
            <span v-else class="text-gray-300">未回复</span>
          </template>
        </el-table-column>
        <el-table-column prop="orderId" label="关联订单" width="150">
          <template #default="{ row }">
            <span v-if="row.orderId" class="text-xs text-gray-500">{{ row.orderId }}</span>
            <span v-else class="text-gray-300">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" size="small" @click="onApprove(row)" :disabled="row.status === 'APPROVED'">通过</el-button>
            <el-button link type="warning" size="small" @click="onHide(row)" :disabled="row.status === 'HIDDEN'">隐藏</el-button>
            <el-button link type="primary" size="small" @click="openReply(row)" :disabled="row.status !== 'APPROVED'">回复</el-button>
            <el-button link type="danger" size="small" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="flex justify-end mt-4">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </div>

    <el-dialog v-model="replyDialogVisible" title="官方回复" width="600px">
      <div class="mb-4">
        <div class="text-sm text-gray-500 mb-2">评价原文：</div>
        <div class="bg-gray-50 p-3 rounded text-sm leading-relaxed">{{ currentReview?.content }}</div>
      </div>
      <div class="mb-3">
        <div class="text-sm text-gray-500 mb-2">选择回复模板（可选，插入后可编辑）：</div>
        <el-select v-model="selectedTemplateId" placeholder="选择模板" clearable class="w-full" @change="onTemplateChange">
          <el-option v-for="t in templates" :key="t.id" :label="t.title" :value="t.id" />
        </el-select>
      </div>
      <el-input v-model="replyContent" type="textarea" :rows="5" placeholder="请输入官方回复内容" maxlength="500" show-word-limit />
      <template #footer>
        <el-button @click="replyDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Download } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useReview, REVIEW_TAGS, type Review, type ReviewStatus } from '@/composables/useReview'
import { loadAttractions } from '@/utils/attractions'

const {
  queryReviews,
  approve,
  hide,
  batchApprove,
  batchHide,
  reply,
  updateTags,
  adminDelete,
  downloadCsv,
  getTemplates
} = useReview()

const attractions = loadAttractions()
const templates = computed(() => getTemplates())

const filters = ref({
  attractionId: undefined as number | undefined,
  rating: undefined as number | undefined,
  status: '' as ReviewStatus | '',
  tag: ''
})
const dateRange = ref<[string, string] | null>(null)
const page = ref(1)
const pageSize = ref(10)
const selectedIds = ref<number[]>([])

const result = ref<{ list: Review[]; total: number }>({ list: [], total: 0 })

const pagedList = computed(() => result.value.list)
const total = computed(() => result.value.total)

const runQuery = () => {
  const q = {
    attractionId: filters.value.attractionId,
    rating: filters.value.rating,
    status: filters.value.status,
    tag: filters.value.tag,
    startTime: dateRange.value ? dateRange.value[0] : undefined,
    endTime: dateRange.value ? dateRange.value[1] : undefined,
    page: page.value,
    pageSize: pageSize.value
  }
  result.value = queryReviews(q)
}

const onSearch = () => {
  page.value = 1
  runQuery()
}
const onReset = () => {
  filters.value = { attractionId: undefined, rating: undefined, status: '', tag: '' }
  dateRange.value = null
  page.value = 1
  runQuery()
}

const onSelectionChange = (rows: Review[]) => {
  selectedIds.value = rows.map((r) => r.id)
}

const refresh = () => runQuery()

const onApprove = (row: Review) => {
  approve(row.id)
  ElMessage.success('已通过')
  refresh()
}
const onHide = (row: Review) => {
  hide(row.id)
  ElMessage.success('已隐藏')
  refresh()
}
const onBatchApprove = () => {
  batchApprove(selectedIds.value)
  ElMessage.success(`已批量通过 ${selectedIds.value.length} 条`)
  selectedIds.value = []
  refresh()
}
const onBatchHide = () => {
  batchHide(selectedIds.value)
  ElMessage.success(`已批量隐藏 ${selectedIds.value.length} 条`)
  selectedIds.value = []
  refresh()
}
const onDelete = (row: Review) => {
  ElMessageBox.confirm(`确定删除该评价吗？此操作不可恢复。`, '警告', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => {
    adminDelete(row.id)
    ElMessage.success('已删除')
    refresh()
  })
}

const onTagsChange = (row: Review, val: string[]) => {
  updateTags(row.id, val)
  ElMessage.success('标签已更新')
}

const replyDialogVisible = ref(false)
const currentReview = ref<Review | null>(null)
const replyContent = ref('')
const selectedTemplateId = ref<number | undefined>(undefined)

const openReply = (row: Review) => {
  currentReview.value = row
  replyContent.value = row.officialReply || ''
  selectedTemplateId.value = undefined
  replyDialogVisible.value = true
}
const onTemplateChange = (id: number) => {
  const t = templates.value.find((x) => x.id === id)
  if (t) replyContent.value = t.content
}
const submitReply = () => {
  if (!currentReview.value) return
  const r = reply(currentReview.value.id, replyContent.value)
  if (r.success) {
    ElMessage.success(r.message)
    replyDialogVisible.value = false
    refresh()
  } else {
    ElMessage.warning(r.message)
  }
}

const onExport = () => {
  downloadCsv({
    attractionId: filters.value.attractionId,
    rating: filters.value.rating,
    status: filters.value.status,
    tag: filters.value.tag,
    startTime: dateRange.value ? dateRange.value[0] : undefined,
    endTime: dateRange.value ? dateRange.value[1] : undefined
  }, `评价数据_${new Date().toISOString().slice(0, 10)}.csv`)
  ElMessage.success('导出成功')
}

const statusType = (s: ReviewStatus) =>
  s === 'APPROVED' ? 'success' : s === 'PENDING' ? 'warning' : 'info'
const statusLabel = (s: ReviewStatus) =>
  s === 'APPROVED' ? '已通过' : s === 'PENDING' ? '待审核' : '已隐藏'
const formatDate = (iso: string) => {
  const d = new Date(iso)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

onMounted(() => {
  runQuery()
})
</script>
