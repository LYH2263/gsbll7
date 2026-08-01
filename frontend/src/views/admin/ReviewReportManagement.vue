<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <el-radio-group v-model="statusFilter" @change="load">
        <el-radio-button label="">全部</el-radio-button>
        <el-radio-button label="PENDING">待处理</el-radio-button>
        <el-radio-button label="HIDDEN">已隐藏</el-radio-button>
        <el-radio-button label="REJECTED">已驳回</el-radio-button>
      </el-radio-group>
      <el-button @click="load">
        <el-icon class="mr-1"><Refresh /></el-icon> 刷新
      </el-button>
    </div>

    <el-table :data="reports" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="被举报评价" min-width="240">
        <template #default="{ row }">
          <div class="text-gray-500 text-xs mb-1">
            {{ row.attractionName }} · {{ row.reviewUsername }} · {{ row.reviewRating }}星
          </div>
          <div class="text-gray-700">{{ row.reviewContent }}</div>
        </template>
      </el-table-column>
      <el-table-column label="举报信息" width="200">
        <template #default="{ row }">
          <div class="text-xs text-gray-500">举报人：{{ row.reporter || '匿名' }}</div>
          <div class="text-sm mt-1">{{ row.reason || '未填写原因' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="处理结果" min-width="160">
        <template #default="{ row }">
          <div v-if="row.status !== 'PENDING'" class="text-xs text-gray-500">
            <div>{{ row.handledBy }} · {{ formatTime(row.handledAt) }}</div>
            <div v-if="row.handleRemark" class="mt-1">备注：{{ row.handleRemark }}</div>
          </div>
          <span v-else class="text-gray-400 text-xs">待处理</span>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="举报时间" width="170" />
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <template v-if="row.status === 'PENDING'">
            <el-button link type="warning" size="small" @click="handle(row, 'HIDE')">据此隐藏</el-button>
            <el-button link type="info" size="small" @click="handle(row, 'REJECT')">驳回</el-button>
          </template>
          <span v-else class="text-gray-400 text-xs">已处理</span>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { reportApi, type ReviewReportDTO } from '@/api/review'

const loading = ref(false)
const reports = ref<ReviewReportDTO[]>([])
const statusFilter = ref('PENDING')

const statusText = (s: string) =>
  ({ PENDING: '待处理', HIDDEN: '已隐藏', REJECTED: '已驳回' }[s] || s)
const statusType = (s: string) =>
  ({ PENDING: 'warning', HIDDEN: 'danger', REJECTED: 'info' }[s] || 'info')
const formatTime = (t?: string) => (t ? t.replace('T', ' ').substring(0, 19) : '')

const load = async () => {
  loading.value = true
  try {
    reports.value = await reportApi.list(statusFilter.value || undefined)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载举报失败')
  } finally {
    loading.value = false
  }
}

const handle = async (row: ReviewReportDTO, action: 'HIDE' | 'REJECT') => {
  const actionText = action === 'HIDE' ? '据此隐藏该评价' : '驳回该举报'
  try {
    const { value } = await ElMessageBox.prompt(`确认${actionText}？可填写处理备注`, '处理举报', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputValidator: () => true
    })
    const adminUser = JSON.parse(localStorage.getItem('admin_user') || '{}')
    await reportApi.handle(row.id, action, adminUser.username || '管理员', value)
    ElMessage.success('处理完成')
    load()
  } catch { /* cancelled */ }
}

onMounted(load)
</script>
