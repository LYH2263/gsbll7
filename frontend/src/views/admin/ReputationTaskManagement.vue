<template>
  <div class="space-y-4">
    <div class="bg-white p-4 rounded-xl shadow-sm border border-gray-100 flex justify-between items-center">
      <h3 class="text-base font-semibold text-gray-700">口碑改善任务（对接 Bottom 榜与差评闭环）</h3>
      <el-button type="primary" @click="openCreate">
        <el-icon class="mr-1"><Plus /></el-icon>新建任务
      </el-button>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
      <div v-for="task in tasks" :key="task.id" class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <div class="flex items-start justify-between mb-3">
          <div>
            <div class="flex items-center gap-2 mb-1">
              <h4 class="font-bold text-gray-800">{{ task.title }}</h4>
              <el-tag :type="taskStatusType(task)" size="small">{{ taskStatusLabel(task) }}</el-tag>
            </div>
            <div class="text-sm text-gray-500">景点：{{ task.attractionName }} ｜ 负责人：{{ task.owner || '未分配' }}</div>
          </div>
          <div class="flex gap-1">
            <el-button link type="primary" size="small" @click="openEdit(task)">编辑</el-button>
            <el-button link type="danger" size="small" @click="removeTask(task.id)">删除</el-button>
          </div>
        </div>

        <p class="text-sm text-gray-600 mb-4 leading-relaxed">{{ task.description }}</p>

        <div class="grid grid-cols-2 gap-3 mb-4 text-sm">
          <div class="bg-gray-50 rounded p-3">
            <div class="text-xs text-gray-400 mb-1">目标均分</div>
            <div class="flex items-baseline gap-2">
              <span class="text-lg font-bold text-blue-600">{{ progress(task.id)?.currentAvg || 0 }}</span>
              <span class="text-xs text-gray-400">/ {{ task.targetAvgRating || '-' }}</span>
            </div>
          </div>
          <div class="bg-gray-50 rounded p-3">
            <div class="text-xs text-gray-400 mb-1">目标好评率</div>
            <div class="flex items-baseline gap-2">
              <span class="text-lg font-bold text-green-600">{{ progress(task.id)?.currentPositiveRate || 0 }}%</span>
              <span class="text-xs text-gray-400">/ {{ task.targetPositiveRate || '-' }}%</span>
            </div>
          </div>
        </div>

        <div class="flex items-center justify-between text-xs">
          <div class="flex items-center gap-3">
            <span class="text-gray-500">截止：{{ task.deadline }}</span>
            <el-tag v-if="progress(task.id)?.overdue" type="danger" size="small">已逾期</el-tag>
            <el-tag v-if="progress(task.id)?.negativeOpen" type="warning" size="small">
              {{ progress(task.id)?.negativeOpen }} 条差评待闭环
            </el-tag>
          </div>
          <div class="flex gap-2">
            <el-tag v-if="progress(task.id)?.avgReached" type="success" size="small">均分达标</el-tag>
            <el-tag v-if="progress(task.id)?.rateReached" type="success" size="small">好评率达标</el-tag>
          </div>
        </div>
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑任务' : '新建任务'" width="520px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="关联景点">
          <el-select v-model="form.attractionId" placeholder="选择落后景点" class="w-full" @change="onAttractionChange">
            <el-option v-for="a in attractions" :key="a.id" :label="a.name" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务标题">
          <el-input v-model="form.title" placeholder="如：提升迎客松服务口碑" />
        </el-form-item>
        <el-form-item label="任务描述">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="目标均分">
          <el-input-number v-model="form.targetAvgRating" :min="1" :max="5" :step="0.1" />
        </el-form-item>
        <el-form-item label="目标好评率">
          <el-input-number v-model="form.targetPositiveRate" :min="0" :max="100" :step="5" />
          <span class="text-xs text-gray-400 ml-2">%</span>
        </el-form-item>
        <el-form-item label="截止日期">
          <el-date-picker v-model="form.deadline" type="date" value-format="YYYY-MM-DD" placeholder="选择截止日" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="form.owner" placeholder="处理人" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" class="w-full">
            <el-option label="进行中" value="IN_PROGRESS" />
            <el-option label="已完成" value="COMPLETED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useReview, type ReputationTask } from '@/composables/useReview'
import { loadAttractions } from '@/utils/attractions'

const {
  getTasks,
  createTask,
  updateTask,
  deleteTask,
  getTaskProgress
} = useReview()

const attractions = loadAttractions()
const tasks = ref<ReputationTask[]>([])

const loadData = () => {
  tasks.value = getTasks()
}

const progress = (id: number) => getTaskProgress(id)

const dialogVisible = ref(false)
const isEdit = ref(false)
const form = ref<{
  id: number
  attractionId: number
  attractionName: string
  title: string
  description: string
  targetAvgRating: number | null
  targetPositiveRate: number | null
  deadline: string
  owner: string
  status: 'IN_PROGRESS' | 'COMPLETED' | 'OVERDUE'
}>({
  id: 0,
  attractionId: 0,
  attractionName: '',
  title: '',
  description: '',
  targetAvgRating: 4.5,
  targetPositiveRate: 85,
  deadline: '',
  owner: '',
  status: 'IN_PROGRESS'
})

const openCreate = () => {
  isEdit.value = false
  form.value = {
    id: 0, attractionId: 0, attractionName: '', title: '', description: '',
    targetAvgRating: 4.5, targetPositiveRate: 85,
    deadline: new Date(Date.now() + 14 * 86400000).toISOString().slice(0, 10),
    owner: '', status: 'IN_PROGRESS'
  }
  dialogVisible.value = true
}

const openEdit = (task: ReputationTask) => {
  isEdit.value = true
  form.value = { ...task }
  dialogVisible.value = true
}

const onAttractionChange = (id: number) => {
  const a = attractions.find((x) => x.id === id)
  if (a) form.value.attractionName = a.name
}

const submit = () => {
  if (!form.value.attractionId || !form.value.title) {
    ElMessage.warning('请选择景点并填写标题')
    return
  }
  if (isEdit.value) {
    updateTask(form.value.id, form.value)
    ElMessage.success('已更新')
  } else {
    const { id, ...data } = form.value
    createTask(data)
    ElMessage.success('任务已创建')
  }
  dialogVisible.value = false
  loadData()
}

const removeTask = (id: number) => {
  ElMessageBox.confirm('确定删除该任务吗？', '提示', { type: 'warning' }).then(() => {
    deleteTask(id)
    loadData()
    ElMessage.success('已删除')
  })
}

const taskStatusType = (t: ReputationTask) => {
  if (t.status === 'COMPLETED') return 'success'
  if (new Date(t.deadline) < new Date()) return 'danger'
  return 'warning'
}
const taskStatusLabel = (t: ReputationTask) => {
  if (t.status === 'COMPLETED') return '已完成'
  if (new Date(t.deadline) < new Date()) return '已逾期'
  return '进行中'
}

onMounted(loadData)
</script>
