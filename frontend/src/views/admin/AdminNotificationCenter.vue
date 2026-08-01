<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <h3 class="text-lg font-bold text-gray-800">通知中心（管理员）</h3>
      <el-button @click="markAll" :disabled="notifications.length === 0">全部标为已读</el-button>
    </div>
    <el-table :data="notifications" v-loading="loading" border stripe>
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-badge is-dot :hidden="row.read" />
          <span class="text-xs text-gray-400 ml-1">{{ row.read ? '已读' : '未读' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="120">
        <template #default="{ row }">
          <el-tag size="small" :type="typeColor(row.type)">{{ typeText(row.type) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="title" label="标题" min-width="160" />
      <el-table-column prop="content" label="内容" min-width="220" show-overflow-tooltip />
      <el-table-column prop="createdAt" label="时间" width="180" />
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button v-if="!row.read" link type="primary" size="small" @click="markRead(row)">标为已读</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { notificationApi, NOTIFICATION_TYPE_TEXT, type AppNotification } from '@/api/content'

const loading = ref(false)
const notifications = ref<AppNotification[]>([])

const recipient = '客服1号'

const load = async () => {
  loading.value = true
  try {
    notifications.value = await notificationApi.list(recipient)
  } finally {
    loading.value = false
  }
}
const typeText = (t: string) => NOTIFICATION_TYPE_TEXT[t] || t
const typeColor = (t: string) =>
  ({ REPLY: 'primary', FEATURED: 'success', REPORT: 'danger', TASK: 'warning', TASK_DUE: 'danger' }[t] || 'info')
const markRead = async (row: AppNotification) => {
  await notificationApi.markRead(row.id)
  row.read = true
  ElMessage.success('已标记')
}
const markAll = async () => {
  await notificationApi.markAllRead(recipient)
  notifications.value.forEach((n) => (n.read = true))
  ElMessage.success('全部已读')
}

onMounted(load)
</script>
