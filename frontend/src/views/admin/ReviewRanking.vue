<template>
  <div class="space-y-6">
    <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <div class="flex flex-wrap items-end gap-4">
        <div>
          <label class="text-sm text-gray-500 block mb-1">时间范围</label>
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            @change="load"
          />
        </div>
        <div>
          <label class="text-sm text-gray-500 block mb-1">排序维度</label>
          <el-radio-group v-model="sort" @change="load">
            <el-radio-button label="average">平均分</el-radio-button>
            <el-radio-button label="count">评价量</el-radio-button>
            <el-radio-button label="goodRate">好评率</el-radio-button>
          </el-radio-group>
        </div>
        <el-button @click="load"><el-icon class="mr-1"><Refresh /></el-icon>刷新</el-button>
      </div>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4 flex items-center gap-2">
          <el-icon class="text-green-500"><Top /></el-icon> 口碑 Top 榜
        </h3>
        <el-table :data="topList" v-loading="loading">
          <el-table-column label="排名" width="70">
            <template #default="{ $index }">
              <span class="font-bold" :class="$index < 3 ? 'text-orange-500' : 'text-gray-400'">{{ $index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="attractionName" label="景点" min-width="120" />
          <el-table-column prop="reviewCount" label="评价量" width="90" align="center" />
          <el-table-column label="平均分" width="150">
            <template #default="{ row }">
              <div class="flex items-center gap-2">
                <el-rate :model-value="row.averageRating" disabled size="small" />
                <span class="font-bold text-orange-500">{{ row.averageRating.toFixed(1) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="好评率" width="90" align="center">
            <template #default="{ row }">
              <el-tag type="success" size="small">{{ row.goodRate }}%</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="drilldown(row)">明细</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4 flex items-center gap-2">
          <el-icon class="text-red-500"><Bottom /></el-icon> 待提升 Bottom 榜
        </h3>
        <el-table :data="bottomList" v-loading="loading">
          <el-table-column label="排名" width="70">
            <template #default="{ $index }">
              <span class="font-bold text-red-400">{{ $index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="attractionName" label="景点" min-width="120" />
          <el-table-column prop="reviewCount" label="评价量" width="90" align="center" />
          <el-table-column label="平均分" width="150">
            <template #default="{ row }">
              <div class="flex items-center gap-2">
                <el-rate :model-value="row.averageRating" disabled size="small" />
                <span class="font-bold text-red-500">{{ row.averageRating.toFixed(1) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="好评率" width="90" align="center">
            <template #default="{ row }">
              <el-tag type="danger" size="small">{{ row.goodRate }}%</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="drilldown(row)">明细</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- Drilldown dialog -->
    <el-dialog v-model="dialogVisible" :title="`${current?.attractionName} - 评价明细`" width="800px">
      <el-table :data="drilldownRows" max-height="420">
        <el-table-column prop="username" label="用户" width="120" />
        <el-table-column label="评分" width="150">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="content" label="评价内容" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="160" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Top, Bottom, Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { analyticsApi, type RankingRow } from '@/api/analytics'
import { reviewApi, type ReviewDTO } from '@/api/review'

const loading = ref(false)
const sort = ref<'average' | 'count' | 'goodRate'>('average')
const dateRange = ref<[string, string] | null>(null)
const rows = ref<RankingRow[]>([])

const topList = ref<RankingRow[]>([])
const bottomList = ref<RankingRow[]>([])

const dialogVisible = ref(false)
const current = ref<RankingRow | null>(null)
const drilldownRows = ref<ReviewDTO[]>([])

const load = async () => {
  loading.value = true
  try {
    const data = await analyticsApi.ranking({
      startDate: dateRange.value?.[0],
      endDate: dateRange.value?.[1],
      sort: sort.value
    })
    rows.value = data
    const sorted = [...data].sort((a, b) => {
      if (sort.value === 'count') return b.reviewCount - a.reviewCount
      if (sort.value === 'goodRate') return b.goodRate - a.goodRate
      return b.averageRating - a.averageRating
    })
    topList.value = sorted.slice(0, 5)
    bottomList.value = [...sorted].reverse().slice(0, 5)
  } finally {
    loading.value = false
  }
}

const drilldown = async (row: RankingRow) => {
  current.value = row
  dialogVisible.value = true
  drilldownRows.value = []
  try {
    const page = await reviewApi.adminList({
      attractionId: row.attractionId,
      status: 'APPROVED',
      page: 1,
      size: 50
    })
    drilldownRows.value = page.list
  } catch {
    ElMessage.error('加载明细失败')
  }
}

onMounted(load)
</script>
