<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <el-input v-model="keyword" placeholder="搜索模板标题/分类" :prefix-icon="Search" clearable class="w-72" />
      <el-button type="primary" @click="openDialog('add')">
        <el-icon class="mr-1"><Plus /></el-icon> 新增模板
      </el-button>
    </div>

    <el-table :data="filteredTemplates" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="title" label="标题" width="180" />
      <el-table-column prop="category" label="分类" width="140">
        <template #default="{ row }">
          <el-tag size="small" effect="plain">{{ row.category || '未分类' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="content" label="模板内容" show-overflow-tooltip />
      <el-table-column prop="updatedAt" label="更新时间" width="180" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDialog('edit', row)">编辑</el-button>
          <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogType === 'add' ? '新增模板' : '编辑模板'" width="560px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="form.title" placeholder="如：感谢好评" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="form.category" placeholder="如：好评回复" maxlength="20" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.content" type="textarea" :rows="5" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { templateApi, type ReplyTemplate } from '@/api/review'

const loading = ref(false)
const saving = ref(false)
const templates = ref<ReplyTemplate[]>([])
const keyword = ref('')
const dialogVisible = ref(false)
const dialogType = ref<'add' | 'edit'>('add')
const form = ref<ReplyTemplate>({ title: '', content: '', category: '' })

const filteredTemplates = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  if (!q) return templates.value
  return templates.value.filter(
    (t) => t.title.toLowerCase().includes(q) || (t.category || '').toLowerCase().includes(q)
  )
})

const load = async () => {
  loading.value = true
  try {
    templates.value = await templateApi.list()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载模板失败')
  } finally {
    loading.value = false
  }
}

const openDialog = (type: 'add' | 'edit', row?: ReplyTemplate) => {
  dialogType.value = type
  form.value = row ? { ...row } : { title: '', content: '', category: '' }
  dialogVisible.value = true
}

const save = async () => {
  if (!form.value.title.trim() || !form.value.content.trim()) {
    ElMessage.warning('标题和内容不能为空')
    return
  }
  saving.value = true
  try {
    if (dialogType.value === 'add') {
      await templateApi.create(form.value)
      ElMessage.success('新增成功')
    } else {
      await templateApi.update(form.value.id!, form.value)
      ElMessage.success('更新成功')
    }
    dialogVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

const remove = (row: ReplyTemplate) => {
  ElMessageBox.confirm(`确定删除模板「${row.title}」吗？`, '提示', { type: 'warning' })
    .then(async () => {
      await templateApi.remove(row.id!)
      ElMessage.success('删除成功')
      load()
    })
    .catch(() => {})
}

onMounted(load)
</script>
