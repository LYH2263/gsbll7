<template>
  <div class="space-y-6">
    <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <!-- History list -->
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 lg:col-span-1">
        <h3 class="text-base font-bold text-gray-800 mb-4">历史周报</h3>
        <div class="space-y-2 max-h-[600px] overflow-y-auto pr-1" v-loading="loading">
          <div
            v-for="r in reports"
            :key="r.weekStart"
            @click="selectWeek(r.weekStart)"
            class="p-3 rounded-lg cursor-pointer border transition-all"
            :class="selected === r.weekStart ? 'border-blue-500 bg-blue-50' : 'border-gray-100 hover:border-gray-300'"
          >
            <div class="font-medium text-gray-800 text-sm">{{ r.weekStart }} ~ {{ r.weekEnd }}</div>
            <div class="flex items-center gap-3 mt-1 text-xs text-gray-500">
              <span>{{ r.totalReviews }} 条评价</span>
              <span class="text-orange-500">均分 {{ r.averageRating.toFixed(1) }}</span>
              <span class="text-green-600">闭环率 {{ r.closureRate }}%</span>
            </div>
          </div>
        </div>
      </div>

      <!-- Detail -->
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 lg:col-span-2" v-loading="detailLoading">
        <div class="flex items-center justify-between mb-4">
          <h3 class="text-base font-bold text-gray-800">
            周报详情
            <span v-if="detail" class="text-sm font-normal text-gray-400 ml-2">
              {{ detail.weekStart }} ~ {{ detail.weekEnd }}
            </span>
          </h3>
          <el-button type="primary" plain :disabled="!detail" @click="exportMd">
            <el-icon class="mr-1"><Download /></el-icon> 导出 Markdown
          </el-button>
        </div>

        <template v-if="detail">
          <div class="grid grid-cols-2 md:grid-cols-3 gap-4 mb-6">
            <div class="bg-gray-50 rounded-lg p-4">
              <p class="text-xs text-gray-500">评价总量</p>
              <p class="text-xl font-bold text-gray-800 mt-1">{{ detail.totalReviews }}</p>
            </div>
            <div class="bg-gray-50 rounded-lg p-4">
              <p class="text-xs text-gray-500">平均分（环比）</p>
              <p class="text-xl font-bold text-orange-500 mt-1">
                {{ detail.averageRating.toFixed(1) }}
                <span class="text-xs" :class="detail.averageChange >= 0 ? 'text-green-500' : 'text-red-500'">
                  {{ detail.averageChange >= 0 ? '+' : '' }}{{ detail.averageChange }}
                </span>
              </p>
            </div>
            <div class="bg-gray-50 rounded-lg p-4">
              <p class="text-xs text-gray-500">新增举报</p>
              <p class="text-xl font-bold text-red-500 mt-1">{{ detail.newReportCount }}</p>
            </div>
            <div class="bg-gray-50 rounded-lg p-4">
              <p class="text-xs text-gray-500">敏感词命中</p>
              <p class="text-xl font-bold text-purple-500 mt-1">{{ detail.sensitiveHitCount }}</p>
            </div>
            <div class="bg-gray-50 rounded-lg p-4">
              <p class="text-xs text-gray-500">差评数量</p>
              <p class="text-xl font-bold text-gray-800 mt-1">{{ detail.negativeCount }}</p>
            </div>
            <div class="bg-gray-50 rounded-lg p-4">
              <p class="text-xs text-gray-500">差评闭环率</p>
              <p class="text-xl font-bold text-green-600 mt-1">{{ detail.closureRate }}%</p>
            </div>
          </div>

          <el-table :data="detail.ranking" size="small" border>
            <el-table-column type="index" label="排名" width="70" />
            <el-table-column prop="attractionName" label="景点" />
            <el-table-column prop="reviewCount" label="评价量" width="100" align="center" />
            <el-table-column label="平均分" width="140">
              <template #default="{ row }">
                <span class="text-orange-500 font-bold">{{ row.averageRating.toFixed(1) }}</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="mt-6">
            <h4 class="text-sm font-bold text-gray-700 mb-2">Markdown 预览</h4>
            <pre class="bg-gray-900 text-gray-100 text-xs p-4 rounded-lg overflow-x-auto whitespace-pre-wrap">{{ detail.markdown }}</pre>
          </div>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Download } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { analyticsApi, type WeeklyReport } from '@/api/analytics'

const loading = ref(false)
const detailLoading = ref(false)
const reports = ref<WeeklyReport[]>([])
const detail = ref<WeeklyReport | null>(null)
const selected = ref('')

const loadList = async () => {
  loading.value = true
  try {
    reports.value = await analyticsApi.weeklyList()
    if (reports.value.length > 0) {
      selectWeek(reports.value[0].weekStart)
    }
  } finally {
    loading.value = false
  }
}

const selectWeek = async (weekStart: string) => {
  selected.value = weekStart
  detailLoading.value = true
  try {
    detail.value = await analyticsApi.weeklyDetail(weekStart)
  } finally {
    detailLoading.value = false
  }
}

const exportMd = () => {
  if (!detail.value) return
  const blob = new Blob([detail.value.markdown], { type: 'text/markdown;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `weekly-report-${detail.value.weekStart}.md`
  a.click()
  URL.revokeObjectURL(url)
  ElMessage.success('已导出 Markdown')
}

onMounted(loadList)
</script>
