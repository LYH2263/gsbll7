<template>
  <div class="space-y-6">
    <div class="bg-white p-4 rounded-xl shadow-sm border border-gray-100 flex flex-wrap items-end gap-4">
      <div>
        <label class="text-xs text-gray-500 block mb-1">排序维度</label>
        <el-select v-model="sortBy" @change="loadData" class="w-40">
          <el-option label="平均分" value="average" />
          <el-option label="评价量" value="count" />
          <el-option label="好评率" value="positiveRate" />
        </el-select>
      </div>
      <div>
        <label class="text-xs text-gray-500 block mb-1">时间范围</label>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始"
          end-placeholder="结束"
          value-format="YYYY-MM-DD"
          @change="loadData"
        />
      </div>
      <el-button @click="onReset">重置</el-button>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4 flex items-center gap-2">
          <el-icon color="#10b981"><Top /></el-icon> 口碑 Top {{ topList.length }}
        </h3>
        <div class="space-y-3">
          <div
            v-for="(item, idx) in topList"
            :key="item.attractionId"
            class="flex items-center gap-3 p-3 rounded-lg hover:bg-gray-50 cursor-pointer transition-colors"
            @click="drillDown(item)"
          >
            <div
              class="w-8 h-8 rounded-full flex items-center justify-center text-white text-sm font-bold flex-shrink-0"
              :class="idx < 3 ? 'bg-gradient-to-br from-yellow-400 to-orange-500' : 'bg-gray-300'"
            >{{ idx + 1 }}</div>
            <div class="flex-grow min-w-0">
              <div class="font-medium text-gray-800 truncate">{{ item.attractionName }}</div>
              <div class="text-xs text-gray-400 mt-0.5">{{ item.reviewCount }} 条评价</div>
            </div>
            <div class="text-right flex-shrink-0">
              <div class="text-lg font-bold" :class="sortBy === 'positiveRate' ? 'text-blue-500' : 'text-orange-500'">
                {{ sortBy === 'positiveRate' ? item.positiveRate + '%' : (sortBy === 'count' ? item.reviewCount : item.averageRating) }}
              </div>
              <el-rate :model-value="item.averageRating" disabled size="small" class="mt-0.5" />
            </div>
          </div>
          <div v-if="topList.length === 0" class="text-center text-gray-400 py-8 text-sm">暂无数据</div>
        </div>
      </div>

      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
        <h3 class="text-base font-bold text-gray-800 mb-4 flex items-center gap-2">
          <el-icon color="#ef4444"><Bottom /></el-icon> 待提升 Bottom {{ bottomList.length }}
        </h3>
        <div class="space-y-3">
          <div
            v-for="(item, idx) in bottomList"
            :key="item.attractionId"
            class="flex items-center gap-3 p-3 rounded-lg hover:bg-gray-50 cursor-pointer transition-colors"
            @click="drillDown(item)"
          >
            <div class="w-8 h-8 rounded-full bg-gray-200 flex items-center justify-center text-gray-600 text-sm font-bold flex-shrink-0">
              {{ idx + 1 }}
            </div>
            <div class="flex-grow min-w-0">
              <div class="font-medium text-gray-800 truncate">{{ item.attractionName }}</div>
              <div class="text-xs text-gray-400 mt-0.5">{{ item.reviewCount }} 条评价 ｜ 好评率 {{ item.positiveRate }}%</div>
            </div>
            <div class="text-right flex-shrink-0">
              <div class="text-lg font-bold text-rose-500">{{ item.averageRating }}</div>
              <el-rate :model-value="item.averageRating" disabled size="small" class="mt-0.5" />
            </div>
          </div>
          <div v-if="bottomList.length === 0" class="text-center text-gray-400 py-8 text-sm">暂无差评景点</div>
        </div>
      </div>
    </div>

    <el-drawer v-model="drawerVisible" :title="`${currentAttractionName} - 评价明细`" size="50%">
      <el-table :data="drillReviews" style="width: 100%" max-height="600">
        <el-table-column prop="username" label="用户" width="100" />
        <el-table-column label="评分" width="140">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="content" label="评价内容" show-overflow-tooltip />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'APPROVED' ? 'success' : row.status === 'PENDING' ? 'warning' : 'info'" size="small">
              {{ row.status === 'APPROVED' ? '已通过' : row.status === 'PENDING' ? '待审' : '隐藏' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Top, Bottom } from '@element-plus/icons-vue'
import { useReview } from '@/composables/useReview'

const { getRanking, reviews } = useReview()

const sortBy = ref<'average' | 'count' | 'positiveRate'>('average')
const dateRange = ref<[string, string] | null>(null)
const ranking = ref(getRanking('average'))

const topList = computed(() => ranking.value.slice(0, 5))
const bottomList = computed(() => [...ranking.value].reverse().slice(0, 5))

const loadData = () => {
  ranking.value = getRanking(
    sortBy.value,
    dateRange.value ? dateRange.value[0] : undefined,
    dateRange.value ? dateRange.value[1] : undefined
  )
}

const onReset = () => {
  sortBy.value = 'average'
  dateRange.value = null
  loadData()
}

const drawerVisible = ref(false)
const currentAttractionName = ref('')
const drillReviews = ref<any[]>([])

const drillDown = (item: any) => {
  currentAttractionName.value = item.attractionName
  drillReviews.value = reviews.value
    .filter((r) => r.attractionId === item.attractionId && r.status === 'APPROVED')
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  drawerVisible.value = true
}

onMounted(loadData)
</script>
