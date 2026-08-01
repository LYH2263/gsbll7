<template>
  <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
    <div class="flex justify-between items-center mb-6">
      <div>
        <h3 class="text-lg font-semibold text-gray-800">敏感词库</h3>
        <p class="text-sm text-gray-400 mt-1">命中敏感词的评价将自动进入「待审核」状态，不直接展示给用户。</p>
      </div>
    </div>

    <div class="flex gap-3 mb-6">
      <el-input v-model="newWord" placeholder="输入敏感词" class="w-64" @keyup.enter="addWord" />
      <el-button type="primary" @click="addWord">添加</el-button>
    </div>

    <el-table :data="words" style="width: 100%" border>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="word" label="敏感词" />
      <el-table-column label="添加时间" width="180">
        <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="danger" size="small" @click="removeWord(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useReview } from '@/composables/useReview'

const { getWords, addWord: addWordApi, deleteWord } = useReview()
const words = ref(getWords())
const newWord = ref('')

const addWord = () => {
  const r = addWordApi(newWord.value)
  if (r.success) {
    ElMessage.success(r.message)
    newWord.value = ''
    words.value = getWords()
  } else {
    ElMessage.warning(r.message)
  }
}

const removeWord = (row: any) => {
  ElMessageBox.confirm(`确定删除敏感词「${row.word}」吗？`, '提示', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => {
    deleteWord(row.id)
    words.value = getWords()
    ElMessage.success('已删除')
  })
}

const formatDate = (iso: string) => {
  const d = new Date(iso)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

onMounted(() => {
  words.value = getWords()
})
</script>
