<template>
  <div class="space-y-4">
    <div class="bg-white p-4 rounded-xl shadow-sm border border-gray-100 flex flex-wrap items-end gap-4">
      <div>
        <label class="text-xs text-gray-500 block mb-1">处理状态</label>
        <el-select v-model="filterStatus" placeholder="全部" clearable class="w-40" @change="loadData">
          <el-option label="待处理" value="PENDING" />
          <el-option label="处理中" value="PROCESSING" />
          <el-option label="已闭环" value="CLOSED" />
        </el-select>
      </div>
      <el-input v-model="keyword" placeholder="搜索景点/用户/内容" clearable class="w-64" @input="loadData" />
      <div class="flex-grow"></div>
      <div class="text-sm text-gray-500">
        共 <span class="font-bold text-rose-500">{{ list.length }}</span> 条差评，
        待闭环 <span class="font-bold text-orange-500">{{ pendingCount }}</span> 条
      </div>
    </div>

    <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <el-table :data="filteredList" style="width: 100%" border>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="景点" width="120">
          <template #default="{ row }">
            <span class="font-medium">{{ row.attractionName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="130">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="评价原文" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ row.content }}</template>
        </el-table-column>
        <el-table-column prop="username" label="用户" width="100" />
        <el-table-column label="处理人" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.handler" size="small" type="info">{{ row.handler }}</el-tag>
            <span v-else class="text-gray-300 text-xs">未分配</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="handleStatusType(row.handleStatus)" size="small">
              {{ handleStatusLabel(row.handleStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="处理备注" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.handleNote || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openAssign(row)">分配</el-button>
            <el-button link type="warning" size="small" @click="openHandle(row)">处理</el-button>
            <el-button link type="success" size="small" @click="quickReply(row)" :disabled="row.status !== 'APPROVED'">回复</el-button>
            <el-button link type="info" size="small" @click="quickHide(row)" :disabled="row.status === 'HIDDEN'">隐藏</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="assignVisible" title="分配处理人" width="420px">
      <el-form label-width="80px">
        <el-form-item label="处理人">
          <el-select v-model="assignForm.handler" placeholder="选择或输入处理人" filterable allow-create default-first-option class="w-full">
            <el-option v-for="h in handlers" :key="h" :label="h" :value="h" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAssign">确定分配</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="handleVisible" title="处理差评" width="500px">
      <el-form label-width="80px">
        <el-form-item label="处理状态">
          <el-radio-group v-model="handleForm.status">
            <el-radio label="PROCESSING">处理中</el-radio>
            <el-radio label="CLOSED">已闭环</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理备注">
          <el-input v-model="handleForm.note" type="textarea" :rows="4" placeholder="记录处理过程、联系游客情况、补偿措施等" maxlength="500" show-word-limit />
        </el-form-item>
        <div class="text-xs text-gray-400 pl-20">提示：标记为「已闭环」后将记录闭环时间，并计入差评闭环率统计。</div>
      </el-form>
      <template #footer>
        <el-button @click="handleVisible = false">取消</el-button>
        <el-button type="primary" @click="submitHandle">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="replyVisible" title="官方回复" width="500px">
      <div class="text-sm text-gray-500 mb-2 bg-gray-50 p-2 rounded">{{ currentReview?.content }}</div>
      <el-input v-model="replyContent" type="textarea" :rows="4" placeholder="请输入回复内容（可联动第2轮的回复能力）" maxlength="500" show-word-limit />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useReview, type Review, type HandleStatus } from '@/composables/useReview'

const {
  getNegativeReviews,
  assignHandler,
  updateHandleStatus,
  reply,
  hide
} = useReview()

const filterStatus = ref('')
const keyword = ref('')
const list = ref<Review[]>([])
const handlers = ['客服小王', '客服小李', '运营小张', '主管老陈']

const loadData = () => {
  list.value = getNegativeReviews(filterStatus.value || undefined)
}

const filteredList = computed(() => {
  if (!keyword.value) return list.value
  const k = keyword.value.toLowerCase()
  return list.value.filter(
    (r) =>
      r.attractionName.toLowerCase().includes(k) ||
      r.username.toLowerCase().includes(k) ||
      r.content.toLowerCase().includes(k)
  )
})

const pendingCount = computed(() => list.value.filter((r) => r.handleStatus !== 'CLOSED').length)

const assignVisible = ref(false)
const assignForm = ref({ id: 0, handler: '' })
const openAssign = (row: Review) => {
  assignForm.value = { id: row.id, handler: row.handler || '' }
  assignVisible.value = true
}
const submitAssign = () => {
  if (!assignForm.value.handler) {
    ElMessage.warning('请选择或输入处理人')
    return
  }
  assignHandler(assignForm.value.id, assignForm.value.handler)
  ElMessage.success('已分配处理人')
  assignVisible.value = false
  loadData()
}

const handleVisible = ref(false)
const handleForm = ref({ id: 0, status: 'PROCESSING' as HandleStatus, note: '' })
const openHandle = (row: Review) => {
  handleForm.value = {
    id: row.id,
    status: (row.handleStatus as HandleStatus) || 'PROCESSING',
    note: row.handleNote || ''
  }
  handleVisible.value = true
}
const submitHandle = () => {
  updateHandleStatus(handleForm.value.id, handleForm.value.status, handleForm.value.note)
  ElMessage.success(handleForm.value.status === 'CLOSED' ? '差评已闭环' : '处理状态已更新')
  handleVisible.value = false
  loadData()
}

const replyVisible = ref(false)
const replyContent = ref('')
const currentReview = ref<Review | null>(null)
const quickReply = (row: Review) => {
  currentReview.value = row
  replyContent.value = row.officialReply || ''
  replyVisible.value = true
}
const submitReply = () => {
  if (!currentReview.value) return
  const r = reply(currentReview.value.id, replyContent.value)
  if (r.success) {
    ElMessage.success(r.message)
    replyVisible.value = false
    loadData()
  } else {
    ElMessage.warning(r.message)
  }
}

const quickHide = (row: Review) => {
  hide(row.id)
  ElMessage.success('评价已隐藏')
  loadData()
}

const handleStatusType = (s: string | null) => {
  if (s === 'CLOSED') return 'success'
  if (s === 'PROCESSING') return 'warning'
  return 'danger'
}
const handleStatusLabel = (s: string | null) => {
  if (s === 'CLOSED') return '已闭环'
  if (s === 'PROCESSING') return '处理中'
  return '待处理'
}

onMounted(loadData)
</script>
