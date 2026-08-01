<template>
  <div class="space-y-6">
    <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100">
      <div class="flex items-center justify-between mb-4">
        <div>
          <h3 class="text-lg font-bold text-gray-800">精选配置</h3>
          <p class="text-xs text-gray-400 mt-1">仅可对"已通过"评价设为精选；质量分由评分、正文长度、标签、有用数加权计算，驱动候选排序。</p>
        </div>
        <el-button @click="loadCandidates" :loading="loading">
          <el-icon class="mr-1"><Refresh /></el-icon> 重算质量分
        </el-button>
      </div>
      <el-table :data="candidates" v-loading="loading" border stripe>
        <el-table-column label="景点" min-width="120">
          <template #default="{ row }">{{ row.attractionName }}</template>
        </el-table-column>
        <el-table-column label="用户" prop="username" width="110" />
        <el-table-column label="评分" width="140">
          <template #default="{ row }"><el-rate :model-value="row.rating" disabled size="small" /></template>
        </el-table-column>
        <el-table-column label="标签" width="180">
          <template #default="{ row }">
            <el-tag v-for="t in row.tags" :key="t" size="small" class="mr-1" effect="plain">{{ t }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="评价内容" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.content }}</template>
        </el-table-column>
        <el-table-column label="质量分" width="100" align="center">
          <template #default="{ row }">
            <span class="font-bold text-blue-600">{{ row.qualityScore?.toFixed(1) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="有用" width="80" align="center" prop="helpfulCount" />
        <el-table-column label="精选" width="260" fixed="right">
          <template #default="{ row }">
            <el-switch
              :model-value="row.featured"
              @change="(v: boolean) => toggleFeatured(row, v)"
            />
            <template v-if="row.featured">
              <div class="flex items-center gap-1 mt-1">
                <el-input-number v-model="row.featureWeight" :min="0" :max="999" size="small" controls-position="right" class="w-20" @change="saveFeatured(row)" />
                <el-select v-model="row.featurePosition" size="small" class="w-28" @change="saveFeatured(row)">
                  <el-option label="首页+详情" value="BOTH" />
                  <el-option label="仅首页" value="HOME" />
                  <el-option label="仅详情" value="DETAIL" />
                </el-select>
              </div>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { contentApi, type FeaturedReview } from '@/api/content'

const loading = ref(false)
const candidates = ref<FeaturedReview[]>([])

const loadCandidates = async () => {
  loading.value = true
  try {
    candidates.value = await contentApi.candidates(50)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载失败')
  } finally {
    loading.value = false
  }
}

const toggleFeatured = async (row: FeaturedReview, featured: boolean) => {
  row.featured = featured
  if (featured) {
    row.featureWeight = row.featureWeight || 50
    row.featurePosition = row.featurePosition || 'BOTH'
  }
  await saveFeatured(row)
}

const saveFeatured = async (row: FeaturedReview) => {
  try {
    await contentApi.setFeatured(row.id, row.featured, row.featureWeight, row.featurePosition)
    ElMessage.success(row.featured ? '已设为精选' : '已取消精选')
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  }
}

onMounted(loadCandidates)
</script>
