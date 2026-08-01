<template>
  <div class="space-y-6">
    <div class="bg-white p-4 rounded-xl shadow-sm border border-gray-100 flex items-center justify-between">
      <h3 class="text-lg font-bold text-gray-800">自动周报</h3>
      <div class="flex gap-3">
        <el-date-picker
          v-model="selectedWeek"
          type="week"
          format="YYYY 第 ww 周"
          placeholder="选择周（默认本周）"
          value-format="YYYY-MM-DD"
          :clearable="true"
        />
        <el-button type="primary" @click="handleGenerate">
          <el-icon class="mr-1"><Refresh /></el-icon> 生成/更新周报
        </el-button>
      </div>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <div class="lg:col-span-1 bg-white rounded-xl shadow-sm border border-gray-100 overflow-hidden">
        <div class="px-4 py-3 border-b border-gray-100 font-semibold text-gray-700 text-sm">历史周报</div>
        <div class="max-h-[600px] overflow-y-auto">
          <div
            v-for="w in weeklyList"
            :key="w.id"
            class="px-4 py-3 border-b border-gray-50 cursor-pointer hover:bg-green-50 transition-colors"
            :class="currentReport?.id === w.id ? 'bg-green-50 border-l-4 border-l-green-500' : ''"
            @click="viewReport(w)"
          >
            <div class="font-medium text-sm text-gray-800">{{ w.weekLabel }}</div>
            <div class="text-xs text-gray-400 mt-1">
              {{ w.reviewCount }} 条评价 · 均分 {{ w.avgRating }}
            </div>
          </div>
          <div v-if="weeklyList.length === 0" class="p-8 text-center text-gray-400 text-sm">
            暂无周报，点击上方按钮生成
          </div>
        </div>
      </div>

      <div class="lg:col-span-2 bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <div v-if="!currentReport" class="text-center py-20 text-gray-400">
          <el-icon :size="48" class="mb-3"><Document /></el-icon>
          <p>选择左侧周报或生成新周报查看详情</p>
        </div>

        <div v-else>
          <div class="flex items-center justify-between mb-6 pb-4 border-b border-gray-100">
            <h2 class="text-xl font-bold text-gray-800">{{ currentReport.weekLabel }}</h2>
            <el-button type="success" plain size="small" @click="exportMd">
              <el-icon class="mr-1"><Download /></el-icon> 导出 Markdown
            </el-button>
          </div>

          <div class="grid grid-cols-2 md:grid-cols-3 gap-4 mb-6">
            <div class="bg-blue-50 rounded-lg p-4">
              <div class="text-xs text-blue-500 mb-1">评价总量</div>
              <div class="text-2xl font-bold text-blue-700">{{ currentReport.reviewCount }}</div>
            </div>
            <div class="bg-orange-50 rounded-lg p-4">
              <div class="text-xs text-orange-500 mb-1">平均评分</div>
              <div class="text-2xl font-bold text-orange-700">
                {{ currentReport.avgRating }}
                <span v-if="currentReport.prevAvgRating" class="text-xs ml-1" :class="currentReport.avgRating >= currentReport.prevAvgRating ? 'text-green-500' : 'text-red-500'">
                  {{ currentReport.avgRating >= currentReport.prevAvgRating ? '↑' : '↓' }}
                  {{ Math.abs(currentReport.avgRating - currentReport.prevAvgRating).toFixed(1) }}
                </span>
              </div>
            </div>
            <div class="bg-red-50 rounded-lg p-4">
              <div class="text-xs text-red-500 mb-1">新增举报</div>
              <div class="text-2xl font-bold text-red-700">{{ currentReport.newReports }}</div>
            </div>
            <div class="bg-purple-50 rounded-lg p-4">
              <div class="text-xs text-purple-500 mb-1">敏感词命中</div>
              <div class="text-2xl font-bold text-purple-700">{{ currentReport.sensitiveHits }}</div>
            </div>
            <div class="bg-rose-50 rounded-lg p-4">
              <div class="text-xs text-rose-500 mb-1">差评数量</div>
              <div class="text-2xl font-bold text-rose-700">{{ currentReport.negativeCount }}</div>
            </div>
            <div class="bg-green-50 rounded-lg p-4">
              <div class="text-xs text-green-500 mb-1">差评闭环率</div>
              <div class="text-2xl font-bold text-green-700">{{ currentReport.closeRate }}%</div>
            </div>
          </div>

          <div class="mb-6">
            <h4 class="font-semibold text-gray-700 mb-2">周度总结</h4>
            <p class="text-gray-600 leading-relaxed bg-gray-50 p-4 rounded-lg text-sm">{{ currentReport.summary }}</p>
          </div>

          <div class="text-xs text-gray-400">生成时间：{{ formatTime(currentReport.createdAt) }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Refresh, Document, Download } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useReview, type WeeklyReport } from '@/composables/useReview'

const {
  generateWeeklyReport,
  getWeeklyReports,
  exportWeeklyMarkdown
} = useReview()

const weeklyList = ref<WeeklyReport[]>([])
const currentReport = ref<WeeklyReport | null>(null)
const selectedWeek = ref('')

const loadList = () => {
  weeklyList.value = getWeeklyReports()
}

const handleGenerate = () => {
  const date = selectedWeek.value ? new Date(selectedWeek.value) : undefined
  const report = generateWeeklyReport(date)
  currentReport.value = report
  loadList()
  ElMessage.success('周报已生成')
}

const viewReport = (w: WeeklyReport) => {
  currentReport.value = w
}

const exportMd = () => {
  if (!currentReport.value) return
  const md = exportWeeklyMarkdown(currentReport.value)
  const blob = new Blob([md], { type: 'text/markdown;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `weekly-report-${currentReport.value.weekStart}.md`
  link.click()
  URL.revokeObjectURL(url)
  ElMessage.success('已导出')
}

const formatTime = (iso: string) => {
  const d = new Date(iso)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

onMounted(() => {
  loadList()
  if (weeklyList.value.length > 0) {
    currentReport.value = weeklyList.value[0]
  }
})
</script>
