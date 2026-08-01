<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <div class="flex gap-3">
        <el-radio-group v-model="filterStatus" @change="loadData">
          <el-radio-button label="">全部</el-radio-button>
          <el-radio-button label="PENDING">待处理</el-radio-button>
          <el-radio-button label="RESOLVED">已处理(隐藏)</el-radio-button>
          <el-radio-button label="REJECTED">已驳回</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <el-table :data="list" style="width: 100%" border>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="举报人" width="120">
        <template #default="{ row }">{{ row.reporterName || '匿名' }}</template>
      </el-table-column>
      <el-table-column label="被举报评价" min-width="240">
        <template #default="{ row }">
          <div class="text-xs text-gray-400 mb-1">
            用户：{{ row.reviewUsername || '-' }} ｜ 景点：{{ row.attractionName || '-' }}
          </div>
          <div class="text-sm leading-relaxed line-clamp-2">{{ row.reviewContent || '（评价已删除）' }}</div>
        </template>
      </el-table-column>
      <el-table-column prop="reason" label="举报理由" min-width="160" show-overflow-tooltip />
      <el-table-column label="状态" width="110" align="center">
        <template #default="{ row }">
          <el-tag :type="reportStatusType(row.status)" size="small">{{ reportStatusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="举报时间" width="160">
        <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <template v-if="row.status === 'PENDING'">
            <el-button link type="warning" size="small" @click="openHandle(row, 'resolve')">据此隐藏</el-button>
            <el-button link type="info" size="small" @click="openHandle(row, 'reject')">驳回</el-button>
          </template>
          <span v-else class="text-xs text-gray-400">{{ row.handleNote || '已处理' }}</span>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogMode === 'resolve' ? '隐藏评价并处理举报' : '驳回举报'" width="480px">
      <div class="mb-3 text-sm text-gray-600">
        {{ dialogMode === 'resolve' ? '确认后该评价将被隐藏，普通用户不可见。' : '驳回后举报将关闭，评价保持原状。' }}
      </div>
      <el-input v-model="handleNote" type="textarea" :rows="3" placeholder="处理备注（可选）" maxlength="200" show-word-limit />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button :type="dialogMode === 'resolve' ? 'warning' : 'info'" @click="submitHandle">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useReview, type ReviewReport } from '@/composables/useReview'

const { getReports, rejectReport, resolveReport, reviews } = useReview()

const filterStatus = ref('')
const list = ref<any[]>([])

const loadData = () => {
  const reports = getReports(filterStatus.value || undefined) as ReviewReport[]
  list.value = reports.map((r) => {
    const review = reviews.value.find((x) => x.id === r.reviewId)
    return {
      ...r,
      reviewContent: review?.content,
      reviewUsername: review?.username,
      attractionName: review?.attractionName
    }
  })
}

const dialogVisible = ref(false)
const dialogMode = ref<'resolve' | 'reject'>('resolve')
const currentId = ref<number | null>(null)
const handleNote = ref('')

const openHandle = (row: any, mode: 'resolve' | 'reject') => {
  currentId.value = row.id
  dialogMode.value = mode
  handleNote.value = ''
  dialogVisible.value = true
}

const submitHandle = () => {
  if (currentId.value === null) return
  if (dialogMode.value === 'resolve') {
    resolveReport(currentId.value, handleNote.value)
    ElMessage.success('已隐藏评价并关闭举报')
  } else {
    rejectReport(currentId.value, handleNote.value)
    ElMessage.success('已驳回举报')
  }
  dialogVisible.value = false
  loadData()
}

const reportStatusType = (s: string) =>
  s === 'PENDING' ? 'warning' : s === 'RESOLVED' ? 'danger' : 'info'
const reportStatusLabel = (s: string) =>
  s === 'PENDING' ? '待处理' : s === 'RESOLVED' ? '已隐藏' : '已驳回'
const formatDate = (iso: string) => {
  const d = new Date(iso)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

onMounted(loadData)
</script>
