<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <h3 class="text-lg font-semibold text-gray-800">官方回复模板</h3>
      <el-button type="primary" @click="openDialog('add')">
        <el-icon class="mr-1"><Plus /></el-icon>新增模板
      </el-button>
    </div>

    <el-table :data="templates" style="width: 100%" border>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="title" label="模板标题" width="180" />
      <el-table-column prop="content" label="模板内容" min-width="320" show-overflow-tooltip />
      <el-table-column label="更新时间" width="170">
        <template #default="{ row }">{{ formatDate(row.updatedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDialog('edit', row)">编辑</el-button>
          <el-button link type="danger" size="small" @click="removeTemplate(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogType === 'add' ? '新增模板' : '编辑模板'" width="560px">
      <el-form label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="form.title" placeholder="如：感谢好评" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.content" type="textarea" :rows="5" placeholder="回复内容" maxlength="500" show-word-limit />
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
import { useReview, type ReplyTemplate } from '@/composables/useReview'

const { getTemplates, addTemplate, updateTemplate, deleteTemplate } = useReview()
const templates = ref<ReplyTemplate[]>([])

const dialogVisible = ref(false)
const dialogType = ref<'add' | 'edit'>('add')
const form = ref({ id: 0, title: '', content: '' })

const load = () => {
  templates.value = getTemplates()
}

const openDialog = (type: 'add' | 'edit', row?: ReplyTemplate) => {
  dialogType.value = type
  if (type === 'edit' && row) {
    form.value = { id: row.id, title: row.title, content: row.content }
  } else {
    form.value = { id: 0, title: '', content: '' }
  }
  dialogVisible.value = true
}

const submit = () => {
  if (!form.value.title.trim() || !form.value.content.trim()) {
    ElMessage.warning('标题和内容不能为空')
    return
  }
  if (dialogType.value === 'add') {
    const r = addTemplate(form.value.title, form.value.content)
    ElMessage[r.success ? 'success' : 'warning'](r.message)
  } else {
    updateTemplate(form.value.id, form.value.title, form.value.content)
    ElMessage.success('已更新')
  }
  dialogVisible.value = false
  load()
}

const removeTemplate = (row: ReplyTemplate) => {
  ElMessageBox.confirm(`确定删除模板「${row.title}」吗？`, '提示', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => {
    deleteTemplate(row.id)
    load()
    ElMessage.success('已删除')
  })
}

const formatDate = (iso: string) => {
  const d = new Date(iso)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

onMounted(load)
</script>
