<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <el-tabs v-model="activeTab">
      <!-- ================= 精选分发 ================= -->
      <el-tab-pane label="精选分发" name="featured">
        <div class="flex justify-between items-center mb-4">
          <span class="text-xs text-gray-400">候选池按质量分降序（评分 / 正文长度 / 标签 / 有用数 / 官方回复加权）</span>
          <el-button v-if="featuredList.length === 0" type="primary" plain @click="handleSeed">生成分发演示数据</el-button>
        </div>

        <h3 class="text-base font-bold text-gray-800 mb-3 border-l-4 border-yellow-500 pl-3">当前精选（{{ featuredList.length }}）</h3>
        <el-table :data="featuredList" style="width: 100%" class="mb-8">
          <el-table-column prop="spotName" label="景点" width="110" />
          <el-table-column prop="username" label="用户" width="110" />
          <el-table-column label="评分" width="130">
            <template #default="{ row }">
              <el-rate :model-value="row.rating" disabled size="small" />
            </template>
          </el-table-column>
          <el-table-column prop="content" label="评价内容" min-width="200" show-overflow-tooltip />
          <el-table-column prop="featuredWeight" label="权重" width="80" align="center" sortable />
          <el-table-column label="展示位" width="180">
            <template #default="{ row }">
              <el-tag v-for="slot in row.featuredSlots" :key="slot" size="small" effect="plain" class="mr-1">
                {{ slotLabel(slot) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="usefulCount" label="有用数" width="90" align="center" sortable />
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openFeaturedDialog(row)">调整</el-button>
              <el-button link type="danger" size="small" @click="cancelFeatured(row)">取消精选</el-button>
            </template>
          </el-table-column>
        </el-table>

        <h3 class="text-base font-bold text-gray-800 mb-3 border-l-4 border-green-500 pl-3">精选候选（按质量分排序）</h3>
        <el-table :data="candidates" style="width: 100%" max-height="480">
          <el-table-column prop="spotName" label="景点" width="110" />
          <el-table-column prop="username" label="用户" width="110" />
          <el-table-column label="评分" width="130">
            <template #default="{ row }">
              <el-rate :model-value="row.rating" disabled size="small" />
            </template>
          </el-table-column>
          <el-table-column prop="content" label="评价内容" min-width="200" show-overflow-tooltip />
          <el-table-column label="标签" width="120">
            <template #default="{ row }">
              <el-tag v-for="tag in row.tags" :key="tag" size="small" effect="plain" class="mr-1">{{ tag }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="qualityScore" label="质量分" width="110" align="center" sortable>
            <template #default="{ row }">
              <el-tag :type="row.qualityScore >= 80 ? 'success' : row.qualityScore >= 60 ? 'warning' : 'info'" size="small">
                {{ row.qualityScore }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="usefulCount" label="有用数" width="90" align="center" sortable />
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <el-button link type="success" size="small" @click="openFeaturedDialog(row)">设为精选</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ================= 口碑改善任务 ================= -->
      <el-tab-pane label="口碑改善任务" name="tasks">
        <div class="flex justify-between items-center mb-4">
          <span class="text-xs text-gray-400">任务进度实时对比当前口碑指标，并与差评治理闭环状态联动</span>
          <el-button type="primary" @click="openTaskDialog()">新增改善任务</el-button>
        </div>
        <el-table :data="tasks" style="width: 100%">
          <el-table-column prop="spotName" label="景点" width="120" />
          <el-table-column prop="owner" label="负责人" width="110" />
          <el-table-column label="目标均分 / 当前" width="150" align="center">
            <template #default="{ row }">
              {{ row.targetAvg.toFixed(1) }} /
              <span :class="row.currentAvg >= row.targetAvg ? 'text-green-600' : 'text-red-500'" class="font-bold">
                {{ row.currentAvg.toFixed(1) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="目标好评率 / 当前" min-width="200">
            <template #default="{ row }">
              <div class="text-xs text-gray-500 mb-1">{{ row.targetPositiveRate }}% / 当前 {{ row.currentPositiveRate }}%</div>
              <el-progress
                :percentage="Math.min(Math.round((row.currentPositiveRate / row.targetPositiveRate) * 100), 100)"
                :stroke-width="8"
                :status="row.currentPositiveRate >= row.targetPositiveRate ? 'success' : undefined"
              />
            </template>
          </el-table-column>
          <el-table-column label="差评未闭环" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="row.negativeOpen > 0 ? 'danger' : 'success'" size="small" effect="plain">
                {{ row.negativeOpen }} 条
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="截止日" width="120">
            <template #default="{ row }">{{ formatDate(row.deadline) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="taskStatusMeta(row.status).type" size="small">{{ taskStatusMeta(row.status).label }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button link type="danger" size="small" @click="handleDeleteTask(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ================= 通知中心 ================= -->
      <el-tab-pane label="通知中心" name="notifications">
        <div class="flex justify-between items-center mb-4">
          <span class="text-xs text-gray-400">管理员通知：任务到期提醒等（未读 {{ unreadAdmin }} 条）</span>
          <el-button size="small" :disabled="unreadAdmin === 0" @click="handleMarkAllRead">全部已读</el-button>
        </div>
        <el-table :data="adminNotifications" style="width: 100%">
          <el-table-column label="类型" width="110">
            <template #default="{ row }">
              <el-tag :type="notificationTypeMeta(row.type).type" size="small">{{ notificationTypeMeta(row.type).label }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" width="200">
            <template #default="{ row }">
              <span :class="{ 'font-bold': !row.read }">{{ row.title }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="content" label="内容" show-overflow-tooltip />
          <el-table-column label="时间" width="170">
            <template #default="{ row }">
              <span class="text-xs text-gray-500">{{ formatTime(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <el-button v-if="!row.read" link type="primary" size="small" @click="handleMarkRead(row)">标记已读</el-button>
              <span v-else class="text-xs text-gray-300">已读</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 精选配置对话框 -->
    <el-dialog v-model="featuredDialogVisible" :title="featuredTarget?.featured ? '调整精选' : '设为精选'" width="480px" destroy-on-close>
      <div v-if="featuredTarget" class="mb-4 bg-gray-50 rounded-lg p-3 text-sm text-gray-600 border border-gray-100">
        <span class="font-semibold text-gray-800">{{ featuredTarget.username }}</span>：{{ featuredTarget.content }}
      </div>
      <el-form label-width="90px">
        <el-form-item label="排序权重">
          <el-input-number v-model="featuredForm.weight" :min="0" :max="100" />
          <span class="text-xs text-gray-400 ml-2">越大越靠前</span>
        </el-form-item>
        <el-form-item label="展示位">
          <el-checkbox-group v-model="featuredForm.slots">
            <el-checkbox v-for="slot in FEATURED_SLOTS" :key="slot.value" :value="slot.value">{{ slot.label }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="featuredDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveFeatured">确定</el-button>
      </template>
    </el-dialog>

    <!-- 改善任务对话框 -->
    <el-dialog v-model="taskDialogVisible" title="新增口碑改善任务" width="480px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="景点">
          <el-select v-model="taskForm.attractionId" class="w-full" placeholder="选择景点">
            <el-option v-for="spot in attractions" :key="spot.id" :label="spot.name" :value="spot.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标均分">
          <el-input-number v-model="taskForm.targetAvg" :min="1" :max="5" :step="0.1" />
        </el-form-item>
        <el-form-item label="目标好评率">
          <el-input-number v-model="taskForm.targetPositiveRate" :min="1" :max="100" />
          <span class="text-xs text-gray-400 ml-2">%（评分≥4 占比）</span>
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
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAttractions } from '@/composables/useAttractions'
import {
  useDistribution,
  FEATURED_SLOTS,
  TASK_STATUS_META,
  type FeaturedItem,
  type TaskView,
  type TaskStatus
} from '@/composables/useDistribution'
import {
  useNotifications,
  NOTIFICATION_TYPE_META,
  type NotificationItem,
  type NotificationType
} from '@/composables/useNotifications'

const route = useRoute()
const { attractions } = useAttractions()
const {
  setFeatured,
  getFeaturedCandidates,
  getFeaturedList,
  listTasks,
  createTask,
  deleteTask,
  ensureDistributionSeed
} = useDistribution()
const { listNotifications, markNotificationRead, markAllNotificationsRead } = useNotifications()

const activeTab = ref((route.query.tab as string) || 'featured')
const formatTime = (ts: number) => new Date(ts).toLocaleString()
const formatDate = (ts: number) => new Date(ts).toLocaleDateString()
const slotLabel = (slot: string) => FEATURED_SLOTS.find(s => s.value === slot)?.label || slot
const taskStatusMeta = (s: TaskStatus) => TASK_STATUS_META[s]
const notificationTypeMeta = (t: NotificationType) => NOTIFICATION_TYPE_META[t]

// ---------------- 精选分发 ----------------

const featuredList = ref<FeaturedItem[]>([])
const candidates = ref<FeaturedItem[]>([])

const loadFeatured = () => {
  featuredList.value = getFeaturedList()
  candidates.value = getFeaturedCandidates()
}

const featuredDialogVisible = ref(false)
const featuredTarget = ref<FeaturedItem | null>(null)
const featuredForm = ref<{ weight: number; slots: string[] }>({ weight: 0, slots: ['detail'] })

const openFeaturedDialog = (row: FeaturedItem) => {
  featuredTarget.value = row
  featuredForm.value = {
    weight: row.featured ? row.featuredWeight || 0 : row.qualityScore,
    slots: row.featured ? [...(row.featuredSlots || ['detail'])] : ['detail']
  }
  featuredDialogVisible.value = true
}

const saveFeatured = () => {
  if (!featuredTarget.value) return
  if (featuredForm.value.slots.length === 0) {
    ElMessage.warning({ message: '请至少选择一个展示位', duration: 1500 })
    return
  }
  const error = setFeatured(featuredTarget.value.id, true, featuredForm.value.weight, featuredForm.value.slots)
  if (error) {
    ElMessage.warning({ message: error, duration: 1500 })
    return
  }
  featuredDialogVisible.value = false
  loadFeatured()
  ElMessage.success({ message: '精选配置已保存', duration: 1500 })
}

const cancelFeatured = (row: FeaturedItem) => {
  ElMessageBox.confirm(`确定取消该评价的精选吗？`, '提示', { type: 'warning' })
    .then(() => {
      setFeatured(row.id, false, 0, [])
      loadFeatured()
      ElMessage.success({ message: '已取消精选', duration: 1500 })
    }).catch(() => {})
}

// ---------------- 口碑改善任务 ----------------

const tasks = ref<TaskView[]>([])
const taskDialogVisible = ref(false)
const taskForm = ref({
  attractionId: '' as number | '',
  targetAvg: 4.5,
  targetPositiveRate: 90,
  deadline: '' as string | number,
  owner: '',
  note: ''
})

const loadTasks = () => {
  tasks.value = listTasks()
}

const openTaskDialog = () => {
  taskForm.value = { attractionId: '', targetAvg: 4.5, targetPositiveRate: 90, deadline: '', owner: '', note: '' }
  taskDialogVisible.value = true
}

const saveTask = () => {
  const spot = attractions.value.find(a => a.id === taskForm.value.attractionId)
  const error = createTask({
    attractionId: Number(taskForm.value.attractionId),
    spotName: spot?.name || '',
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
  loadTasks()
  ElMessage.success({ message: '任务已创建', duration: 1500 })
}

const handleDeleteTask = (row: TaskView) => {
  ElMessageBox.confirm(`确定删除「${row.spotName}」的改善任务吗？`, '提示', { type: 'warning' })
    .then(() => {
      deleteTask(row.id)
      loadTasks()
      ElMessage.success({ message: '任务已删除', duration: 1500 })
    }).catch(() => {})
}

// ---------------- 管理员通知中心 ----------------

const adminNotifications = ref<NotificationItem[]>([])
const unreadAdmin = computed(() => adminNotifications.value.filter(n => !n.read).length)

const loadNotifications = () => {
  adminNotifications.value = listNotifications('admin')
}

const handleMarkRead = (row: NotificationItem) => {
  markNotificationRead(row.id, 'admin')
  loadNotifications()
}

const handleMarkAllRead = () => {
  markAllNotificationsRead('admin')
  loadNotifications()
  ElMessage.success({ message: '已全部标记已读', duration: 1500 })
}

// ---------------- 种子与生命周期 ----------------

const handleSeed = () => {
  if (ensureDistributionSeed()) {
    ElMessage.success({ message: '分发演示数据已生成', duration: 1500 })
    loadAll()
  }
}

const loadAll = () => {
  loadFeatured()
  loadTasks()
  loadNotifications()
}

const onUpdated = () => loadAll()

// 管理端铃铛跳转时同步切换页签
watch(() => route.query.tab, tab => {
  if (tab) activeTab.value = tab as string
})

onMounted(() => {
  ensureDistributionSeed() // 幂等：仅在无精选数据时生成
  loadAll()
  window.addEventListener('reviews-updated', onUpdated)
  window.addEventListener('notifications-updated', loadNotifications)
})

onUnmounted(() => {
  window.removeEventListener('reviews-updated', onUpdated)
  window.removeEventListener('notifications-updated', loadNotifications)
})
</script>
