<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex flex-wrap items-end gap-4 mb-6">
      <div>
        <label class="text-sm text-gray-500 block mb-1">时间范围</label>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          @change="load"
        />
      </div>
      <div>
        <label class="text-sm text-gray-500 block mb-1">闭环状态</label>
        <el-select v-model="closureStatus" placeholder="全部" clearable class="w-40" @change="load">
          <el-option label="待处理" value="PENDING" />
          <el-option label="处理中" value="PROCESSING" />
          <el-option label="已闭环" value="CLOSED" />
        </el-select>
      </div>
      <el-button @click="load"><el-icon class="mr-1"><Refresh /></el-icon>刷新</el-button>
      <div class="text-sm text-gray-400 ml-auto">
        差评（≤2星）共 <span class="text-red-500 font-bold">{{ reviews.length }}</span> 条，
        闭环率 <span class="text-green-500 font-bold">{{ closureRate }}%</span>
      </div>
    </div>

    <el-table :data="reviews" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="景点/订单" min-width="150">
        <template #default="{ row }">
          <div class="font-medium">{{ row.attractionName }}</div>
          <div class="text-xs text-gray-400">{{ row.orderNo || '无订单' }}</div>
        </template>
      </el-table-column>
      <el-table-column prop="username" label="用户" width="120" />
      <el-table-column label="评分" width="120">
        <template #default="{ row }">
          <el-rate :model-value="row.rating" disabled size="small" />
        </template>
      </el-table-column>
      <el-table-column label="评价内容" min-width="220" show-overflow-tooltip>
        <template #default="{ row }">
          <span>{{ row.content }}</span>
          <el-tag v-if="row.sensitiveHit" type="danger" size="small" class="ml-2">命中敏感词</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="处理人" width="100">
        <template #default="{ row }">{{ row.assignee || '-' }}</template>
      </el-table-column>
      <el-table-column label="闭环状态" width="110">
        <template #default="{ row }">
          <el-tag :type="closureTagType(row.closureStatus)" size="small">
            {{ closureText(row.closureStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="提交时间" width="160" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openHandle(row)">处理</el-button>
          <el-button link type="success" size="small" @click="openReply(row)">回复</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- Handle dialog -->
    <el-dialog v-model="handleVisible" title="差评治理处理" width="520px">
      <el-form label-width="90px">
        <el-form-item label="处理人">
          <el-input v-model="form.assignee" placeholder="请输入处理人" />
        </el-form-item>
        <el-form-item label="闭环状态">
          <el-radio-group v-model="form.closureStatus">
            <el-radio label="PENDING">待处理</el-radio>
            <el-radio label="PROCESSING">处理中</el-radio>
            <el-radio label="CLOSED">已闭环</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理备注">
          <el-input v-model="form.closureRemark" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="联动操作" v-if="form.closureStatus === 'CLOSED'">
          <el-checkbox v-model="form.syncHide">闭环同时隐藏该评价</el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="handleVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitHandle">保存</el-button>
      </template>
    </el-dialog>

    <!-- Reply dialog (reuse round 2 capability) -->
    <el-dialog v-model="replyVisible" title="官方回复" width="520px">
      <div class="mb-3 p-3 bg-gray-50 rounded text-sm text-gray-600">{{ current?.content }}</div>
      <el-input v-model="replyContent" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="回复将展示在用户端评价下方" />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { analyticsApi, type NegativeReview } from '@/api/analytics'
import { reviewApi } from '@/api/review'

const loading = ref(false)
const submitting = ref(false)
const dateRange = ref<[string, string] | null>(null)
const closureStatus = ref('')
const reviews = ref<NegativeReview[]>([])

const closureRate = computed(() => {
  if (reviews.value.length === 0) return '0.0'
  const closed = reviews.value.filter((r) => r.closureStatus === 'CLOSED').length
  return ((closed / reviews.value.length) * 100).toFixed(1)
})

const closureText = (s: string) =>
  ({ PENDING: '待处理', PROCESSING: '处理中', CLOSED: '已闭环' }[s] || s)
const closureTagType = (s: string) =>
  ({ PENDING: 'danger', PROCESSING: 'warning', CLOSED: 'success' }[s] || 'info')

const load = async () => {
  loading.value = true
  try {
    reviews.value = await analyticsApi.negative({
      startDate: dateRange.value?.[0],
      endDate: dateRange.value?.[1],
      closureStatus: closureStatus.value || undefined
    })
  } finally {
    loading.value = false
  }
}

const handleVisible = ref(false)
const current = ref<NegativeReview | null>(null)
const form = ref({ assignee: '', closureStatus: 'PROCESSING', closureRemark: '', syncHide: false })

const openHandle = (row: NegativeReview) => {
  current.value = row
  form.value = {
    assignee: row.assignee || '',
    closureStatus: row.closureStatus || 'PENDING',
    closureRemark: row.closureRemark || '',
    syncHide: false
  }
  handleVisible.value = true
}

const submitHandle = async () => {
  if (!current.value) return
  submitting.value = true
  try {
    await analyticsApi.assign(current.value.id, {
      assignee: form.value.assignee,
      closureStatus: form.value.closureStatus as 'PENDING' | 'PROCESSING' | 'CLOSED',
      closureRemark: form.value.closureRemark,
      syncHide: form.value.syncHide,
      hiddenReason: '差评治理闭环处理'
    })
    ElMessage.success('处理结果已保存')
    handleVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '保存失败')
  } finally {
    submitting.value = false
  }
}

const replyVisible = ref(false)
const replyContent = ref('')
const openReply = (row: NegativeReview) => {
  current.value = row
  replyContent.value = ''
  replyVisible.value = true
}
const submitReply = async () => {
  if (!current.value || !replyContent.value.trim()) {
    ElMessage.warning('请填写回复内容')
    return
  }
  submitting.value = true
  try {
    await reviewApi.reply(current.value.id, replyContent.value)
    ElMessage.success('回复成功')
    replyVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '回复失败')
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>
