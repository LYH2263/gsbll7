<template>
  <div class="space-y-6">
    <!-- Tabs -->
    <div class="bg-white rounded-xl shadow-sm p-2 flex gap-2 items-center">
      <button
        v-for="t in tabs"
        :key="t.value"
        @click="activeTab = t.value"
        :class="['px-5 py-2.5 rounded-lg font-medium transition-all flex items-center gap-2',
          activeTab === t.value ? 'bg-blue-600 text-white shadow' : 'text-gray-600 hover:bg-gray-100']"
      >
        {{ t.label }}
        <el-badge v-if="t.value === 'notify' && adminUnread" :value="adminUnread" />
      </button>
      <div class="flex-grow"></div>
      <el-button type="primary" plain @click="doSeed">补充演示数据</el-button>
    </div>

    <!-- ================= Featured management ================= -->
    <div v-show="activeTab === 'featured'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 space-y-4">
      <div class="flex items-center gap-3">
        <span class="text-sm text-gray-500">精选候选（已通过，按质量分排序）</span>
        <el-select v-model="tagFilter" placeholder="标签筛选" clearable class="w-32">
          <el-option v-for="tag in REVIEW_TAGS" :key="tag" :label="tag" :value="tag" />
        </el-select>
      </div>
      <el-table :data="candidates" size="small">
        <el-table-column prop="attractionName" label="景点" width="110" />
        <el-table-column prop="username" label="用户" width="90" />
        <el-table-column label="评分" width="80">
          <template #default="{ row }"><el-rate :model-value="row.rating" disabled size="small" /></template>
        </el-table-column>
        <el-table-column prop="content" label="内容" min-width="180" show-overflow-tooltip />
        <el-table-column label="质量分" width="90">
          <template #default="{ row }"><span class="font-bold text-blue-600">{{ row.qualityScore }}</span></template>
        </el-table-column>
        <el-table-column label="有用" width="70">
          <template #default="{ row }">{{ row.usefulCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="精选" width="140">
          <template #default="{ row }">
            <el-tag v-if="row.featured" type="success" size="small">{{ slotText(row.featuredSlot) }} · 权重{{ row.featuredWeight }}</el-tag>
            <span v-else class="text-gray-400 text-xs">未精选</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openFeature(row)">配置精选</el-button>
            <el-button v-if="row.featured" link type="danger" size="small" @click="cancelFeatured(row)">取消</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="featureVisible" title="配置精选" width="90%" :max-width="520">
        <div v-if="featureTarget" class="bg-gray-50 rounded-lg p-3 mb-4 text-sm text-gray-600">
          {{ featureTarget.attractionName }} · {{ featureTarget.username }}：{{ featureTarget.content }}
        </div>
        <el-form label-width="90px">
          <el-form-item label="展示位">
            <el-select v-model="featureForm.slot" class="w-full">
              <el-option label="景点详情精华区" value="detail" />
              <el-option label="首页口碑轮播" value="home" />
              <el-option label="两者都展示" value="both" />
            </el-select>
          </el-form-item>
          <el-form-item label="排序权重">
            <el-input-number v-model="featureForm.weight" :min="0" :max="999" />
            <span class="text-xs text-gray-400 ml-2">数值越大越靠前</span>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="featureVisible = false">取消</el-button>
          <el-button type="primary" @click="submitFeature">设为精选</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- ================= Improvement tasks ================= -->
    <div v-show="activeTab === 'tasks'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 space-y-4">
      <div class="flex items-center justify-between">
        <h3 class="text-lg font-bold text-gray-800">口碑改善任务</h3>
        <div class="flex gap-2">
          <el-button @click="doCheckDue">到期检查</el-button>
          <el-button type="primary" @click="openTask()">新建任务</el-button>
        </div>
      </div>
      <el-table :data="tasks" size="small">
        <el-table-column prop="attractionName" label="景点" width="110" />
        <el-table-column label="目标" width="150">
          <template #default="{ row }">均分≥{{ row.targetAvg }} / 好评率≥{{ row.targetGoodRate }}%</template>
        </el-table-column>
        <el-table-column label="当前进度" min-width="200">
          <template #default="{ row }">
            <div class="text-xs text-gray-600">
              当前均分 {{ prog(row).currentAvg }} · 好评率 {{ prog(row).currentGoodRate }}%
              <el-tag :type="prog(row).reached ? 'success' : 'warning'" size="small" class="ml-1">
                {{ prog(row).reached ? '已达标' : '未达标' }}
              </el-tag>
            </div>
            <div class="text-xs text-gray-400 mt-1">
              差评闭环 {{ prog(row).governanceClosed }}/{{ prog(row).governanceTotal }}
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="owner" label="负责人" width="90" />
        <el-table-column prop="deadline" label="截止日" width="120" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="taskType(row.status)" size="small">{{ taskText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openTask(row)">更新</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="taskVisible" :title="taskForm.id ? '更新任务' : '新建改善任务'" width="90%" :max-width="560">
        <el-form label-width="90px">
          <template v-if="!taskForm.id">
            <el-form-item label="景点">
              <el-select v-model="taskForm.attractionId" class="w-full" @change="onAttrChange">
                <el-option v-for="a in attractionOptions" :key="a.id" :label="a.name" :value="a.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="目标均分">
              <el-input-number v-model="taskForm.targetAvg" :min="1" :max="5" :step="0.1" />
            </el-form-item>
            <el-form-item label="目标好评率">
              <el-input-number v-model="taskForm.targetGoodRate" :min="0" :max="100" /> %
            </el-form-item>
            <el-form-item label="负责人">
              <el-input v-model="taskForm.owner" placeholder="任务负责人" />
            </el-form-item>
            <el-form-item label="截止日">
              <el-date-picker v-model="taskForm.deadline" type="date" value-format="YYYY-MM-DD" class="w-full" />
            </el-form-item>
          </template>
          <el-form-item v-if="taskForm.id" label="任务状态">
            <el-select v-model="taskForm.status" class="w-full">
              <el-option label="待处理" value="open" />
              <el-option label="处理中" value="doing" />
              <el-option label="已完成" value="done" />
            </el-select>
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="taskForm.note" type="textarea" :rows="3" placeholder="任务说明 / 进展记录" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="taskVisible = false">取消</el-button>
          <el-button type="primary" @click="submitTask">保存</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- ================= Notification center ================= -->
    <div v-show="activeTab === 'notify'" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 space-y-4">
      <div class="flex items-center justify-between">
        <h3 class="text-lg font-bold text-gray-800">管理端通知中心</h3>
        <el-button size="small" @click="markAllRead('admin')" :disabled="!adminUnread">全部已读</el-button>
      </div>
      <div v-if="adminNotifications.length" class="space-y-2">
        <div
          v-for="n in adminNotifications"
          :key="n.id"
          :class="['border rounded-lg p-3 flex items-start justify-between', n.read ? 'border-gray-100 bg-white' : 'border-blue-100 bg-blue-50']"
        >
          <div>
            <div class="flex items-center gap-2">
              <el-tag size="small" :type="notifyType(n.type)">{{ notifyLabel(n.type) }}</el-tag>
              <span class="font-medium text-gray-800">{{ n.title }}</span>
              <el-badge v-if="!n.read" is-dot />
            </div>
            <p class="text-sm text-gray-600 mt-1">{{ n.content }}</p>
            <span class="text-xs text-gray-400">{{ fmt(n.createdAt) }}</span>
          </div>
          <el-button v-if="!n.read" link type="primary" size="small" @click="markRead(n.id)">标记已读</el-button>
        </div>
      </div>
      <div v-else class="text-center text-gray-400 py-8">暂无通知</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { getStorage } from '@/utils/storage'
import { useDistribution, type ImprovementTask, type FeaturedSlot } from '@/composables/useDistribution'
import type { Review } from '@/composables/useReviews'

const {
  refresh,
  featuredCandidates,
  setFeatured,
  tasks,
  createTask,
  updateTask,
  taskProgress,
  checkDueSoon,
  notificationsFor,
  unreadCountFor,
  markRead,
  markAllRead,
  seedDistributionDemo,
  REVIEW_TAGS
} = useDistribution()

refresh()

const tabs = [
  { label: '精选分发', value: 'featured' },
  { label: '改善任务', value: 'tasks' },
  { label: '通知中心', value: 'notify' }
]
const activeTab = ref('featured')

// ---------- Featured ----------
const tagFilter = ref('')
const candidates = computed(() =>
  featuredCandidates.value.filter(r => !tagFilter.value || (r.tags || []).includes(tagFilter.value))
)
const featureVisible = ref(false)
const featureTarget = ref<Review | null>(null)
const featureForm = reactive<{ slot: FeaturedSlot; weight: number }>({ slot: 'detail', weight: 50 })
const openFeature = (row: Review) => {
  featureTarget.value = row
  featureForm.slot = (row.featuredSlot || 'detail') as FeaturedSlot
  featureForm.weight = row.featuredWeight || 50
  featureVisible.value = true
}
const submitFeature = () => {
  if (!featureTarget.value) return
  const res = setFeatured(featureTarget.value.id, true, featureForm.weight, featureForm.slot)
  if (res.ok) {
    ElMessage.success({ message: res.message, duration: 1500 })
    featureVisible.value = false
  } else {
    ElMessage.warning({ message: res.message, duration: 1500 })
  }
}
const cancelFeatured = (row: Review) => {
  setFeatured(row.id, false, 0, '')
  ElMessage.success({ message: '已取消精选', duration: 1200 })
}

// ---------- Tasks ----------
const attractionOptions = computed(() => {
  const stored = getStorage<any[]>('attractions_data', [])
  if (Array.isArray(stored) && stored.length) return stored.map(a => ({ id: a.id, name: a.name }))
  const seen = new Map<number, string>()
  getStorage<Review[]>('attraction_reviews', []).forEach(r => seen.set(r.attractionId, r.attractionName))
  return Array.from(seen.entries()).map(([id, name]) => ({ id, name }))
})
const prog = (row: ImprovementTask) => taskProgress(row).value
const taskVisible = ref(false)
const taskForm = reactive<any>({ id: null, attractionId: '', attractionName: '', targetAvg: 4.5, targetGoodRate: 80, owner: '', deadline: '', status: 'open', note: '' })
const onAttrChange = (id: number) => {
  const a = attractionOptions.value.find(x => x.id === id)
  taskForm.attractionName = a ? a.name : ''
}
const openTask = (row?: ImprovementTask) => {
  if (row) {
    Object.assign(taskForm, { ...row })
  } else {
    Object.assign(taskForm, { id: null, attractionId: '', attractionName: '', targetAvg: 4.5, targetGoodRate: 80, owner: '', deadline: '', status: 'open', note: '' })
  }
  taskVisible.value = true
}
const submitTask = () => {
  if (taskForm.id) {
    updateTask(taskForm.id, taskForm.status, taskForm.note)
    ElMessage.success({ message: '任务已更新', duration: 1500 })
  } else {
    if (!taskForm.attractionId || !taskForm.owner || !taskForm.deadline) {
      ElMessage.warning({ message: '请填写景点、负责人和截止日', duration: 1500 })
      return
    }
    createTask({
      attractionId: taskForm.attractionId,
      attractionName: taskForm.attractionName,
      targetAvg: taskForm.targetAvg,
      targetGoodRate: taskForm.targetGoodRate,
      owner: taskForm.owner,
      deadline: taskForm.deadline,
      note: taskForm.note
    })
    ElMessage.success({ message: '任务已创建', duration: 1500 })
  }
  taskVisible.value = false
}
const doCheckDue = () => {
  const n = checkDueSoon()
  ElMessage.success({ message: n ? `已推送 ${n} 条到期提醒` : '暂无临期任务', duration: 1500 })
}

// ---------- Notifications ----------
const adminNotifications = notificationsFor('admin')
const adminUnread = unreadCountFor('admin')

// ---------- Seed ----------
const doSeed = () => {
  if (seedDistributionDemo()) {
    ElMessage.success({ message: '演示数据已补充', duration: 1500 })
  } else {
    ElMessage.info({ message: '请先在「评价分析」生成基础评价数据', duration: 1800 })
  }
}

// ---------- Helpers ----------
const slotText = (s?: string) => (({ detail: '详情精华区', home: '首页轮播', both: '详情+首页' } as Record<string, string>)[s || ''] || '—')
const taskType = (s: string) => (({ open: 'warning', doing: 'primary', done: 'success' } as Record<string, string>)[s] || 'info')
const taskText = (s: string) => (({ open: '待处理', doing: '处理中', done: '已完成' } as Record<string, string>)[s] || s)
const notifyType = (t: string) => (({ reply: 'primary', featured: 'success', report: 'danger', task: 'warning' } as Record<string, string>)[t] || 'info')
const notifyLabel = (t: string) => (({ reply: '回复', featured: '精选', report: '举报', task: '任务' } as Record<string, string>)[t] || t)
const fmt = (ts: number) => new Date(ts).toLocaleString()
</script>
