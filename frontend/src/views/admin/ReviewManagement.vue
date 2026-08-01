<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <!-- Filters -->
    <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4 mb-4">
      <el-select v-model="query.attractionId" placeholder="全部景点" clearable filterable>
        <el-option v-for="a in attractions" :key="a.id" :label="a.name" :value="a.id" />
      </el-select>
      <el-select v-model="query.rating" placeholder="全部评分" clearable>
        <el-option v-for="r in [5,4,3,2,1]" :key="r" :label="r + '星'" :value="r" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable>
        <el-option label="待审核" value="PENDING" />
        <el-option label="已通过" value="APPROVED" />
        <el-option label="已隐藏" value="HIDDEN" />
      </el-select>
      <el-select v-model="query.tag" placeholder="全部标签" clearable>
        <el-option v-for="t in REVIEW_TAGS" :key="t" :label="t" :value="t" />
      </el-select>
    </div>
    <div class="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
      <el-date-picker
        v-model="dateRange"
        type="daterange"
        range-separator="至"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        value-format="YYYY-MM-DD"
        class="w-full"
        @change="onDateChange"
      />
      <el-input v-model="query.keyword" placeholder="搜索内容/用户/订单号" clearable @keyup.enter="loadData" />
      <div class="flex gap-2">
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>
    </div>

    <!-- Batch actions -->
    <div class="flex flex-wrap justify-between items-center mb-4 gap-2">
      <div class="flex gap-2">
        <el-button type="success" :disabled="selection.length === 0" @click="batchAction('approve')">
          批量通过
        </el-button>
        <el-button type="warning" :disabled="selection.length === 0" @click="batchAction('hide')">
          批量隐藏
        </el-button>
        <span class="text-sm text-gray-400 self-center" v-if="selection.length > 0">
          已选 {{ selection.length }} 条
        </span>
      </div>
      <div class="flex gap-2">
        <el-button @click="exportCsv">
          <el-icon class="mr-1"><Download /></el-icon> 导出 CSV
        </el-button>
        <el-button @click="loadData">
          <el-icon class="mr-1"><Refresh /></el-icon> 刷新
        </el-button>
      </div>
    </div>

    <!-- Table -->
    <el-table
      :data="reviews"
      v-loading="loading"
      border
      stripe
      @selection-change="onSelectionChange"
    >
      <el-table-column type="selection" width="48" />
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="景点/订单" min-width="150">
        <template #default="{ row }">
          <div class="font-medium">{{ row.attractionName }}</div>
          <div class="text-xs text-gray-400">{{ row.orderNo || '无关联订单' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="用户" width="120">
        <template #default="{ row }">
          <div class="flex items-center gap-2">
            <el-avatar :size="24" :src="row.userAvatar">{{ row.username?.charAt(0)?.toUpperCase() }}</el-avatar>
            <span>{{ row.username }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="评分" width="120">
        <template #default="{ row }">
          <el-rate :model-value="row.rating" disabled size="small" />
        </template>
      </el-table-column>
      <el-table-column label="标签" width="160">
        <template #default="{ row }">
          <el-tag v-for="t in row.tags" :key="t" size="small" class="mr-1 mb-1" effect="plain">{{ t }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="评价原文" min-width="240" show-overflow-tooltip>
        <template #default="{ row }">
          <span>{{ row.content }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="REVIEW_STATUS_TYPE[row.status as ReviewStatus]" size="small">
            {{ REVIEW_STATUS_TEXT[row.status as ReviewStatus] }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="提交时间" width="160" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status !== 'APPROVED'" link type="success" size="small" @click="singleAction(row, 'approve')">通过</el-button>
          <el-button v-if="row.status !== 'HIDDEN'" link type="warning" size="small" @click="singleAction(row, 'hide')">隐藏</el-button>
          <el-button link type="primary" size="small" @click="openReply(row)">官方回复</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="flex justify-end mt-6">
      <el-pagination
        background
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        :current-page="query.page"
        :page-size="query.size"
        :page-sizes="[10, 20, 50]"
        @current-change="onPageChange"
        @size-change="onSizeChange"
      />
    </div>

    <!-- Reply Dialog -->
    <el-dialog v-model="replyDialogVisible" title="官方回复" width="600px">
      <div class="mb-4 p-3 bg-gray-50 rounded-lg">
        <div class="flex items-center justify-between mb-2">
          <span class="font-medium">{{ replyTarget?.username }}</span>
          <el-rate :model-value="replyTarget?.rating" disabled size="small" />
        </div>
        <p class="text-gray-600 text-sm">{{ replyTarget?.content }}</p>
        <div v-if="replyTarget?.reply" class="mt-3 p-2 bg-blue-50 rounded text-sm">
          <div class="text-blue-600 font-medium mb-1">当前回复（{{ replyTarget.reply.admin }}）：</div>
          <div>{{ replyTarget.reply.content }}</div>
        </div>
      </div>
      <el-form label-position="top">
        <el-form-item label="选择回复模板">
          <el-select v-model="selectedTemplateId" placeholder="选择模板快速填充" clearable @change="applyTemplate" class="w-full">
            <el-option v-for="t in templates" :key="t.id" :label="t.title" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="回复内容（可二次编辑）">
          <el-input v-model="replyContent" type="textarea" :rows="5" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialogVisible = false">取消</el-button>
        <el-button v-if="replyTarget?.reply" type="danger" plain @click="removeReply">删除回复</el-button>
        <el-button type="primary" :loading="replying" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, Refresh } from '@element-plus/icons-vue'
import { reviewApi, templateApi, type ReviewDTO, type ReviewQuery, type ReplyTemplate } from '@/api/review'
import { REVIEW_STATUS_TEXT, REVIEW_STATUS_TYPE, REVIEW_TAGS, type ReviewStatus } from '@/services/reviewService'
import { getStorage } from '@/utils/storage'

const loading = ref(false)
const reviews = ref<ReviewDTO[]>([])
const total = ref(0)
const selection = ref<ReviewDTO[]>([])
const attractions = ref<any[]>([])

const query = reactive<Required<Pick<ReviewQuery, 'page' | 'size'>> & ReviewQuery>({
  attractionId: '',
  rating: '',
  status: 'PENDING',
  tag: '',
  keyword: '',
  startTime: '',
  endTime: '',
  page: 1,
  size: 10
})

const dateRange = ref<[string, string] | null>(null)
const onDateChange = (val: [string, string] | null) => {
  query.startTime = val ? val[0] : ''
  query.endTime = val ? val[1] : ''
}

const loadAttractions = () => {
  const stored = getStorage<any[]>('attractions_data', [])
  const defaults = [
    { id: 1, name: '迎客松' },
    { id: 2, name: '西海大峡谷' },
    { id: 3, name: '光明顶' },
    { id: 4, name: '宏村' },
    { id: 5, name: '莲花峰' }
  ]
  attractions.value = stored.length > 0 ? stored.map((a: any) => ({ id: a.id, name: a.name })) : defaults
}

const loadData = async () => {
  loading.value = true
  try {
    const data = await reviewApi.adminList(query)
    reviews.value = data.list
    total.value = data.total
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载评价失败，请确认后端服务已启动')
    reviews.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

const search = () => {
  query.page = 1
  loadData()
}
const resetQuery = () => {
  query.attractionId = ''
  query.rating = ''
  query.status = ''
  query.tag = ''
  query.keyword = ''
  query.startTime = ''
  query.endTime = ''
  dateRange.value = null
  query.page = 1
  loadData()
}
const onPageChange = (p: number) => { query.page = p; loadData() }
const onSizeChange = (s: number) => { query.size = s; query.page = 1; loadData() }
const onSelectionChange = (rows: ReviewDTO[]) => { selection.value = rows }

const singleAction = async (row: ReviewDTO, action: 'approve' | 'hide') => {
  if (action === 'hide') {
    try {
      const { value } = await ElMessageBox.prompt('请输入隐藏原因（可选）', '隐藏评价', {
        confirmButtonText: '确定隐藏',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputValidator: () => true
      })
      await reviewApi.hide(row.id, value)
      ElMessage.success('评价已隐藏')
      loadData()
    } catch { /* cancelled */ }
  } else {
    await reviewApi.approve(row.id)
    ElMessage.success('评价已通过')
    loadData()
  }
}

const batchAction = async (action: 'approve' | 'hide') => {
  const ids = selection.value.map((r) => r.id)
  if (action === 'hide') {
    try {
      const { value } = await ElMessageBox.prompt(`将隐藏 ${ids.length} 条评价，可填写原因（可选）`, '批量隐藏', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputValidator: () => true
      })
      await reviewApi.batchHide(ids, value)
      ElMessage.success(`已隐藏 ${ids.length} 条评价`)
      loadData()
    } catch { /* cancelled */ }
  } else {
    await reviewApi.batchApprove(ids)
    ElMessage.success(`已通过 ${ids.length} 条评价`)
    loadData()
  }
}

const exportCsv = () => {
  const url = reviewApi.exportUrl(query)
  const token = localStorage.getItem('admin_token')
  fetch(url, { headers: token ? { Authorization: `Bearer ${token}` } : {} })
    .then((res) => res.blob())
    .then((blob) => {
      const link = document.createElement('a')
      link.href = URL.createObjectURL(blob)
      link.download = `reviews_${Date.now()}.csv`
      link.click()
      URL.revokeObjectURL(link.href)
    })
    .catch(() => ElMessage.error('导出失败'))
}

// Reply
const replyDialogVisible = ref(false)
const replyTarget = ref<ReviewDTO | null>(null)
const replyContent = ref('')
const selectedTemplateId = ref<number | null>(null)
const templates = ref<ReplyTemplate[]>([])
const replying = ref(false)

const loadTemplates = async () => {
  try {
    templates.value = await templateApi.list()
  } catch {
    templates.value = []
  }
}

const openReply = (row: ReviewDTO) => {
  replyTarget.value = row
  replyContent.value = row.reply?.content || ''
  selectedTemplateId.value = null
  replyDialogVisible.value = true
  loadTemplates()
}

const applyTemplate = (id: number | null) => {
  if (!id) return
  const t = templates.value.find((x) => x.id === id)
  if (t) replyContent.value = t.content
}

const submitReply = async () => {
  if (!replyContent.value.trim()) {
    ElMessage.warning('请填写回复内容')
    return
  }
  replying.value = true
  try {
    const adminUser = JSON.parse(localStorage.getItem('admin_user') || '{}')
    await reviewApi.reply(replyTarget.value!.id, replyContent.value, adminUser.username || '管理员')
    ElMessage.success('回复成功')
    replyDialogVisible.value = false
    loadData()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '回复失败')
  } finally {
    replying.value = false
  }
}

const removeReply = async () => {
  try {
    await ElMessageBox.confirm('确定删除该官方回复吗？', '提示', { type: 'warning' })
    await reviewApi.deleteReply(replyTarget.value!.id)
    ElMessage.success('回复已删除')
    replyDialogVisible.value = false
    loadData()
  } catch { /* cancelled */ }
}

onMounted(() => {
  loadAttractions()
  loadData()
})
</script>
