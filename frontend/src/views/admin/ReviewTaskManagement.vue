<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <h3 class="text-lg font-bold text-gray-800">口碑改善任务</h3>
      <el-button type="primary" @click="openDialog()">
        <el-icon class="mr-1"><Plus /></el-icon> 新建任务
      </el-button>
    </div>

    <el-table :data="tasks" v-loading="loading" border stripe>
      <el-table-column prop="title" label="任务" min-width="180" show-overflow-tooltip />
      <el-table-column label="目标景点" width="130">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="viewAttraction(row)">{{ row.attractionName }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="目标" width="180">
        <template #default="{ row }">
          <div class="text-xs">
            <div>目标均分 <span class="text-orange-500 font-bold">{{ row.targetAvg ?? '-' }}</span>（当前 {{ row.currentAvg?.toFixed(1) }}）</div>
            <div>好评率 <span class="text-green-600 font-bold">{{ row.targetGoodRate ?? '-' }}%</span>（当前 {{ row.currentGoodRate }}%）</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="差评闭环" width="110" align="center">
        <template #default="{ row }">
          <span class="text-sm">{{ row.negativeClosed }}/{{ row.negativeCount }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="assignee" label="负责人" width="100" />
      <el-table-column label="截止日" width="130">
        <template #default="{ row }">
          <span :class="row.overdue ? 'text-red-500 font-bold' : ''">{{ row.dueDate }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 'DONE' ? 'success' : (row.overdue ? 'danger' : 'warning')" size="small">
            {{ row.status === 'DONE' ? '已完成' : (row.overdue ? '已逾期' : '进行中') }}
          </el-tag>
          <el-tag v-if="row.targetMet" type="success" size="small" class="ml-1">达标</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="row.status !== 'DONE'" link type="success" size="small" @click="markDone(row)">完成</el-button>
          <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑任务' : '新建改善任务'" width="560px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="目标景点">
          <el-select v-model="form.attractionId" placeholder="选择景点" class="w-full" @change="onAttractionChange">
            <el-option v-for="a in attractions" :key="a.id" :label="a.name" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务标题">
          <el-input v-model="form.title" placeholder="如：提升西海大峡谷服务口碑" />
        </el-form-item>
        <el-form-item label="任务描述">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="目标均分">
          <el-input-number v-model="form.targetAvg" :min="1" :max="5" :step="0.1" />
        </el-form-item>
        <el-form-item label="目标好评率(%)">
          <el-input-number v-model="form.targetGoodRate" :min="0" :max="100" :step="5" />
        </el-form-item>
        <el-form-item label="截止日期">
          <el-date-picker v-model="form.dueDate" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="form.assignee" placeholder="如：客服1号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { taskApi, type ReviewTask } from '@/api/content'
import { getStorage } from '@/utils/storage'

const router = useRouter()
const loading = ref(false)
const tasks = ref<ReviewTask[]>([])
const attractions = ref<any[]>([])

const loadAttractions = () => {
  const stored = getStorage<any[]>('attractions_data', [])
  attractions.value = stored.length > 0 ? stored : [
    { id: 1, name: '迎客松' }, { id: 2, name: '西海大峡谷' },
    { id: 3, name: '光明顶' }, { id: 4, name: '宏村' }, { id: 5, name: '莲花峰' }
  ]
}

const load = async () => {
  loading.value = true
  try {
    tasks.value = await taskApi.list()
  } finally {
    loading.value = false
  }
}

const dialogVisible = ref(false)
const form = ref<any>({})
const openDialog = (row?: ReviewTask) => {
  form.value = row ? { ...row } : { status: 'IN_PROGRESS', targetAvg: 4.5, targetGoodRate: 90 }
  dialogVisible.value = true
}
const onAttractionChange = (id: number) => {
  const a = attractions.value.find((x) => x.id === id)
  if (a && !form.value.title) form.value.title = `提升${a.name}口碑`
  if (a) form.value.attractionName = a.name
}
const save = async () => {
  if (!form.value.attractionId || !form.value.title) {
    ElMessage.warning('请选择景点并填写标题')
    return
  }
  if (form.value.id) {
    await taskApi.update(form.value.id, form.value)
  } else {
    await taskApi.create(form.value)
  }
  ElMessage.success('保存成功')
  dialogVisible.value = false
  load()
}
const markDone = async (row: ReviewTask) => {
  await taskApi.update(row.id, { status: 'DONE' })
  ElMessage.success('任务已完成')
  load()
}
const remove = (row: ReviewTask) => {
  ElMessageBox.confirm(`确定删除任务「${row.title}」？`, '提示', { type: 'warning' })
    .then(async () => {
      await taskApi.remove(row.id)
      ElMessage.success('已删除')
      load()
    })
    .catch(() => {})
}
const viewAttraction = (row: ReviewTask) => {
  router.push({ name: 'attraction-detail', params: { id: row.attractionId } })
}

onMounted(() => {
  loadAttractions()
  load()
})
</script>
