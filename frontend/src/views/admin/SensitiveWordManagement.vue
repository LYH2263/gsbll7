<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <el-alert
        title="规则说明"
        type="info"
        :closable="false"
        class="flex-1 mr-4"
        description="用户提交评价时若命中敏感词，评价将自动进入「待审核」状态，不会直接展示，需管理员在评价审核工作台人工通过或隐藏。"
        show-icon
      />
      <el-button type="primary" @click="openAdd">
        <el-icon class="mr-1"><Plus /></el-icon> 新增敏感词
      </el-button>
    </div>

    <el-table :data="words" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="word" label="敏感词" />
      <el-table-column prop="createdAt" label="创建时间" width="200">
        <template #default="{ row }">
          {{ formatDate(row.createdAt) }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" title="新增敏感词" width="420px">
      <el-input v-model="newWord" placeholder="请输入敏感词" maxlength="50" show-word-limit @keyup.enter="add" />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="add">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { sensitiveWordApi, type SensitiveWord } from '@/api/review'

const loading = ref(false)
const saving = ref(false)
const words = ref<SensitiveWord[]>([])
const dialogVisible = ref(false)
const newWord = ref('')

const formatDate = (d: string) => {
  if (!d) return ''
  return d.replace('T', ' ').substring(0, 19)
}

const load = async () => {
  loading.value = true
  try {
    words.value = await sensitiveWordApi.list()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载失败')
  } finally {
    loading.value = false
  }
}

const openAdd = () => {
  newWord.value = ''
  dialogVisible.value = true
}

const add = async () => {
  const word = newWord.value.trim()
  if (!word) {
    ElMessage.warning('请输入敏感词')
    return
  }
  saving.value = true
  try {
    await sensitiveWordApi.create(word)
    ElMessage.success('新增成功')
    dialogVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '新增失败，可能已存在')
  } finally {
    saving.value = false
  }
}

const remove = (row: SensitiveWord) => {
  ElMessageBox.confirm(`确定删除敏感词「${row.word}」吗？`, '提示', { type: 'warning' })
    .then(async () => {
      await sensitiveWordApi.remove(row.id!)
      ElMessage.success('删除成功')
      load()
    })
    .catch(() => {})
}

onMounted(load)
</script>
